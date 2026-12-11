package app.chatik

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
}

class ApiException(val code: Int, message: String) : Exception(message)

/** Хранит connect.sid (express-session) между запусками приложения. */
class PersistentCookieJar(ctx: Context) : CookieJar {
    private val prefs = ctx.getSharedPreferences("cookies", Context.MODE_PRIVATE)
    private val base = BuildConfig.BASE_URL.toHttpUrl()
    private val store = LinkedHashMap<String, Cookie>()

    init {
        prefs.all.forEach { (name, raw) ->
            (raw as? String)?.let { Cookie.parse(base, it) }?.let { store[name] = it }
        }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { store[it.name] = it }
        persist()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        store.values.removeAll { it.expiresAt < now }
        return store.values.filter { it.matches(url) }
    }

    @Synchronized
    fun clear() {
        store.clear()
        prefs.edit().clear().apply()
    }

    private fun persist() {
        val e = prefs.edit().clear()
        store.values.filter { it.persistent }.forEach { e.putString(it.name, it.toString()) }
        e.apply()
    }
}

class Api(ctx: Context) {
    val jar = PersistentCookieJar(ctx)
    val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(jar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val base = BuildConfig.BASE_URL.trimEnd('/')
    private val jsonMt = "application/json; charset=utf-8".toMediaType()

    private suspend fun call(method: String, path: String, body: String? = null): String =
        withContext(Dispatchers.IO) {
            val rb = if (method == "GET" || method == "DELETE") null
            else (body ?: "{}").toRequestBody(jsonMt)
            val req = Request.Builder().url(base + path).method(method, rb).build()
            http.newCall(req).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val msg = runCatching {
                        AppJson.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.content
                    }.getOrNull()
                    throw ApiException(r.code, msg ?: "Ошибка ${r.code}")
                }
                text
            }
        }

    // --- auth ---
    suspend fun me(): Me = AppJson.decodeFromString(call("GET", "/api/me"))

    suspend fun login(username: String, password: String): Me {
        val r: AuthResp = AppJson.decodeFromString(
            call("POST", "/api/login", AppJson.encodeToString(LoginBody(username, password)))
        )
        return r.user ?: throw ApiException(500, "Пустой ответ сервера")
    }

    suspend fun register(b: RegisterBody): AuthResp = AppJson.decodeFromString(
        call("POST", "/api/register", AppJson.encodeToString(b))
    )

    suspend fun logout() { call("POST", "/api/logout") }

    // --- admin / moderation ---
    suspend fun users(): List<AdminUser> =
        AppJson.decodeFromString<UsersResp>(call("GET", "/api/admin/users")).users

    suspend fun requests(): RequestsResp =
        AppJson.decodeFromString(call("GET", "/api/admin/requests"))

    suspend fun codes(): List<InviteCode> =
        AppJson.decodeFromString<CodesResp>(call("GET", "/api/admin/codes")).codes

    suspend fun approve(id: Long) { call("POST", "/api/admin/requests/$id/approve") }
    suspend fun reject(id: Long) { call("POST", "/api/admin/requests/$id/reject") }
    suspend fun createCode() { call("POST", "/api/admin/codes") }
    suspend fun revokeCode(id: Long) { call("POST", "/api/admin/codes/$id/revoke") }

    suspend fun ban(id: Long, minutes: Int) {
        call("POST", "/api/admin/users/$id/ban", AppJson.encodeToString(DurationBody(minutes)))
    }

    suspend fun mute(id: Long, minutes: Int) {
        call("POST", "/api/admin/users/$id/mute", AppJson.encodeToString(DurationBody(minutes)))
    }

    suspend fun setRole(id: Long, role: String) {
        call("POST", "/api/admin/users/$id/role", AppJson.encodeToString(RoleBody(role)))
    }
}
