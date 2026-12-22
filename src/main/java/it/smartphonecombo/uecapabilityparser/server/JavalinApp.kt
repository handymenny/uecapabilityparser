package it.smartphonecombo.uecapabilityparser.server

import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder
import io.javalin.apibuilder.EndpointGroup
import io.javalin.compression.CompressionStrategy
import io.javalin.compression.Gzip
import io.javalin.config.SizeUnit
import io.javalin.http.ContentType
import io.javalin.http.Handler
import io.javalin.http.HttpStatus
import io.javalin.http.staticfiles.Location
import it.smartphonecombo.uecapabilityparser.extension.badRequest
import it.smartphonecombo.uecapabilityparser.extension.copyTo
import it.smartphonecombo.uecapabilityparser.extension.custom
import it.smartphonecombo.uecapabilityparser.extension.decodeFromInputSource
import it.smartphonecombo.uecapabilityparser.extension.deleteIgnoreException
import it.smartphonecombo.uecapabilityparser.extension.hasRat
import it.smartphonecombo.uecapabilityparser.extension.internalError
import it.smartphonecombo.uecapabilityparser.extension.moveTo
import it.smartphonecombo.uecapabilityparser.extension.replaceAtomically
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

class JavalinApp {
    private val hasSubmodules = {}.javaClass.getResourceAsStream("/web") != null
    private val html404 = {}.javaClass.getResourceAsStream("/web/404.html")?.use { it.readBytes() }
    private val endpoints = mutableListOf<String>()
    private val maxRequestSize = Config["maxRequestSize"]?.toLong() ?: (256 * 1000 * 1000)
    private val compression = Config["compression"] == "true"
    private val maxOutputCache = Config.getOrDefault("cache", "0").toInt().takeIf { it >= 0 }
    private val store = Config["store"]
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
            config.bundledPlugins.enableCors { cors -> cors.addRule { it.anyHost() } }

            if (hasSubmodules) {
                config.staticFiles.add("/web", Location.CLASSPATH)
                config.staticFiles.add { staticFiles ->
                    staticFiles.hostedPath = "/swagger"
                    staticFiles.directory = "/swagger"
                    staticFiles.location = Location.CLASSPATH
                }
            }

            config.routes.exception(Exception::class.java) { e, ctx ->
                e.printStackTrace()
                if (e is IllegalArgumentException || e is NullPointerException) {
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
            val newProcessingTime = newCapabilities.getStringMetadata("processingTime")
            oldCapabilities.getStringMetadata("processingTime")?.let {
                newCapabilities.setMetadata("processingTime", it)
            }

            val capChanged = oldCapabilities != newCapabilities
            if (capChanged) echoSafe("Capabilities $id changed")

            if (!force && !capChanged) { // skip storage
                index.reparsingIndex.put(ReparsingIndexLine(id))
                return
            }

            // restore newProcessingTime
            newProcessingTime?.let { newCapabilities.setMetadata("processingTime", it) }
        } catch (ex: Exception) {
            echoSafe("Error re-parsing ${indexLine.id}:\t${ex.message}", true)
            index.reparsingIndex.put(ReparsingIndexLine(id, error = ex.message))
            return
        }

        try {
            replaceItem(indexLine, parsingResult, index, store, compression)
            index.reparsingIndex.put(ReparsingIndexLine(id))
        } catch (ex: Exception) {
            echoSafe("Error storing reparsed $id:\t${ex.message}", true)
            // keep the old parser version, so that "auto" retries this item
            index.reparsingIndex.put(
                ReparsingIndexLine(id, parserVersion = indexLine.parserVersion, error = ex.message),
            )
        }
    }

    /**
     * Replace the stored files of [oldLine] with the ones of [parsing], keeping a copy of the old
     * ones in the backup directory.
     */
    private fun replaceItem(
        oldLine: IndexLine,
        parsing: Parsing,
        index: LibraryIndex,
        store: String,
        compression: Boolean,
    ) {
        val newLine = parsing.store("$store/temp", compression)
        val tempFiles = newLine.files("$store/temp")
        val oldFiles = oldLine.files(store)
        val newFiles = newLine.files(store)

        try {
            oldFiles.zip(oldLine.files("$store/backup")).forEach { (old, backup) ->
                backup.replaceAtomically { old.copyTo(it.path) }
            }

            // the output is the last file, so it's replaced only after all inputs
            tempFiles.zip(newFiles).forEach { (temp, new) ->
                new.replaceAtomically { temp.moveTo(it.path) }
            }
        } catch (ex: Exception) {
            // remove the files that didn't replace an old one, e.g. if compression changed
            (newFiles - oldFiles.toSet()).forEach { it.delete() }
            throw ex
        } finally {
            tempFiles.forEach { it.delete() }
        }

        index.putLine(newLine)
        (oldFiles - newFiles.toSet()).forEach { it.deleteIgnoreException() }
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
