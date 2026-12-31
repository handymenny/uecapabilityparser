package it.smartphonecombo.uecapabilityparser.server.auth

import io.javalin.security.RouteRole
import it.smartphonecombo.uecapabilityparser.io.IOUtils.echoSafe
import java.util.*
import kotlinx.serialization.Serializable

@Serializable
data class AuthConfig(
    val jwt: JWTConfig? = null,
    val defaultPermissions: Set<Role> = emptySet(),
    val uploaderPermissions: Set<Role> = emptySet(),
    // Uploader permissions will expire after the given time.
    // <= 0: never grant uploader permissions
    // > 0: grant for the given seconds
    // This overrides default JWT lifetime.
    val uploaderPermissionsLifetime: Long = 0,
    val credentials: Set<Credential> = emptySet(),
) {
    init {
        require(jwt != null || (uploaderPermissions.isEmpty() && credentials.isEmpty())) {
            "Auth: Jwt secret should be configured for authentication to work"
        }

        require(credentials.map(Credential::username).distinct().size == credentials.size) {
            "Auth: Usernames should be unique"
        }

        if (uploaderPermissions.isNotEmpty() && uploaderPermissionsLifetime <= 0L) {
            echoSafe(
                "Warning: Auth: UploaderLifetime is <= 0, so uploader permissions are disabled."
            )
        }

        if (uploaderPermissions.isEmpty() && uploaderPermissionsLifetime > 0L) {
            echoSafe(
                "Warning: Auth: uploader permissions list is empty, so uploader permissions are disabled."
            )
        }

        if (uploaderPermissions.isNotEmpty() && uploaderPermissionsLifetime > jwt!!.lifetime) {
            echoSafe(
                "Warning: Auth: uploader permissions lifetime higher than token lifetime. This is likely a mistake."
            )
        }
    }
}

@Serializable
data class JWTConfig(
    val issuer: String = "UeCapabilityParser",
    val secretKey: String,
    val lifetime: Long
) {
    init {
        var base64decoded: ByteArray? = null

        try {
            base64decoded = Base64.getDecoder().decode(secretKey)
        } catch (_: Exception) {}

        require(base64decoded != null) { "Auth: JWT secret should be base64 encoded" }

        require(base64decoded.size >= 32) { "Auth: JWT secret should be at least 256 bits" }

        require(lifetime > 0) { "Auth: JWT secret lifetime should be > 0 " }
    }
}

@Serializable
data class Credential(val username: String, val password: String, val permissions: Set<Role>)

@Serializable
// Roles/Permissions
enum class Role : RouteRole {
    // view stored capabilities
    VIEW,
    // parse capabilities that don't require many resources
    PARSE,
    // parse capabilities that require many resources (dlf, sdm, qmdl)
    PARSE_HEAVY_CAPABILITIES,
    // store parsed capabilities
    STORE,
    // edit stored capabilities
    EDIT,
    // delete stored capabilities
    DELETE,
    // organize stored capabilities (merge/group, pin)
    ORGANIZE,
    // download input of a stored capability
    DOWNLOAD_INPUT,
    // download csv of a stored capability
    DOWNLOAD_CSV,
    // import data from another instance
    IMPORT,
    // export data to another instance
    EXPORT,
    // advanced search,
    ADVANCED_SEARCH
}
