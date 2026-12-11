package app.chatik

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class UiState(
    val booting: Boolean = true,
    val me: Me? = null,
    val authBusy: Boolean = false,
    val authError: String? = null,
    val authInfo: String? = null,
    val messages: List<Msg> = emptyList(),
    val online: List<OnlineUser> = emptyList(),
    val connected: Boolean = false,
    val notice: String? = null,
    val adminBusy: Boolean = false,
    val users: List<AdminUser> = emptyList(),
    val pending: List<JoinRequest> = emptyList(),
    val decided: List<JoinRequest> = emptyList(),
    val codes: List<InviteCode> = emptyList(),
)

private fun errText(e: Throwable): String = when (e) {
    is ApiException -> e.message ?: "Ошибка"
    is IOException -> "Нет связи с сервером"
    else -> "Что-то пошло не так"
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val api = Api(app)
    private val socket = ChatSocket(api)
    private val _s = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _s.asStateFlow()

    init {
        viewModelScope.launch { socket.events.collect(::onSocket) }
        viewModelScope.launch {
            try {
                startSession(api.me())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _s.update { it.copy(booting = false) }
            }
        }
    }

    private fun startSession(me: Me) {
        _s.update {
            UiState(booting = false, me = me)
        }
        socket.connect()
    }

    // ---------- auth ----------
    fun login(username: String, password: String) {
        _s.update { it.copy(authBusy = true, authError = null, authInfo = null) }
        viewModelScope.launch {
            try {
                startSession(api.login(username.trim(), password))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _s.update { it.copy(authBusy = false, authError = errText(e)) }
            }
        }
    }

    fun register(username: String, password: String, displayName: String, code: String, comment: String) {
        _s.update { it.copy(authBusy = true, authError = null, authInfo = null) }
        viewModelScope.launch {
            try {
                val r = api.register(RegisterBody(username.trim(), password, displayName.trim(), comment.trim(), code.trim()))
                val u = r.user
                if (r.instant && u != null) startSession(u)
                else _s.update { it.copy(authBusy = false, authInfo = r.message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _s.update { it.copy(authBusy = false, authError = errText(e)) }
            }
        }
    }

    fun logout() {
        socket.disconnect()
        viewModelScope.launch {
            runCatching { api.logout() }
            api.jar.clear()
            _s.value = UiState(booting = false)
        }
    }

    private fun forceLogout(reason: String) {
        socket.disconnect()
        api.jar.clear()
        _s.value = UiState(booting = false, authError = reason)
    }

    // ---------- chat ----------
    fun send(text: String) {
        val t = text.trim()
        if (t.isNotEmpty()) socket.send(t)
    }

    fun deleteMessage(id: Long) = socket.deleteMessage(id)
    fun reconnect() = socket.connect()
    fun clearNotice() = _s.update { it.copy(notice = null) }

    private fun onSocket(ev: SocketEvent) {
        when (ev) {
            SocketEvent.Connected -> _s.update { it.copy(connected = true) }
            is SocketEvent.Disconnected -> _s.update { it.copy(connected = false) }
            is SocketEvent.History -> _s.update { it.copy(messages = ev.list) }
            is SocketEvent.NewMsg -> _s.update { it.copy(messages = (it.messages + ev.msg).takeLast(500)) }
            is SocketEvent.Deleted -> _s.update { s -> s.copy(messages = s.messages.filterNot { it.id == ev.id }) }
            is SocketEvent.Online -> _s.update { it.copy(online = ev.list) }
            is SocketEvent.RoleUpdated -> _s.update { it.copy(me = it.me?.copy(role = ev.role)) }
            is SocketEvent.Moderation -> when (ev.type) {
                "banned" -> forceLogout("Вы заблокированы администратором")
                "muted" -> _s.update { it.copy(notice = "Вы замучены" + (ev.until?.let { u -> " до ${fmtDateTime(u)}" } ?: "")) }
            }
            is SocketEvent.ConnectError -> {
                _s.update { it.copy(connected = false) }
                if (ev.message.contains("unauthorized", ignoreCase = true)) verifySession()
            }
        }
    }

    // сервер держит сессии в памяти: после рестарта сервера кука протухает
    private fun verifySession() = viewModelScope.launch {
        try {
            api.me()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.code == 401 || e.code == 403) forceLogout("Сессия истекла, войдите снова")
        } catch (_: Exception) {
        }
    }

    // ---------- admin ----------
    private suspend fun refreshAdmin() {
        val u = api.users()
        val r = api.requests()
        val c = api.codes()
        _s.update { it.copy(users = u, pending = r.pending, decided = r.decided, codes = c) }
    }

    fun loadAdmin() {
        _s.update { it.copy(adminBusy = true) }
        viewModelScope.launch {
            try {
                refreshAdmin()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _s.update { it.copy(notice = errText(e)) }
            } finally {
                _s.update { it.copy(adminBusy = false) }
            }
        }
    }

    private fun adminAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                refreshAdmin()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _s.update { it.copy(notice = errText(e)) }
            }
        }
    }

    fun approve(id: Long) = adminAction { api.approve(id) }
    fun reject(id: Long) = adminAction { api.reject(id) }
    fun createCode() = adminAction { api.createCode() }
    fun revokeCode(id: Long) = adminAction { api.revokeCode(id) }
    fun ban(id: Long, minutes: Int) = adminAction { api.ban(id, minutes) }
    fun mute(id: Long, minutes: Int) = adminAction { api.mute(id, minutes) }
    fun setRole(id: Long, role: String) = adminAction { api.setRole(id, role) }

    override fun onCleared() {
        socket.disconnect()
    }
}
