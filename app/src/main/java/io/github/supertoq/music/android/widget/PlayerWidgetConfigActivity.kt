package io.github.supertoq.music.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.supertoq.music.android.MusicApplication
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.RingThumb
import io.github.supertoq.music.android.ui.components.SettingsGroupHeader
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.ThickTrack
import io.github.supertoq.music.android.ui.theme.MusicTheme
import kotlin.math.roundToInt

/**
 * The Player widget's surface: how opaque its black is, from 40 to 100 %, 85 % when placed. Opened by the launcher
 * when the widget is placed – Back or Cancel then leave no widget – and again from the widget's settings.
 */
class PlayerWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Until Add widget: the launcher places nothing
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val app = application as MusicApplication
        // Set here before: changed from the widget's settings
        val changing = app.playerWidgets.has(id)
        val opacity = app.playerWidgets.opacity(id)
        setContent {
            MusicTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    PlayerWidgetConfig(
                        saved = opacity,
                        changing = changing,
                        onCancel = ::finish,
                        onDone = { chosen ->
                            app.playerWidgets.put(id, chosen)
                            app.widgets.start(redraw = true)
                            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerWidgetConfig(saved: Int, changing: Boolean, onCancel: () -> Unit, onDone: (Int) -> Unit) {
    val range = PlayerWidgetStore.OPACITY_RANGE
    val track = range.first.toFloat()..range.last.toFloat()
    val slider = remember { SliderState(value = saved.toFloat(), trackRange = track) }
    val opacity = slider.value.roundToInt()
    val label = stringResource(R.string.label_widget_opacity)
    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
        // A full-screen dialog: X leaves it unsaved, Add widget (Save, for a placed one) at the bar's end
        SettingsPage(
            title = stringResource(R.string.title_player_widget),
            onBack = onCancel,
            close = true,
            actions = { WidgetConfirm(stringResource(if (changing) R.string.button_save else R.string.button_add_widget), enabled = true) { onDone(opacity) } },
        ) {
            WidgetPreview(opacity)
            Column(Modifier.padding(top = 16.dp)) {
                SettingsGroupHeader(stringResource(R.string.label_widget_background))
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.desc_widget_opacity), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                stringResource(R.string.label_percent, opacity),
                                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        // No stops, as the codec label's opacity; the preview follows the finger
                        Slider(
                            state = slider,
                            onValueChange = { slider.value = it.roundToInt().toFloat() },
                            thumb = { RingThumb() },
                            track = { ThickTrack(it, track) },
                            modifier = Modifier.semantics { contentDescription = label },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The widget itself as at 2×4 – what it shows now, its real layout – over a colourful ground standing for a wallpaper,
 * its black as opaque as the slider says. Only to look at: taps don't reach it.
 */
@Composable
private fun WidgetPreview(opacity: Int) {
    val context = LocalContext.current
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(WALLPAPER))
            .padding(horizontal = 12.dp, vertical = 32.dp)
            .clearAndSetSemantics {},
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(PREVIEW_HEIGHT)) {
            val width = maxWidth.value.toInt()
            val views = remember(width) { PlayerWidgetProvider.preview(context, width, PREVIEW_HEIGHT.value.toInt()) }
            key(views) {
                AndroidView(
                    factory = { inside -> views.apply(inside, FrameLayout(inside)) },
                    update = { widget -> widget.findViewById<ImageView>(R.id.widget_bg)?.imageAlpha = opacity * 255 / 100 },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Over it, taking every touch: its buttons would play, its cover open the app
            Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
        }
    }
}

/** Two rows on the HyperOS launcher of a Xiaomi 15. */
private val PREVIEW_HEIGHT = 192.dp

/** A soft wallpaper of warm and cool colours: the black's opacity shows against light and dark alike. */
private val WALLPAPER = listOf(ComposeColor(0xFF3A2F6B), ComposeColor(0xFFB8503A), ComposeColor(0xFFE2A546), ComposeColor(0xFF3F7F8C))
