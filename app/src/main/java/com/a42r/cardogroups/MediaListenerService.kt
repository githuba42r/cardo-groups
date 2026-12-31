package com.a42r.cardogroups

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

/**
 * Does nothing itself. Android only tells an app which media apps have a session ("Notification access"), so this
 * service exists to be granted that. The app reads no notifications; see [ActiveMedia].
 */
class MediaListenerService : NotificationListenerService()

/** The media app that is playing (or was last playing), found through the phone's media sessions. */
object ActiveMedia {
    fun hasAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    private fun component(context: Context) = ComponentName(context, MediaListenerService::class.java)

    fun sessions(context: Context): List<MediaController> =
        if (!hasAccess(context)) emptyList() else runCatching {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(component(context))
        }.getOrDefault(emptyList())

    /** The session that is playing, else the most recent one. */
    fun current(context: Context): MediaController? {
        val all = sessions(context)
        return all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: all.firstOrNull()
    }

    fun isPlaying(controller: MediaController?) = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
}
