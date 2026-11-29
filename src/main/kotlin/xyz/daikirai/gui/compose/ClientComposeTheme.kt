package xyz.daikirai.gui.compose

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

private object ClientFonts {
    fun googleSans(style: String, weight: FontWeight): androidx.compose.ui.text.font.Font {
        return bundled("/assets/onyx/font/ttf/googlesansflex_24pt-$style.ttf", weight)
    }

    fun bundled(resource: String, weight: FontWeight = FontWeight.Normal): androidx.compose.ui.text.font.Font {
        // Compose's desktop resource overload calls InputStream.readAllBytes (Java 9).
        val data = checkNotNull(javaClass.getResourceAsStream(resource)) { "Missing font $resource" }
            .use { it.readBytes() }
        return Font(resource, data, weight)
    }
}

internal val materialIcons by lazy {
    FontFamily(ClientFonts.bundled("/assets/onyx/font/ttf/materialicons-regular.ttf"))
}

private val googleSans = FontFamily(
    ClientFonts.googleSans("regular", FontWeight.Normal),
    ClientFonts.googleSans("medium", FontWeight.Medium),
    ClientFonts.googleSans("semibold", FontWeight.SemiBold),
    ClientFonts.googleSans("bold", FontWeight.Bold)
)

private val clientTypography = with(Typography()) {
    copy(
        displayLarge = displayLarge.copy(fontFamily = googleSans),
        displayMedium = displayMedium.copy(fontFamily = googleSans),
        displaySmall = displaySmall.copy(fontFamily = googleSans),
        headlineLarge = headlineLarge.copy(fontFamily = googleSans),
        headlineMedium = headlineMedium.copy(fontFamily = googleSans),
        headlineSmall = headlineSmall.copy(fontFamily = googleSans),
        titleLarge = titleLarge.copy(fontFamily = googleSans),
        titleMedium = titleMedium.copy(fontFamily = googleSans),
        titleSmall = titleSmall.copy(fontFamily = googleSans),
        bodyLarge = bodyLarge.copy(fontFamily = googleSans),
        bodyMedium = bodyMedium.copy(fontFamily = googleSans),
        bodySmall = bodySmall.copy(fontFamily = googleSans),
        labelLarge = labelLarge.copy(fontFamily = googleSans),
        labelMedium = labelMedium.copy(fontFamily = googleSans),
        labelSmall = labelSmall.copy(fontFamily = googleSans)
    )
}

@Composable
internal fun ClientComposeTheme(colors: ColorScheme, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = clientTypography, content = content)
}
