package app.chatik

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = Color(0xFF4F7A66),
    onPrimary = Color(0xFFF3EEE1),
    secondary = Color(0xFFB4762B),
    background = Color(0xFF17202B),
    onBackground = Color(0xFFF3EEE1),
    surface = Color(0xFF1E2937),
    onSurface = Color(0xFFF3EEE1),
    surfaceVariant = Color(0xFF2A3644),
    onSurfaceVariant = Color(0xFF9AA5B1),
    error = Color(0xFFD9674F),
)

@Composable
fun ChatikTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
