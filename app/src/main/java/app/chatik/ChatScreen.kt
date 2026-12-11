package app.chatik

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(st: UiState, me: Me, vm: AppViewModel, onAdmin: () -> Unit) {
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(st.notice) {
        st.notice?.let { snack.showSnackbar(it); vm.clearNotice() }
    }

    var showOnline by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Msg?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val staff = isStaff(me.role)

    LaunchedEffect(st.messages.size) {
        if (st.messages.isNotEmpty()) listState.animateScrollToItem(st.messages.lastIndex)
    }

    // сервер не кладёт роль в сообщение — берём из списка «в сети»
    val roles = remember(st.online, me) { st.online.associate { it.username to it.role } + (me.username to me.role) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Чат")
                        Text(
                            if (st.connected) "${st.online.size} в сети" else "нет соединения…",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (st.connected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { showOnline = true }) { Text("Онлайн") }
                    if (staff) TextButton(onClick = onAdmin) { Text("Панель") }
                    TextButton(onClick = vm::logout) { Text("Выйти") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            if (!st.connected) {
                TextButton(onClick = vm::reconnect, modifier = Modifier.fillMaxWidth()) { Text("Переподключиться") }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(st.messages, key = { it.id }) { m ->
                    Bubble(
                        m = m,
                        mine = m.username == me.username,
                        role = roles[m.username],
                        canDelete = staff,
                        onDelete = { toDelete = m },
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Сообщение") },
                    maxLines = 5,
                )
                Button(
                    onClick = { vm.send(draft); draft = "" },
                    enabled = draft.isNotBlank() && st.connected,
                ) { Text("→") }
            }
        }
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Удалить сообщение?") },
            text = { Text("${m.displayName}: ${m.text.take(120)}") },
            confirmButton = { TextButton(onClick = { vm.deleteMessage(m.id); toDelete = null }) { Text("Удалить у всех") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Отмена") } },
        )
    }

    if (showOnline) {
        AlertDialog(
            onDismissRequest = { showOnline = false },
            title = { Text("В сети: ${st.online.size}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    st.online.forEach { u ->
                        val label = roleLabel(u.role)
                        Text(u.displayName + if (label.isNotEmpty()) "  · $label" else "")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOnline = false }) { Text("Ок") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(m: Msg, mine: Boolean, role: String?, canDelete: Boolean, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .then(if (canDelete) Modifier.combinedClickable(onClick = {}, onLongClick = onDelete) else Modifier),
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (mine) "Вы" else m.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val label = role?.let(::roleLabel).orEmpty()
                    if (label.isNotEmpty()) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text(fmtTime(m.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(m.text)
            }
        }
    }
}
