package app.chatik

import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableSharedFlow
import org.json.JSONArray
import org.json.JSONObject

sealed interface SocketEvent {
    data object Connected : SocketEvent
    data class Disconnected(val reason: String) : SocketEvent
    data class ConnectError(val message: String) : SocketEvent
    data class History(val list: List<Msg>) : SocketEvent
    data class NewMsg(val msg: Msg) : SocketEvent
    data class Deleted(val id: Long) : SocketEvent
    data class Online(val list: List<OnlineUser>) : SocketEvent
    data class RoleUpdated(val role: String) : SocketEvent
    data class Moderation(val type: String, val until: String?) : SocketEvent
}

/** socket.io-клиент; сессия берётся из общего OkHttp (cookie jar). */
class ChatSocket(private val api: Api) {
    private var socket: Socket? = null
    val events = MutableSharedFlow<SocketEvent>(extraBufferCapacity = 128)

    private fun emit(e: SocketEvent) { events.tryEmit(e) }

    fun connect() {
        disconnect()
        val opts = IO.Options().apply {
            callFactory = api.http
            webSocketFactory = api.http
            transports = arrayOf("websocket")
            reconnection = true
        }
        val s = IO.socket(BuildConfig.BASE_URL, opts)

        s.on(Socket.EVENT_CONNECT) { emit(SocketEvent.Connected) }
        s.on(Socket.EVENT_DISCONNECT) { a ->
            emit(SocketEvent.Disconnected(a.firstOrNull()?.toString().orEmpty()))
        }
        s.on(Socket.EVENT_CONNECT_ERROR) { a ->
            emit(SocketEvent.ConnectError(a.firstOrNull()?.toString().orEmpty()))
        }
        s.on("history") { a ->
            runCatching {
                emit(SocketEvent.History(AppJson.decodeFromString((a[0] as JSONArray).toString())))
            }
        }
        s.on("message") { a ->
            runCatching { emit(SocketEvent.NewMsg(AppJson.decodeFromString(a[0].toString()))) }
        }
        s.on("message-deleted") { a ->
            runCatching { emit(SocketEvent.Deleted((a[0] as JSONObject).getLong("id"))) }
        }
        s.on("online") { a ->
            runCatching {
                emit(SocketEvent.Online(AppJson.decodeFromString((a[0] as JSONArray).toString())))
            }
        }
        s.on("role-updated") { a ->
            runCatching { emit(SocketEvent.RoleUpdated((a[0] as JSONObject).getString("role"))) }
        }
        s.on("moderation") { a ->
            runCatching {
                val o = a[0] as JSONObject
                emit(SocketEvent.Moderation(o.getString("type"), o.optString("until").ifBlank { null }))
            }
        }

        socket = s
        s.connect()
    }

    fun send(text: String) { socket?.emit("message", text) }
    fun deleteMessage(id: Long) { socket?.emit("admin:delete-message", id) }

    fun disconnect() {
        socket?.off()
        socket?.disconnect()
        socket = null
    }
}
