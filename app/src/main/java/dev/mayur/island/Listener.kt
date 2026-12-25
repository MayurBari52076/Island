package dev.mayur.island

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

fun PendingIntent.fire() {
    val o = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
    runCatching { send(o.toBundle()) }
}

class Listener : NotificationListenerService() {
    private val watched = mutableMapOf<MediaController, MediaController.Callback>()
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }
    private val manager by lazy { getSystemService(MediaSessionManager::class.java) }

    override fun onListenerConnected() {
        val me = ComponentName(this, Listener::class.java)
        manager.addOnActiveSessionsChangedListener(sessions, me)
        watch(manager.getActiveSessions(me))
        activeNotifications.forEach { handle(it, false) }
    }

    override fun onListenerDisconnected() {
        manager.removeOnActiveSessionsChangedListener(sessions)
        watch(emptyList())
    }

    private fun watch(list: List<MediaController>) {
        watched.forEach { (c, cb) -> c.unregisterCallback(cb); Hub.remove("media:" + c.packageName) }
        watched.clear()
        list.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = media(c)
                override fun onMetadataChanged(metadata: MediaMetadata?) = media(c)
            }
            c.registerCallback(cb); watched[c] = cb; media(c)
        }
    }

    private fun media(c: MediaController) {
        val id = "media:" + c.packageName
        val state = c.playbackState?.state
        val playing = state == PlaybackState.STATE_PLAYING
        if (!playing && state != PlaybackState.STATE_PAUSED) return Hub.remove(id)
        val m = c.metadata
        Hub.put(Live(id, Kind.MEDIA,
            m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Media",
            m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            actions = listOf(
                Act("⏮") { c.transportControls.skipToPrevious() },
                Act(if (playing) "⏸" else "▶") { if (playing) c.transportControls.pause() else c.transportControls.play() },
                Act("⏭") { c.transportControls.skipToNext() }),
            open = { c.sessionActivity?.fire() },
            until = if (playing) Long.MAX_VALUE else System.currentTimeMillis() + 30_000))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, true)
    override fun onNotificationRemoved(sbn: StatusBarNotification) = Hub.remove(sbn.key)

    private fun handle(sbn: StatusBarNotification, fresh: Boolean) {
        val n = sbn.notification
        val x = n.extras
        if (sbn.packageName == packageName || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (x.containsKey(Notification.EXTRA_MEDIA_SESSION)) return
        val max = x.getInt(Notification.EXTRA_PROGRESS_MAX)
        val chrono = x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val kind = when {
            n.category == Notification.CATEGORY_CALL -> Kind.CALL
            n.category == Notification.CATEGORY_ALARM || n.category == Notification.CATEGORY_STOPWATCH || chrono && sbn.isOngoing -> Kind.TIMER
            n.category == Notification.CATEGORY_NAVIGATION -> Kind.NAVIGATION
            max > 0 || n.category == Notification.CATEGORY_PROGRESS -> Kind.DELIVERY
            n.category == Notification.CATEGORY_MESSAGE || n.category == Notification.CATEGORY_EMAIL -> Kind.MESSAGE
            else -> return Hub.remove(sbn.key)
        }
        if (kind == Kind.MESSAGE && !fresh) return
        Hub.put(Live(sbn.key, kind,
            x.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "",
            x.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "",
            progress = if (max > 0) (x.getInt(Notification.EXTRA_PROGRESS) * 100L / max).toInt() else null,
            since = if (chrono) n.`when` else null,
            countDown = x.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
            actions = n.actions.orEmpty().filter { it.remoteInputs == null && it.actionIntent != null }
                .take(3).map { a -> Act(a.title.toString()) { a.actionIntent.fire() } },
            open = { n.contentIntent?.fire() },
            until = if (kind == Kind.MESSAGE) System.currentTimeMillis() + 6_000 else Long.MAX_VALUE))
    }
}
