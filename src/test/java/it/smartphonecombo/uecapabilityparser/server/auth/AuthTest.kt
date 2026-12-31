package it.smartphonecombo.uecapabilityparser.server.auth

import com.charleskorn.kaml.SingleLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import java.security.SecureRandom
import java.util.*
import org.junit.jupiter.api.Test

internal class AuthTest {

    private fun generateSecretKey(): String {
        val random = SecureRandom()
        val keyBytes = ByteArray(32) // 256-bit key
        random.nextBytes(keyBytes)
        return Base64.getEncoder().encodeToString(keyBytes)
    }

    @Test
    fun test() {
        val secretKeyJwt = generateSecretKey()
        val secretKey = generateSecretKey()

        val credential = Credential("test", secretKey, setOf(Role.VIEW, Role.PARSE, Role.STORE))

        val jwtConfig = JWTConfig(secretKey = secretKeyJwt, lifetime = 1000)

        val authConfig =
            AuthConfig(
                jwtConfig,
                defaultPermissions = setOf(Role.VIEW, Role.PARSE),
                uploaderPermissions = setOf(Role.DOWNLOAD_INPUT, Role.DOWNLOAD_CSV),
                uploaderPermissionsLifetime = 100,
                credentials = setOf(credential)
            )

        val yamlConfiguration =
            YamlConfiguration(
                encodeDefaults = false,
                singleLineStringStyle = SingleLineStringStyle.PlainExceptAmbiguous
            )

        val result =
            Yaml(configuration = yamlConfiguration)
                .encodeToString(AuthConfig.serializer(), authConfig)

        println(result)
    }
}
