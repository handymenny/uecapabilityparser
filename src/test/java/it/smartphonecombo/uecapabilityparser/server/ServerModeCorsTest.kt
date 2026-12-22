package it.smartphonecombo.uecapabilityparser.server

import io.javalin.http.HttpStatus
import io.javalin.testtools.HttpClient
import io.javalin.testtools.JavalinTest
import io.javalin.testtools.Response
import it.smartphonecombo.uecapabilityparser.UtilityForTests.multiPartRequest
import it.smartphonecombo.uecapabilityparser.util.Config
import java.io.File
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

internal class ServerModeCorsTest {

    private val allowed = "https://allowed.example"
    private val other = "https://evil.example"

    @AfterEach
    fun tearDown() {
        Config.clear()
    }

    @Test
    fun testAnyOriginWithoutAllowList() {
        test { client ->
            val response = client.get("/status", other)
            assertEquals(HttpStatus.OK.code, response.code)
            assertEquals("*", response.allowOrigin())
        }
    }

    @Test
    fun testAllowedOrigin() {
        Config["corsOrigins"] = allowed
        test { client ->
            val response = client.get("/status", allowed)
            assertEquals(HttpStatus.OK.code, response.code)
            assertEquals(allowed, response.allowOrigin())
        }
    }

    @Test
    fun testDisallowedOriginUploadIsNotStored(@TempDir store: File) {
        Config["corsOrigins"] = allowed
        Config["store"] = store.path
        // the server creates them asynchronously
        listOf("input", "output", "multi").forEach { File(store, it).mkdir() }
        val request = buildJsonArray {
            addJsonObject {
                put("type", "Q")
                putJsonArray("inputIndexes") { add(0) }
            }
        }
        val files = listOf("src/test/resources/cli/input/0xB0CD.txt")

        test { client ->
            fun upload(origin: String): Int {
                val url = client.origin + "/parse/multiPart"
                return client.request(multiPartRequest(url, request, files, origin = origin)).code
            }

            fun storedFiles() = store.walk().count { it.isFile }

            assertEquals(HttpStatus.BAD_REQUEST.code, upload(other))
            assertEquals(0, storedFiles())

            assertEquals(HttpStatus.OK.code, upload(allowed))
            assertTrue(storedFiles() > 0)
        }
    }

    private fun test(block: (HttpClient) -> Unit) {
        JavalinTest.test(JavalinApp().newServer()) { _, client -> block(client) }
    }

    private fun HttpClient.get(path: String, origin: String) =
        request(path) { it.header("Origin", origin) }

    private fun Response.allowOrigin() = headers().get("Access-Control-Allow-Origin")?.firstOrNull()
}
