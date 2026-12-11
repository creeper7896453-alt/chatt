package app.chatik

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
private val dateTimeFmt = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault())

fun fmtTime(iso: String): String = runCatching { timeFmt.format(Instant.parse(iso)) }.getOrDefault("")
fun fmtDateTime(iso: String): String = runCatching { dateTimeFmt.format(Instant.parse(iso)) }.getOrDefault(iso)
fun isFuture(iso: String?): Boolean = iso != null && runCatching { Instant.parse(iso).isAfter(Instant.now()) }.getOrDefault(false)

fun isStaff(role: String) = role == "moderator" || role == "admin" || role == "main_admin"

fun roleLabel(role: String): String = when (role) {
    "main_admin" -> "главный админ"
    "admin" -> "админ"
    "moderator" -> "модер"
    else -> ""
}

/** Зеркало серверных правил (сервер всё равно проверяет сам). */
fun canModerate(actor: Me, target: AdminUser, action: String): Boolean {
    if (actor.username == target.username) return false
    if (target.role == "main_admin" || target.role == "admin") return actor.role == "main_admin"
    if (actor.role == "moderator") return action == "mute" && target.role == "user"
    return actor.role == "admin" || actor.role == "main_admin"
}

@Composable
fun PickDialog(title: String, options: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                options.forEach { (label, action) ->
                    TextButton(onClick = { action(); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
