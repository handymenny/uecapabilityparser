package it.smartphonecombo.uecapabilityparser.server

import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder
import io.javalin.apibuilder.EndpointGroup
import io.javalin.compression.CompressionStrategy
import io.javalin.compression.Gzip
import io.javalin.config.JavalinConfig
import io.javalin.config.SizeUnit
import io.javalin.http.ContentType
import io.javalin.http.Handler
import io.javalin.http.HttpStatus
import io.javalin.http.staticfiles.Location
import it.smartphonecombo.uecapabilityparser.extension.badRequest
import it.smartphonecombo.uecapabilityparser.extension.custom
import it.smartphonecombo.uecapabilityparser.extension.decodeFromInputSource
import it.smartphonecombo.uecapabilityparser.extension.hasRat
import it.smartphonecombo.uecapabilityparser.extension.internalError
import it.smartphonecombo.uecapabilityparser.extension.throwContentTooLargeIfContentTooLarge
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.Custom
import it.smartphonecombo.uecapabilityparser.io.IOUtils
import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import it.smartphonecombo.uecapabilityparser.io.NullInputSource
import it.smartphonecombo.uecapabilityparser.model.Capabilities
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.model.Rat
import it.smartphonecombo.uecapabilityparser.model.index.IndexLine
import it.smartphonecombo.uecapabilityparser.model.index.LibraryIndex
import it.smartphonecombo.uecapabilityparser.model.index.ReparsingIndexLine
import it.smartphonecombo.uecapabilityparser.util.Config
import it.smartphonecombo.uecapabilityparser.util.Parsing
import java.io.File
import java.io.FileNotFoundException
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private const val SWAGGER_PATH = "/swagger"
private const val WEB_PATH = "/web"

class JavalinApp {
    private val hasSubmodules = {}.javaClass.getResourceAsStream(WEB_PATH) != null
    private val html404 = {}
        .javaClass
        .getResourceAsStream("$WEB_PATH/404.html")
        ?.use { it.readBytes() }
    private val endpoints = mutableListOf<String>()
    private val maxRequestSize = Config["maxRequestSize"]?.toLong() ?: (256 * 1000 * 1000)
    private val compression = Config["compression"] == "true"
    private val maxOutputCache = Config.getOrDefault("cache", "0").toInt().takeIf { it >= 0 }
    private val store = Config["store"]
    private val corsOrigins = Config["corsOrigins"].orEmpty().split(",").filter(String::isNotEmpty)
    private val index = LibraryIndex(maxOutputCache)
    private var storeInitialized = false

    fun newServer(): Javalin {
        val server = Javalin.create { config ->
            config.http.compressionStrategy = CompressionStrategy(gzip = Gzip(4))
            config.http.prefer405over404 = true

            // align all request size limits
            config.http.maxRequestSize = maxRequestSize
            config.jetty.multipartConfig.maxFileSize(maxRequestSize, SizeUnit.BYTES)
            config.jetty.multipartConfig.maxTotalRequestSize(maxRequestSize, SizeUnit.BYTES)
            config.jetty.multipartConfig.maxInMemoryFileSize(20, SizeUnit.MB)

            config.router.treatMultipleSlashesAsSingleSlash = true
            config.routes.apiBuilder(buildRoutes(store, index, compression))
            config.jsonMapper(CustomJsonMapper)
            configureCors(config)

            if (hasSubmodules) {
                config.staticFiles.add(WEB_PATH, Location.CLASSPATH)
                config.staticFiles.add { staticFiles ->
                    staticFiles.hostedPath = SWAGGER_PATH
                    staticFiles.directory = SWAGGER_PATH
                    staticFiles.location = Location.CLASSPATH
                }
            }

            config.routes.exception(Exception::class.java) { e, ctx ->
                e.printStackTrace()
                if (e is IllegalArgumentException) {
                    ctx.badRequest()
                } else {
                    ctx.internalError()
                }
            }

            config.routes.error(HttpStatus.NOT_FOUND) { ctx ->
                if (html404 != null) {
                    ctx.contentType(ContentType.HTML)
                    ctx.result(html404)
                }
            }

            config.events.serverStarted {
                if (store != null && !storeInitialized) {
                    CoroutineScope(Dispatchers.Custom).launch { initializeStore(store) }
                }
            }
        }

        return server
    }

    private fun configureCors(config: JavalinConfig) {
        config.bundledPlugins.enableCors { cors ->
            cors.addRule { rule ->
                if (corsOrigins.isEmpty()) {
                    rule.anyHost()
                } else {
                    rule.allowHost(corsOrigins.first(), *corsOrigins.drop(1).toTypedArray())
                }
            }
        }

        // Javalin's CORS plugin only sets the status for a disallowed origin
        if (corsOrigins.isNotEmpty()) {
            config.routes.beforeMatched {
                if (it.status() == HttpStatus.BAD_REQUEST) it.skipRemainingHandlers()
            }
        }
    }

