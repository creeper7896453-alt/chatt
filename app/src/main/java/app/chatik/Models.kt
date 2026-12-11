package app.chatik

import kotlinx.serialization.Serializable

@Serializable data class Me(val username: String, val displayName: String, val role: String)

@Serializable
data class Msg(
    val id: Long,
    val userId: Long? = null,
    val username: String,
    val displayName: String,
    val text: String,
    val createdAt: String,
)

@Serializable
data class OnlineUser(
    val username: String,
    val displayName: String,
    val role: String = "user",
    val userId: Long? = null,
)

@Serializable data class LoginBody(val username: String, val password: String)

@Serializable
data class RegisterBody(
    val username: String,
    val password: String,
    val displayName: String,
    val comment: String,
    val code: String,
)

@Serializable
data class AuthResp(
    val ok: Boolean = false,
    val instant: Boolean = false,
    val message: String? = null,
    val user: Me? = null,
)

@Serializable
data class AdminUser(
    val id: Long,
    val username: String,
    val displayName: String,
    val role: String,
    val bannedUntil: String? = null,
    val mutedUntil: String? = null,
    val createdAt: String = "",
)

@Serializable data class UsersResp(val users: List<AdminUser> = emptyList())

@Serializable
data class JoinRequest(
    val id: Long,
    val username: String,
    val displayName: String,
    val comment: String = "",
    val status: String,
    val createdAt: String,
    val decidedAt: String? = null,
    val decidedBy: String? = null,
)

@Serializable
data class RequestsResp(
    val pending: List<JoinRequest> = emptyList(),
    val decided: List<JoinRequest> = emptyList(),
)

@Serializable
data class InviteCode(
    val id: Long,
    val code: String,
    val createdBy: String,
    val createdAt: String,
    val active: Boolean,
    val usedBy: String? = null,
    val usedAt: String? = null,
)

@Serializable data class CodesResp(val codes: List<InviteCode> = emptyList())

@Serializable data class DurationBody(val durationMinutes: Int)
@Serializable data class RoleBody(val role: String)
