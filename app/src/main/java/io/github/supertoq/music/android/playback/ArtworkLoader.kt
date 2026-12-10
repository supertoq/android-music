@file:androidx.annotation.OptIn(UnstableApi::class)

package io.github.supertoq.music.android.playback

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import io.github.supertoq.music.android.MusicApplication

private const val COVER_SCHEME = "music-cover"
private const val COVER_SIZE = 768

/** The artwork address of a track: the notification asks [ArtworkLoader] for it, whether or not there is a cover. */
fun artworkUriOf(documentUri: String): Uri = Uri.Builder()
    .scheme(COVER_SCHEME)
    .authority("track")
    .appendQueryParameter("uri", documentUri)
    .build()

/**
 * Brings the cover to the notification and lock screen: the embedded picture or the folder cover,
 * also for formats whose own extractor delivers no tags (DSD). Without a cover, a record is drawn.
 */
class ArtworkLoader(private val app: MusicApplication) : BitmapLoader {
    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val bitmap = decode(data) ?: return Futures.immediateFailedFuture(IllegalArgumentException("Not a picture"))
        return Futures.immediateFuture(bitmap)
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        if (uri.scheme != COVER_SCHEME) return Futures.immediateFailedFuture(IllegalArgumentException("Unknown address"))
        val documentUri = uri.getQueryParameter("uri")
            ?: return Futures.immediateFailedFuture(IllegalArgumentException("No track"))
        val future = SettableFuture.create<Bitmap>()
        app.appScope.launch(Dispatchers.Default) {
            try {
                val track = app.database.trackDao().libraryTracks(listOf(documentUri)).firstOrNull()
                val cover = track?.let { app.covers.load(it, COVER_SIZE) }
                future.set(cover ?: vinyl())
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    private suspend fun vinyl(): Bitmap = VinylCover.get(app.preferences.appearance.first().accent1.toArgb())

    private fun decode(data: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1024 && bounds.outHeight / (sample * 2) >= 1024) sample *= 2
        return BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
