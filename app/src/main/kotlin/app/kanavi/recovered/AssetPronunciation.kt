package app.kanavi.recovered

import android.content.res.AssetManager
import android.media.MediaPlayer

internal class AssetPronunciation(private val assets: AssetManager) {
    private var player: MediaPlayer? = null

    fun play(path: String) {
        stop()
        val next = MediaPlayer()
        player = next
        try {
            assets.openFd(path).use { next.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            next.setOnPreparedListener { if (player === it) it.start() }
            next.setOnCompletionListener { if (player === it) stop() }
            next.setOnErrorListener { failed, _, _ ->
                if (player === failed) stop()
                true
            }
            next.prepareAsync()
        } catch (_: Exception) {
            stop()
        }
    }

    fun stop() {
        val previous = player
        player = null
        previous?.release()
    }
}
