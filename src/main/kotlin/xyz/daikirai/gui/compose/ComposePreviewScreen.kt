package xyz.daikirai.gui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import net.minecraft.client.Minecraft
import net.minecraft.command.CommandBase
import net.minecraft.command.ICommandSender
import org.lwjgl.input.Keyboard
import xyz.daikirai.gui.onyx.menu.MenuStyle
import kotlin.math.roundToInt

internal val gallerySize = DpSize(420.dp, 352.dp)

internal enum class ComposeDemo(val label: String) {
    CONTROLS("Material controls"),
    INDICATOR("Morphing loading indicator"),
    POPUP("Expressive dropdown menu")
}

internal class ComposeGalleryState(style: MenuStyle) {
    var demo by mutableStateOf<ComposeDemo?>(null)
        private set
    var popupExpanded by mutableStateOf(false)
    var popupStyle by mutableStateOf(style)
    var darkControls by mutableStateOf(true)
    var level by mutableStateOf(0.5f)

    fun open(demo: ComposeDemo) {
        this.demo = demo
        popupExpanded = demo == ComposeDemo.POPUP
    }

    fun back() {
        popupExpanded = false
        demo = null
    }
}

class ComposePreviewScreen : ComposeGuiScreen() {
    override val centeredComposeSize = gallerySize
    private val style = MenuStyle.current()
    private val palette = MenuStylePalette.read(style == MenuStyle.ANDROID)
    private val gallery = ComposeGalleryState(style)

    @Composable
    override fun Content() = ComposeGallery(gallery, palette)

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            when {
                gallery.popupExpanded -> gallery.popupExpanded = false
                gallery.demo != null -> gallery.back()
                else -> super.keyTyped(typedChar, keyCode)
            }
        } else {
            super.keyTyped(typedChar, keyCode)
        }
    }

    class Command : CommandBase() {
        companion object {
            private var openRequested = false

            @JvmStatic
            fun openIfRequested(minecraft: Minecraft) {
                if (!openRequested) return
                openRequested = false
                minecraft.displayGuiScreen(ComposePreviewScreen())
            }
        }

        override fun getCommandName() = "composeui"
        override fun getCommandUsage(sender: ICommandSender) = "/composeui"
        override fun getRequiredPermissionLevel() = 0
        override fun processCommand(sender: ICommandSender, args: Array<String>) {
            // Chat closes after the command returns. Open the gallery from the client tick.
            openRequested = true
        }
    }
}

@Composable
internal fun ComposeGallery(state: ComposeGalleryState, palette: MenuStylePalette) {
    val demo = state.demo
    val dark = if (demo == ComposeDemo.CONTROLS) state.darkControls else palette.dark
    val accent = if (demo == ComposeDemo.CONTROLS) {
        if (dark) Color(0xFFB5C4FF) else Color(0xFF4457A3)
    } else {
        palette.accent
    }
    val colors = remember(dark, accent) {
        if (dark) darkColorScheme(primary = accent) else lightColorScheme(primary = accent)
    }
    ClientComposeTheme(colors) {
        Box(Modifier.fillMaxSize().padding(8.dp)) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            demo?.label ?: "Compose UI",
                            modifier = Modifier.weight(1f),
                            style = if (demo == null) MaterialTheme.typography.headlineSmall
                                else MaterialTheme.typography.titleLarge
                        )
                        if (demo != null) TextButton(onClick = state::back) { Text("Back") }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp)) {
                        when (demo) {
                            null -> DemoChooser(state::open)
                            ComposeDemo.CONTROLS -> ControlsDemo(state)
                            ComposeDemo.INDICATOR -> IndicatorDemo()
                            ComposeDemo.POPUP -> Unit
                        }
                    }
                }
            }
            if (demo == ComposeDemo.POPUP) {
                MenuStylePopup(
                    palette = palette,
                    selectedStyle = state.popupStyle,
                    expanded = state.popupExpanded,
                    onToggle = { state.popupExpanded = !state.popupExpanded },
                    onDismiss = { state.popupExpanded = false },
                    onAnchorPlaced = {},
                    onSelect = {
                        state.popupStyle = it
                        state.popupExpanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DemoChooser(onOpen: (ComposeDemo) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ComposeDemo.entries.forEachIndexed { index, demo ->
            val shape = when (index) {
                0 -> RoundedCornerShape(22.dp, 22.dp, 8.dp, 8.dp)
                ComposeDemo.entries.lastIndex -> RoundedCornerShape(8.dp, 8.dp, 22.dp, 22.dp)
                else -> RoundedCornerShape(8.dp)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(role = Role.Button) { onOpen(demo) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val ink = MaterialTheme.colorScheme.onSecondaryContainer
                Text(demo.label, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.titleMedium)
                Text("›", color = ink, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

@Composable
private fun ControlsDemo(state: ComposeGalleryState) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dark theme")
            Switch(checked = state.darkControls, onCheckedChange = { state.darkControls = it })
        }
        Text("Level ${(state.level * 100).roundToInt()}%")
        Slider(value = state.level, onValueChange = { state.level = it })
        Button(onClick = {
            state.darkControls = true
            state.level = 0.5f
        }) { Text("Reset") }
    }
}

@Composable
private fun IndicatorDemo() {
    val elapsed = remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        val first = withFrameNanos { it }
        while (true) elapsed.value = withFrameNanos { it - first }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        MorphingLoadingIndicator(Modifier.size(64.dp), { elapsed.value })
    }
}
