package it.smartphonecombo.uecapabilityparser.server

import com.charleskorn.kaml.Yaml
import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder
import io.javalin.apibuilder.EndpointGroup
import io.javalin.config.SizeUnit
import io.javalin.http.ContentType
import io.javalin.http.Handler
import io.javalin.http.HttpStatus
import io.javalin.http.UnauthorizedResponse
import io.javalin.http.staticfiles.Location
import io.javalin.security.RouteRole
import it.smartphonecombo.uecapabilityparser.extension.authorizationBearer
import it.smartphonecombo.uecapabilityparser.extension.badRequest
import it.smartphonecombo.uecapabilityparser.extension.custom
import it.smartphonecombo.uecapabilityparser.extension.decodeFromInputSource
import it.smartphonecombo.uecapabilityparser.extension.internalError
import it.smartphonecombo.uecapabilityparser.extension.throwContentTooLargeIfContentTooLarge
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.IOUtils
import it.smartphonecombo.uecapabilityparser.io.NullInputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import it.smartphonecombo.uecapabilityparser.model.index.IndexLine
import it.smartphonecombo.uecapabilityparser.model.index.LibraryIndex
import it.smartphonecombo.uecapabilityparser.server.auth.Auth
import it.smartphonecombo.uecapabilityparser.server.auth.AuthConfig
import it.smartphonecombo.uecapabilityparser.server.auth.Role
import it.smartphonecombo.uecapabilityparser.util.Config
import it.smartphonecombo.uecapabilityparser.util.Parsing
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@OptIn(ExperimentalCoroutinesApi::class)
class JavalinApp {
    private val hasSubmodules = {}.javaClass.getResourceAsStream("/web") != null
    private val html404 = {}.javaClass.getResourceAsStream("/web/404.html")?.use { it.readBytes() }
    private val endpoints = mutableListOf<String>()
    private val maxRequestSize = Config["maxRequestSize"]?.toLong() ?: (256 * 1000 * 1000)
    private val compression = Config["compression"] == "true"
    private val maxOutputCache = Config.getOrDefault("cache", "0").toInt().takeIf { it >= 0 }
    private val store = Config["store"]
    private var index = LibraryIndex(mutableListOf())
    private var auth = Auth.default

    init {
        if (store != null) {
            index = LibraryIndex.buildIndex(store, maxOutputCache)
            val reparseStrategy = Config.getOrDefault("reparse", "off")
            if (reparseStrategy != "off") {
                CoroutineScope(Dispatchers.IO).launch {
                    reparseLibrary(reparseStrategy, store, index, compression)
                    // Rebuild index
                    index = LibraryIndex.buildIndex(store, maxOutputCache)
                }
            }
        }

        val pathConfig = Config["authConfig"]
        if (!pathConfig.isNullOrEmpty()) {
            val authText = File(pathConfig).readText()
            val authConfig: AuthConfig = Yaml.default.decodeFromString(authText)
            auth = Auth(authConfig)
        }
    }

    fun newServer(): Javalin {
        val server =
            Javalin.create { config ->
                config.http.gzipOnlyCompression(4)
                config.http.prefer405over404 = true

                // align all request size limits
                config.http.maxRequestSize = maxRequestSize
                config.jetty.multipartConfig.maxFileSize(maxRequestSize, SizeUnit.BYTES)
                config.jetty.multipartConfig.maxTotalRequestSize(maxRequestSize, SizeUnit.MB)
                config.jetty.multipartConfig.maxInMemoryFileSize(20, SizeUnit.MB)

                config.router.treatMultipleSlashesAsSingleSlash = true
                config.router.apiBuilder(buildRoutes(store, index, compression))
                config.jsonMapper(CustomJsonMapper)
                config.bundledPlugins.enableCors { cors -> cors.addRule { it.anyHost() } }

                if (hasSubmodules) {
                    config.staticFiles.add("/web", Location.CLASSPATH)
                    config.staticFiles.add { staticFiles ->
                        staticFiles.hostedPath = "/swagger"
                        staticFiles.directory = "/swagger"
                        staticFiles.location = Location.CLASSPATH
                    }
                }
            }

        server.exception(Exception::class.java) { e, ctx ->
            e.printStackTrace()
            if (e is IllegalArgumentException || e is NullPointerException) {
                ctx.badRequest()
            } else {
                ctx.internalError()
            }
        }

        server.error(HttpStatus.NOT_FOUND) { ctx ->
            if (html404 != null) {
                ctx.contentType(ContentType.HTML)
                ctx.result(html404)
            }
        }

        server.beforeMatched { ctx ->
            if (ctx.routeRoles().isEmpty()) return@beforeMatched

            val token = ctx.authorizationBearer()
            val userRoles = auth.getUser(token).permissions

            if (!userRoles.containsAll(ctx.routeRoles())) {
                throw UnauthorizedResponse()
            }
        }

        return server
    }

