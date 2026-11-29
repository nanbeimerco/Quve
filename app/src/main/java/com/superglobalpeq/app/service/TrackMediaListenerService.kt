package com.superglobalpeq.app.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import com.superglobalpeq.app.model.PlayedTrackSnapshot

/**
 * Observes active [MediaSession]s for whitelisted media apps and notifies [PeqEngineManager]
 * when the current track changes.
 */
class TrackMediaListenerService : NotificationListenerService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var sessionManager: MediaSessionManager? = null
    private val trackedControllers = LinkedHashMap<MediaSession.Token, TrackedController>()

    private data class TrackedController(
        val controller: MediaController,
        val callback: MediaController.Callback,
        var lastChangedMs: Long = System.currentTimeMillis()
    )

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncControllers(controllers.orEmpty())
        scheduleEvaluate()
    }

    private val evaluateRunnable = Runnable {
        evaluateAndEmit()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        registerSessionListener()
        scheduleEvaluate(immediate = true)
        PeqEngineManager.refreshNotificationListenerStatus()
    }

    override fun onListenerDisconnected() {
        unregisterAllControllers()
        if (instance === this) {
            instance = null
        }
        PeqEngineManager.refreshNotificationListenerStatus()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(evaluateRunnable)
        unregisterAllControllers()
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    private fun registerSessionListener() {
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        sessionManager = manager
        val component = ComponentName(this, TrackMediaListenerService::class.java)
        try {
            manager.removeOnActiveSessionsChangedListener(activeSessionsListener)
        } catch (_: Throwable) {
        }
        try {
            manager.addOnActiveSessionsChangedListener(activeSessionsListener, component, mainHandler)
            syncControllers(manager.getActiveSessions(component))
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification access not granted for MediaSessionManager", se)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to register active session listener", t)
        }
    }

    private fun refreshNow() {
        val manager = sessionManager ?: (getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager)
            ?: return
        sessionManager = manager
        val component = ComponentName(this, TrackMediaListenerService::class.java)
        try {
            syncControllers(manager.getActiveSessions(component))
            scheduleEvaluate(immediate = true)
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException refreshing media sessions", se)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed refreshing media sessions", t)
        }
    }

    private fun syncControllers(controllers: List<MediaController>) {
        val allowed = PeqEngineManager.currentTrackEqAllowedPackages()
        val incomingTokens = controllers.mapTo(HashSet()) { it.sessionToken }

        val iterator = trackedControllers.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in incomingTokens || entry.value.controller.packageName !in allowed) {
                runCatching { entry.value.controller.unregisterCallback(entry.value.callback) }
                iterator.remove()
            }
        }

        for (controller in controllers) {
            if (controller.packageName !in allowed) continue
            val token = controller.sessionToken
            if (token in trackedControllers) continue

            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    trackedControllers[token]?.lastChangedMs = System.currentTimeMillis()
                    scheduleEvaluate()
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    trackedControllers[token]?.lastChangedMs = System.currentTimeMillis()
                    scheduleEvaluate()
                }

                override fun onSessionDestroyed() {
                    trackedControllers.remove(token)?.let { removed ->
                        runCatching { removed.controller.unregisterCallback(removed.callback) }
                    }
                    scheduleEvaluate()
                }
            }
            trackedControllers[token] = TrackedController(
                controller = controller,
                callback = cb,
                lastChangedMs = System.currentTimeMillis()
            )
            runCatching { controller.registerCallback(cb, mainHandler) }
        }
    }

    private fun unregisterAllControllers() {
        sessionManager?.let { mgr ->
            runCatching { mgr.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        }
        trackedControllers.values.forEach { tracked ->
            runCatching { tracked.controller.unregisterCallback(tracked.callback) }
        }
        trackedControllers.clear()
    }

    private fun scheduleEvaluate(immediate: Boolean = false) {
        mainHandler.removeCallbacks(evaluateRunnable)
        if (immediate) {
            mainHandler.post(evaluateRunnable)
        } else {
            mainHandler.postDelayed(evaluateRunnable, DEBOUNCE_MS)
        }
    }

    private fun evaluateAndEmit() {
        val allowed = PeqEngineManager.currentTrackEqAllowedPackages()
        val snapshot = pickBestSnapshot(
            context = this,
            entries = trackedControllers.values.toList(),
            allowedPackages = allowed
        )
        PeqEngineManager.onObservedMediaTrackChanged(snapshot)
    }

    private fun pickBestSnapshot(
        context: Context,
        entries: List<TrackedController>,
        allowedPackages: Set<String>
    ): PlayedTrackSnapshot? {
        if (allowedPackages.isEmpty() || entries.isEmpty()) return null
        val candidates = entries.mapNotNull { entry ->
            val ctrl = entry.controller
            if (ctrl.packageName !in allowedPackages) return@mapNotNull null
            val meta = ctrl.metadata ?: return@mapNotNull null
            val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            val artist = (meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))
                ?.trim()
                .orEmpty()
            val album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
            val state = ctrl.playbackState?.state
            val isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            val isStopped = state == PlaybackState.STATE_STOPPED || state == PlaybackState.STATE_NONE
            val priority = when {
                isPlaying -> 2
                !isStopped -> 1
                else -> 0
            }
            Triple(
                priority to entry.lastChangedMs,
                isPlaying,
                PlayedTrackSnapshot(
                    packageName = ctrl.packageName,
                    appLabel = resolveAppLabel(context, ctrl.packageName),
                    title = title,
                    artist = artist,
                    album = album,
                    isPlaying = isPlaying,
                    updatedAtEpochMs = entry.lastChangedMs
                )
            )
        }

        val best = candidates.maxWithOrNull(
            compareBy<Triple<Pair<Int, Long>, Boolean, PlayedTrackSnapshot>> { it.first.first }
                .thenBy { it.first.second }
        ) ?: return null
        return best.third
    }

    companion object {
        private const val TAG = "TrackMediaListener"
        private const val DEBOUNCE_MS = 180L

        @Volatile
        private var instance: TrackMediaListenerService? = null

        fun isNotificationListenerEnabled(context: Context): Boolean {
            val component = ComponentName(context, TrackMediaListenerService::class.java)
            val flat = component.flattenToString()
            val flatShort = component.flattenToShortString()
            val enabled = runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull().orEmpty()
            if (enabled.isEmpty()) return false
            return enabled.split(':').any { token ->
                val trimmed = token.trim()
                trimmed.equals(flat, ignoreCase = true) || trimmed.equals(flatShort, ignoreCase = true)
            }
        }

        fun requestRefresh(context: Context) {
            val active = instance
            if (active != null) {
                active.mainHandler.post { active.refreshNow() }
                return
            }
            if (!isNotificationListenerEnabled(context)) {
                PeqEngineManager.onObservedMediaTrackChanged(null)
                return
            }
            // Fallback query when listener has permission even before onListenerConnected finishes.
            val mgr = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val component = ComponentName(context, TrackMediaListenerService::class.java)
            val allowed = PeqEngineManager.currentTrackEqAllowedPackages()
            val controllers = runCatching { mgr.getActiveSessions(component) }.getOrElse { emptyList() }
            val best = controllers.asSequence()
                .filter { it.packageName in allowed }
                .mapNotNull { ctrl ->
                    val meta = ctrl.metadata ?: return@mapNotNull null
                    val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
                    if (title.isEmpty()) return@mapNotNull null
                    val artist = (meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                        ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))
                        ?.trim()
                        .orEmpty()
                    val album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
                    val state = ctrl.playbackState?.state
                    val isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
                    PlayedTrackSnapshot(
                        packageName = ctrl.packageName,
                        appLabel = resolveAppLabel(context, ctrl.packageName),
                        title = title,
                        artist = artist,
                        album = album,
                        isPlaying = isPlaying,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                }
                .sortedByDescending { if (it.isPlaying) 1 else 0 }
                .firstOrNull()
            PeqEngineManager.onObservedMediaTrackChanged(best)
        }

        private fun resolveAppLabel(context: Context, packageName: String): String {
            return try {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
                pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { packageName }
            } catch (_: Throwable) {
                packageName
            }
        }
    }
}
