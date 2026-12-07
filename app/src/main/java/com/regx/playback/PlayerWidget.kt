@file:OptIn(UnstableApi::class)

package com.regx.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.regx.MainActivity
import com.regx.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The ReGx home-screen widget: cover, title, artist and previous / play-pause / next. Buttons send
 * media-button events through Media3's MediaButtonReceiver (which can start playback even when
 * ReGx isn't running); tapping the rest opens the player.
 */
class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Nothing known yet (the service pushes real state while it runs).
        manager.updateAppWidget(ids, PlayerWidgetUpdater.views(context, null, null, playing = false, art = null))
    }
}

/** Pushes the player's state to every ReGx widget; lives in [PlaybackService]. */
class PlayerWidgetUpdater(private val context: Context, private val player: Player) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var artJob: Job? = null
    private var art: Bitmap? = null
    private var artFor: String? = null

    init { push() }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_MEDIA_METADATA_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED)) push()
    }

    private fun push() {
        val item: MediaItem? = player.currentMediaItem
        val m: MediaMetadata? = item?.mediaMetadata
        val artUri = m?.artworkUri?.toString()
        if (artUri != artFor) {
            artFor = artUri
            art = null
            artJob?.cancel()
            if (artUri != null) artJob = scope.launch {
                val result = SingletonImageLoader.get(context).execute(
                    ImageRequest.Builder(context).data(artUri).size(256).allowHardware(false).build()
                )
                art = result.image?.toBitmap()
                update(m)
            }
        }
        update(m)
    }

    private fun update(m: MediaMetadata?) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PlayerWidget::class.java))
        if (ids.isEmpty()) return
        manager.updateAppWidget(ids, views(context, m?.title?.toString(), m?.artist?.toString(), player.playWhenReady, art))
    }

    fun release() {
        player.removeListener(this)
        scope.cancel()
    }

    companion object {
        fun views(context: Context, title: String?, artist: String?, playing: Boolean, art: Bitmap?): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_player).apply {
                setTextViewText(R.id.widget_title, title ?: "ReGx")
                setTextViewText(R.id.widget_artist, artist ?: "Tap to open")
                if (art != null) setImageViewBitmap(R.id.widget_art, art) else setImageViewResource(R.id.widget_art, R.drawable.ic_widget_art)
                setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
                setContentDescription(R.id.widget_play, if (playing) "Pause" else "Play")
                setOnClickPendingIntent(R.id.widget_prev, mediaButton(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
                setOnClickPendingIntent(R.id.widget_play, mediaButton(context, if (playing) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY))
                setOnClickPendingIntent(R.id.widget_next, mediaButton(context, KeyEvent.KEYCODE_MEDIA_NEXT))
                val open = PendingIntent.getActivity(
                    context, 1,
                    Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PLAYER).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                setOnClickPendingIntent(R.id.widget_root, open)
            }

        private fun mediaButton(context: Context, keyCode: Int): PendingIntent {
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setComponent(ComponentName(context, androidx.media3.session.MediaButtonReceiver::class.java))
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            return PendingIntent.getBroadcast(context, keyCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}