    private suspend fun initializeStore(store: String) {
        // populate index
        val elapsedTimeIndex = measureTimeMillis { index.populateIndexAsync(store) }
        echoSafe("Index build took $elapsedTimeIndex ms")

        // reparse index
        val reparseStrategy = Config.getOrDefault("reparse", "off")
        if (reparseStrategy != "off") {
            echoSafe("Reparsing...")
            val elapsedTimeReparse = measureTimeMillis {
                reparseLibrary(reparseStrategy, store, index, compression)
            }
            echoSafe("Reparsing took $elapsedTimeReparse ms")
        }
        storeInitialized = true
    }

    private suspend fun reparseLibrary(
        strategy: String,
        store: String,
        index: LibraryIndex,
        compression: Boolean,
    ) {
        val parserVersion = Config.getOrDefault("project.version", "")
        val auto = strategy != "force"

        withContext(Dispatchers.Custom) {
            IOUtils.createDirectories("$store/temp/output/")
            IOUtils.createDirectories("$store/temp/input/")
            IOUtils.createDirectories("$store/backup/output/")
            IOUtils.createDirectories("$store/backup/input/")
            index
                .getAll()
                .filter { shouldReparse(it, index, !auto, parserVersion) }
                .map {
                    async {
                        val elapsedTime = measureTimeMillis {
                            reparseItem(it, index, store, compression, !auto)
                        }
                        index.reparsingIndex[it.id]?.processingTimeMs = elapsedTime
                    }
                }
                .awaitAll()

            index.reparsingIndex.store("$store/reparsing.json")
        }

        if (auto) reportFailedItems(store, index, parserVersion)
    }

    /**
     * "auto" skips the items that already failed with this parser version, tell how to retry them
     */
    private fun reportFailedItems(store: String, index: LibraryIndex, parserVersion: String) {
        val failed =
            index.reparsingIndex.getAll().count {
                it.error != null && it.parserVersion == parserVersion
            }
        if (failed == 0) return

        echoSafe(
            "Items that can't be reparsed: $failed. They are skipped until the parser version " +
                "changes. The errors are in $store/reparsing.json: delete it or use " +
                "--reparse force to retry them at next start",
            true,
        )
    }

    private fun shouldReparse(
        indexLine: IndexLine,
        indexLibrary: LibraryIndex,
        force: Boolean,
        parserVersion: String,
    ): Boolean {
        return when {
            force -> true
            indexLine.parserVersion == parserVersion -> false
            indexLibrary.reparsingIndex[indexLine.id]?.parserVersion == parserVersion -> false
            else -> true
        }
    }

    private fun reparseItem(
        indexLine: IndexLine,
        index: LibraryIndex,
        store: String,
        compression: Boolean,
        force: Boolean,
    ) {
        val id = indexLine.id
        val oldCapCompressed = indexLine.compressed
        val capPath = "/output/$id.json"

        val oldCapabilities: Capabilities
        val newCapabilities: Capabilities
        val parsingResult: Parsing

        try {
            val capText =
                IOUtils.getInputSource("$store$capPath", oldCapCompressed)
                    ?: throw FileNotFoundException("$capPath not found")

            oldCapabilities = Json.custom().decodeFromInputSource<Capabilities>(capText)
            val inputMap =
                indexLine.inputs.map {
                    IOUtils.getInputSource("$store/input/$it", oldCapCompressed)
                        ?: throw FileNotFoundException("/input/$it not found")
                }

            val request =
                RequestParse.buildRequest(
                    *inputMap.toTypedArray(),
                    type = oldCapabilities.logType,
                    description = indexLine.description,
                    ratList = guessRats(oldCapabilities, inputMap.size),
                )

            parsingResult =
                Parsing.fromRequest(request)
                    ?: throw NullPointerException("Reparsed $id Capabilities is null")

            newCapabilities = parsingResult.capabilities
            // Reset capabilities id, timestamp and processingTime
            newCapabilities.id = id
            newCapabilities.timestamp = oldCapabilities.timestamp
            // some metadata can't be read again from the stored inputs, e.g. the NSG device
            oldCapabilities.metadata.forEach(newCapabilities.metadata::putIfAbsent)
            val newProcessingTime = newCapabilities.getStringMetadata("processingTime")
            oldCapabilities.getStringMetadata("processingTime")?.let {
                newCapabilities.setMetadata("processingTime", it)
            }

            val capChanged = oldCapabilities != newCapabilities
            if (capChanged) echoSafe("Capabilities $id changed")

            index.reparsingIndex.put(ReparsingIndexLine(id))

            if (!force && !capChanged) return // skip storage

            // restore newProcessingTime
            newProcessingTime?.let { newCapabilities.setMetadata("processingTime", it) }
        } catch (ex: Exception) {
            echoSafe("Error re-parsing ${indexLine.id}:\t${ex.message}", true)
            index.reparsingIndex.put(ReparsingIndexLine(id, error = ex.message))
            return
        }

        try {
            // store in temp, the index is updated only when the files are replaced
            val newIndex = parsingResult.store("$store/temp", compression)
            val oldFiles = indexLine.inputs.map { "/input/$it" } + capPath
            val newFiles = newIndex.inputs.map { "/input/$it" } + capPath

            // Copy old -> bak
            oldFiles.forEach { IOUtils.copy("$store$it", "$store/backup$it", oldCapCompressed) }

            // Move tmp -> store, the output is the last one
            newFiles.forEach { IOUtils.move("$store/temp$it", "$store$it", compression) }
            index.putLine(newIndex)

            // With a different compression the old files aren't replaced by the new ones
            if (oldCapCompressed != compression) {
                val extension = if (oldCapCompressed) ".gz" else ""
                oldFiles.forEach { File("$store$it$extension").delete() }
            }
        } catch (ex: Exception) {
            echoSafe("Error storing reparsed ${indexLine.id}:\t${ex.message}", true)
            // only this item's files, other items are reparsed in parallel
            File("$store/temp").walk().filter { it.name.startsWith(id) }.forEach { it.delete() }
            // keep the old parser version, so that "auto" retries this item
            index.reparsingIndex.put(
                ReparsingIndexLine(id, parserVersion = indexLine.parserVersion, error = ex.message),
            )
        }
    }

