package io.github.supertoq.music.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
        SettingsPage(title = stringResource(R.string.title_player_widget), onBack = onCancel) {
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
            WidgetConfigActions(stringResource(if (changing) R.string.button_save else R.string.button_add_widget), enabled = true, onCancel = onCancel) {
                onDone(opacity)
            }
        }
    }
}

/**
 * The widget in its two-row form over a checked ground, standing for the wallpaper: how much shows through the black.
 * A sketch of it – grey blocks for the cover and the texts – not the widget itself.
 */
@Composable
private fun WidgetPreview(opacity: Int) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        // Large, for judging how much shows through: wider than any of the widget's forms on the home screen
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).checks().padding(horizontal = 12.dp, vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.8f).clip(shape).background(ComposeColor.Black.copy(alpha = opacity / 100f)).padding(14.dp),
        ) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxHeight().aspectRatio(1f).background(ComposeColor(0xFF2A2A2A)))
                Column(Modifier.padding(start = 16.dp).weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                    Bar(0.35f, 8.dp, ComposeColor(0xFFFFA243))
                    Bar(0.8f, 14.dp, ComposeColor(0xFFF2F2F2))
                    Bar(0.55f, 10.dp, ComposeColor(0xFF9A9A9A))
                    Bar(0.3f, 8.dp, ComposeColor(0xFF9A9A9A))
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).background(ComposeColor(0xFF1C1C1C), CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.size(48.dp).background(ComposeColor(0xFFF2F2F2), CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.size(36.dp).background(ComposeColor(0xFF1C1C1C), CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(width: Float, height: Dp, color: ComposeColor) {
    Box(Modifier.padding(top = 6.dp).fillMaxWidth(width).height(height).clip(RoundedCornerShape(height / 2)).background(color))
}

/** A light and grey checked ground, as image editors show what is clear. */
private fun Modifier.checks(): Modifier = drawBehind {
    drawRect(ComposeColor(0xFFE6E6E6))
    val cell = CHECK.toPx()
    val columns = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (row in 0 until rows) for (column in 0 until columns) {
        if ((row + column) % 2 == 1) drawRect(ComposeColor(0xFFBDBDBD), Offset(column * cell, row * cell), Size(cell, cell))
    }
}

private val CHECK = 16.dp
