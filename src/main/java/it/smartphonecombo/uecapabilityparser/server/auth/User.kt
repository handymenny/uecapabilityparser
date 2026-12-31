package it.smartphonecombo.uecapabilityparser.server.auth

sealed interface User {
    val type: UserType
    val permissions: Set<Role>

    fun hasRoles(vararg roles: Role): Boolean = permissions.containsAll(roles.toList())
}

data class GuestUser(override val permissions: Set<Role>) : User {
    override val type = UserType.Guest
}

data class UploaderUser(val capId: String, override val permissions: Set<Role>) : User {
    override val type = UserType.Uploader
}

data class LoggedUser(val username: String, override val permissions: Set<Role>) : User {
    override val type = UserType.Logged
}

enum class UserType {
    Guest,
    Uploader,
    Logged
}