    private fun guessRats(capabilities: Capabilities, inputsLength: Int): List<Rat> {
        if (capabilities.logType != LogType.H) {
            return listOf(Rat.EUTRA)
        }

        // if there's subTypes in metadata return that
        val subTypes = capabilities.getStringMetadata("subTypes")
        if (!subTypes.isNullOrEmpty()) {
            return subTypes.split(", ").mapNotNull(Rat::of)
        }

        val defaultRatList = listOf(Rat.EUTRA, Rat.NR, Rat.EUTRA_NR)

        if (inputsLength == 3) {
            return defaultRatList
        }

        val ratList = mutableListOf<Rat>()
        if (capabilities.lteBands.isNotEmpty() || capabilities.ueCapFilters.hasRat(Rat.EUTRA)) {
            ratList.add(Rat.EUTRA)
        }
        if (capabilities.nrBands.isNotEmpty() || capabilities.ueCapFilters.hasRat(Rat.NR)) {
            ratList.add(Rat.NR)
        }
        if (
            capabilities.enDcCombos.isNotEmpty() || capabilities.ueCapFilters.hasRat(Rat.EUTRA_NR)
        ) {
            ratList.add(Rat.EUTRA_NR)
        }

        if (ratList.isEmpty()) {
            return defaultRatList
        }

        return ratList
    }

    private fun buildRoutes(store: String?, index: LibraryIndex, compression: Boolean) =
        EndpointGroup {
            ApiBuilder.before { ctx -> ctx.throwContentTooLargeIfContentTooLarge(maxRequestSize) }

            if (hasSubmodules) {
                endpoints.add(SWAGGER_PATH)
                // Add / if missing
                ApiBuilder.before(SWAGGER_PATH) { ctx ->
                    if (!ctx.path().endsWith("/")) {
                        ctx.redirect("$SWAGGER_PATH/")
                    }
                }
                addRoute("/openapi", "$SWAGGER_PATH/openapi.json") { Routes.getOpenApi(it) }
            }

            // Add custom js and custom css
            addStaticGet("custom.js", Config["customJs"], ContentType.TEXT_JS)
            addStaticGet("custom.css", Config["customCss"], ContentType.TEXT_CSS)

            addRoute("/parse/multiPart", post = true) {
                Routes.parseMultiPart(it, store, index, compression)
            }

            addRoute("/csv", post = true) { Routes.csv(it) }

            if (store != null) {
                addRoute("/store/list") { Routes.storeList(it, index) }
                addRoute("/store/getItem") { Routes.storeGetItem(it, index) }
                addRoute("/store/getMultiItem") { Routes.storeGetMultiItem(it, index) }
                addRoute("/store/getOutput") { Routes.storeGetOutput(it, index, store) }
                addRoute("/store/getMultiOutput") { Routes.storeGetMultiOutput(it, index, store) }
                addRoute("/store/getInput") { Routes.storeGetInput(it, index, store) }
                addRoute("/store/list/filtered", post = true) {
                    Routes.storeListFiltered(it, index, store)
                }
            }

            addRoute("/status") { Routes.status(it, maxRequestSize, endpoints) }
        }

    private fun addRoute(vararg paths: String, post: Boolean = false, handler: Handler) {
        for (path in paths) {
            if (post) {
                ApiBuilder.post(path, handler)
            } else {
                ApiBuilder.get(path, handler)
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