    private suspend fun reparseLibrary(
        strategy: String,
        store: String,
        index: LibraryIndex,
        compression: Boolean
    ) {
        val parserVersion = Config.getOrDefault("project.version", "")
        val auto = strategy !== "force"
        val threadCount = minOf(Runtime.getRuntime().availableProcessors(), 2)
        val dispatcher = Dispatchers.IO.limitedParallelism(threadCount)

        withContext(dispatcher) {
            IOUtils.createDirectories("$store/backup/output/")
            IOUtils.createDirectories("$store/backup/input/")
            index
                .getAll()
                .filterNot { auto && it.parserVersion == parserVersion }
                .map { async { reparseItem(it, store, compression) } }
                .awaitAll()
        }
    }

    private fun reparseItem(indexLine: IndexLine, store: String, compression: Boolean) {
        try {
            val compressed = indexLine.compressed
            val capPath = "/output/${indexLine.id}.json"
            val capText =
                IOUtils.inputSourceAndMove("$store$capPath", "$store/backup$capPath", compressed)
                    ?: NullInputSource

            val capabilities = Json.custom().decodeFromInputSource<Capabilities>(capText)
            val inputMap =
                indexLine.inputs.mapNotNull {
                    IOUtils.inputSourceAndMove(
                        "$store/input/$it",
                        "$store/backup/input/$it",
                        compressed
                    )
                }

            val request =
                RequestParse.buildRequest(
                    *inputMap.toTypedArray(),
                    type = capabilities.logType,
                    description = indexLine.description,
                    defaultNR =
                        indexLine.defaultNR ||
                            capabilities.lteBands.isEmpty() && capabilities.nrBands.isNotEmpty()
                )

            Parsing.fromRequest(request)?.let {
                // Reset capabilities id and timestamp
                it.capabilities.id = capabilities.id
                it.capabilities.timestamp = capabilities.timestamp
                it.store(null, store, compression)
            }
        } catch (ex: Exception) {
            ex.printStackTrace()
        }
    }

    private fun buildRoutes(store: String?, index: LibraryIndex, compression: Boolean) =
        EndpointGroup {
            ApiBuilder.before { ctx -> ctx.throwContentTooLargeIfContentTooLarge(maxRequestSize) }

            if (hasSubmodules) {
                endpoints.add("/swagger")
                // Add / if missing
                ApiBuilder.before("/swagger") { ctx ->
                    if (!ctx.path().endsWith("/")) {
                        ctx.redirect("/swagger/")
                    }
                }
                addRoute("/openapi", "/swagger/openapi.json") { Routes.getOpenApi(it) }
            }

            // Add custom js and custom css
            addStaticGet("custom.js", Config["customJs"], ContentType.TEXT_JS)
            addStaticGet("custom.css", Config["customCss"], ContentType.TEXT_CSS)

            addRoute("/parse", post = true, roles = arrayOf(Role.PARSE)) {
                Routes.parse(it, store, index, compression, auth)
            }
            addRoute("/parse/multiPart", post = true, roles = arrayOf(Role.PARSE)) {
                Routes.parseMultiPart(it, store, index, compression, auth)
            }

            addRoute("/csv", post = true, roles = arrayOf(Role.DOWNLOAD_CSV)) { Routes.csv(it) }

            if (store != null) {
                addRoute("/store/list", roles = arrayOf(Role.VIEW)) { Routes.storeList(it, index) }
                addRoute("/store/getItem", roles = arrayOf(Role.VIEW)) {
                    Routes.storeGetItem(it, index)
                }
                addRoute("/store/getMultiItem", roles = arrayOf(Role.VIEW)) {
                    Routes.storeGetMultiItem(it, index)
                }
                addRoute("/store/getOutput", roles = arrayOf(Role.VIEW)) {
                    Routes.storeGetOutput(it, index, store)
                }
                addRoute("/store/getMultiOutput", roles = arrayOf(Role.VIEW)) {
                    Routes.storeGetMultiOutput(it, index, store)
                }
                addRoute("/store/getInput", roles = arrayOf(Role.DOWNLOAD_INPUT)) {
                    Routes.storeGetInput(it, index, store)
                }
                addRoute(
                    "/store/list/filtered",
                    post = true,
                    roles = arrayOf(Role.VIEW, Role.ADVANCED_SEARCH)
                ) {
                    Routes.storeListFiltered(it, index, store)
                }
            }

            if (auth != Auth.default) {
                addRoute("/auth/login", post = true) { Routes.login(it, auth) }
            }

            addRoute("/status") { Routes.status(it, maxRequestSize, endpoints) }
        }

    private fun addRoute(
        vararg paths: String,
        post: Boolean = false,
        roles: Array<RouteRole> = emptyArray(),
        handler: Handler
    ) {
        for (path in paths) {
            if (post) {
                ApiBuilder.post(path, handler, *roles)
            } else {
                ApiBuilder.get(path, handler, *roles)
            }
            endpoints.add(path)
        }
    }

    private fun addStaticGet(webPath: String, filePath: String?, contentType: ContentType) {
        val source =
            if (filePath.isNullOrEmpty()) {
                NullInputSource
            } else {
                File(filePath).toInputSource()
            }
        addRoute(webPath) { ctx ->
            ctx.result(source.inputStream())
            ctx.contentType(contentType)
        }
    }
}
