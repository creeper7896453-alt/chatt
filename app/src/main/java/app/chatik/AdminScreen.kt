package app.chatik

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class Dlg { Mute, Ban, Role }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(st: UiState, me: Me, vm: AppViewModel, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.loadAdmin() }
    LaunchedEffect(st.notice) {
        st.notice?.let { snack.showSnackbar(it); vm.clearNotice() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text("Панель") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← Чат") } },
                actions = { TextButton(onClick = vm::loadAdmin) { Text("Обновить") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (st.adminBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
            TabRow(selectedTabIndex = tab) {
                listOf("Заявки (${st.pending.size})", "Коды", "Люди").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            when (tab) {
                0 -> RequestsTab(st, vm)
                1 -> CodesTab(st, vm)
                else -> UsersTab(st, me, vm)
            }
        }
    }
}

@Composable
private fun RequestsTab(st: UiState, vm: AppViewModel) {
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (st.pending.isEmpty()) item { Text("Новых заявок нет", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(st.pending, key = { "p${it.id}" }) { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${r.displayName}  @${r.username}", fontWeight = FontWeight.SemiBold)
                    if (r.comment.isNotBlank()) Text(r.comment)
                    Text(fmtDateTime(r.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.approve(r.id) }) { Text("Принять") }
                        OutlinedButton(onClick = { vm.reject(r.id) }) { Text("Отклонить") }
                    }
                }
            }
        }
        if (st.decided.isNotEmpty()) {
            item { Text("Рассмотрено", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp)) }
            items(st.decided, key = { "d${it.id}" }) { r ->
                val verdict = if (r.status == "approved") "принята" else "отклонена"
                Text(
                    "@${r.username} — $verdict" + (r.decidedBy?.let { " ($it)" } ?: ""),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CodesTab(st: UiState, vm: AppViewModel) {
    val clip = LocalClipboardManager.current
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item { Button(onClick = vm::createCode, modifier = Modifier.fillMaxWidth()) { Text("Создать код") } }
        items(st.codes, key = { it.id }) { c ->
            val status = when {
                c.usedBy != null -> "использован: @${c.usedBy}"
                !c.active -> "отозван"
                else -> "активен"
            }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        Text("$status · от @${c.createdBy}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (c.active && c.usedBy == null) {
                        TextButton(onClick = { clip.setText(AnnotatedString(c.code)) }) { Text("Копир.") }
                        TextButton(onClick = { vm.revokeCode(c.id) }) { Text("Отозвать") }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsersTab(st: UiState, me: Me, vm: AppViewModel) {
    var dlg by remember { mutableStateOf<Pair<Dlg, AdminUser>?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(st.users, key = { it.id }) { u ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val label = roleLabel(u.role)
                    Text("${u.displayName}  @${u.username}" + if (label.isNotEmpty()) "  · $label" else "", fontWeight = FontWeight.SemiBold)
                    if (isFuture(u.bannedUntil)) Text("бан до ${fmtDateTime(u.bannedUntil!!)}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    if (isFuture(u.mutedUntil)) Text("мут до ${fmtDateTime(u.mutedUntil!!)}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canModerate(me, u, "mute")) TextButton(onClick = { dlg = Dlg.Mute to u }) { Text("Мут") }
                        if (me.role != "moderator" && canModerate(me, u, "ban")) TextButton(onClick = { dlg = Dlg.Ban to u }) { Text("Бан") }
                        if (me.role == "main_admin" && u.username != me.username) TextButton(onClick = { dlg = Dlg.Role to u }) { Text("Роль") }
                    }
                }
            }
        }
    }

    dlg?.let { (kind, u) ->
        val close = { dlg = null }
        when (kind) {
            Dlg.Mute -> PickDialog(
                "Мут: ${u.displayName}",
                listOf(
                    "10 минут" to { vm.mute(u.id, 10) },
                    "1 час" to { vm.mute(u.id, 60) },
                    "1 день" to { vm.mute(u.id, 1440) },
                    "Снять мут" to { vm.mute(u.id, 0) },
                ),
                close,
            )
            Dlg.Ban -> PickDialog(
                "Бан: ${u.displayName}",
                listOf(
                    "1 час" to { vm.ban(u.id, 60) },
                    "1 день" to { vm.ban(u.id, 1440) },
                    "30 дней" to { vm.ban(u.id, 43200) },
                    "Год" to { vm.ban(u.id, 525600) },
                    "Снять бан" to { vm.ban(u.id, 0) },
                ),
                close,
            )
            Dlg.Role -> PickDialog(
                "Роль: ${u.displayName}",
                listOf(
                    "Админ" to { vm.setRole(u.id, "admin") },
                    "Модер" to { vm.setRole(u.id, "moderator") },
                    "Участник" to { vm.setRole(u.id, "user") },
                ),
                close,
            )
        }
    }
}
