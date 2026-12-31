package it.smartphonecombo.uecapabilityparser.server.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.JWTVerifier
import java.security.MessageDigest
import java.time.Instant

class Auth(private val config: AuthConfig) {
    private val jwtConfig: JWTConfig? = config.jwt

    private val algorithm: Algorithm =
        jwtConfig?.let { Algorithm.HMAC256(it.secretKey) } ?: Algorithm.none()

    private val verifier: JWTVerifier =
        JWT.require(algorithm).withIssuer(jwtConfig?.issuer).withClaimPresence("type").build()

    private val guest = GuestUser(config.defaultPermissions)

    private fun createJwt(subject: String, type: UserType, lifetime: Long): String? {
        if (lifetime <= 0) return null

        return try {
            val currentInstant = Instant.now()
            val expiryTime = currentInstant.plusMillis(lifetime)

            JWT.create()
                .withIssuer(jwtConfig?.issuer)
                .withSubject(subject)
                .withIssuedAt(currentInstant)
                .withExpiresAt(expiryTime)
                .withClaim("type", type.ordinal)
                .sign(algorithm)
        } catch (_: Exception) {
            null
        }
    }

    private fun validateToken(token: String?): User {
        if (token == null) return guest

        try {
            val decodedJWT = verifier.verify(token)
            val subject = decodedJWT.subject
            when (decodedJWT.getClaim("type").asInt()) {
                UserType.Uploader.ordinal -> {
                    return UploaderUser(subject, config.uploaderPermissions + guest.permissions)
                }
                UserType.Logged.ordinal -> {
                    val cred = config.credentials.find { it.username == subject }
                    if (cred != null) {
                        return LoggedUser(decodedJWT.subject, cred.permissions + guest.permissions)
                    }
                }
            }
        } catch (_: Exception) {}

        return guest
    }

    fun login(username: String, password: String): String? {
        val user = config.credentials.find { it.username == username } ?: return null

        if (MessageDigest.isEqual(user.password.toByteArray(), password.toByteArray())) {
            return createJwt(user.username, UserType.Logged, jwtConfig?.lifetime ?: 0)
        }

        return null
    }

    fun uploaderToken(capId: String) =
        createJwt(capId, UserType.Uploader, config.uploaderPermissionsLifetime)

    fun getUser(token: String?): User {
        return validateToken(token)
    }

    companion object {
        val default =
            Auth(
                AuthConfig(
                    null,
                    setOf(
                        Role.VIEW,
                        Role.PARSE,
                        Role.PARSE_HEAVY_CAPABILITIES,
                        Role.STORE,
                        Role.DOWNLOAD_CSV,
                        Role.DOWNLOAD_INPUT,
                        Role.ADVANCED_SEARCH
                    )
                )
            )
    }
}
