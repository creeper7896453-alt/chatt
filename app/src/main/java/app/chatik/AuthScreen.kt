package app.chatik

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun AuthScreen(st: UiState, vm: AppViewModel) {
    var register by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var comment by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text(if (register) "Регистрация" else "Вход", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (register) "Есть код от админа — вход сразу. Нет кода — уйдёт заявка."
            else "Войдите с логином и паролем",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = username, onValueChange = { username = it }, singleLine = true,
            label = { Text("Логин") }, modifier = Modifier.fillMaxWidth(),
        )
        if (register) {
            OutlinedTextField(
                value = displayName, onValueChange = { displayName = it }, singleLine = true,
                label = { Text("Имя в чате") }, modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = password, onValueChange = { password = it }, singleLine = true,
            label = { Text("Пароль") }, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (register) {
            OutlinedTextField(
                value = code, onValueChange = { code = it }, singleLine = true,
                label = { Text("Код приглашения (необязательно)") }, modifier = Modifier.fillMaxWidth(),
            )
            if (code.isBlank()) {
                OutlinedTextField(
                    value = comment, onValueChange = { comment = it },
                    label = { Text("Комментарий к заявке") }, modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        st.authError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        st.authInfo?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Button(
            onClick = {
                if (register) vm.register(username, password, displayName, code, comment)
                else vm.login(username, password)
            },
            enabled = !st.authBusy && username.isNotBlank() && password.isNotBlank() &&
                (!register || displayName.isNotBlank()),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (st.authBusy) "…" else if (register) "Продолжить" else "Войти") }

        TextButton(onClick = { register = !register }, modifier = Modifier.fillMaxWidth()) {
            Text(if (register) "Уже есть аккаунт — войти" else "Нет аккаунта — регистрация")
        }
    }
}
