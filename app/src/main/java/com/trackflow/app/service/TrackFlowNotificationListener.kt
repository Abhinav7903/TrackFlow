package com.trackflow.app.service

import android.app.Notification
import android.content.ComponentName
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.trackflow.app.TrackFlowApplication
import com.trackflow.app.core.MusicProvider
import com.trackflow.app.data.repository.NotificationAccess
import com.trackflow.app.provider.MediaSessionExtractor
import com.trackflow.app.provider.NotificationPayload
import com.trackflow.app.provider.PlaybackProviderFactory
import com.trackflow.app.provider.ProviderParseResult
import com.trackflow.app.provider.RawPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Reads media notifications and MediaSessions for the one provider selected by
 * the user. Notifications from every other package are discarded immediately.
 *
 * No generic media recording is implemented.
 */
class TrackFlowNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val controllers = mutableMapOf<String, MediaController>()
    private val controllerCallbacks = mutableMapOf<String, MediaController.Callback>()

    @Volatile
    private var selectedProvider: MusicProvider? = null

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
            handleActiveSessions(sessions)
        }

    private val container
        get() = (application as TrackFlowApplication).container

    override fun onCreate() {
        super.onCreate()
        serviceScope.launch {
            container.settings.selectedProviderFlow.collectLatest { provider ->
                selectedProvider = provider
                val allowed = provider?.packageName
                controllers.keys
                    .filter { it != allowed }
                    .forEach { releaseController(it) }
                if (provider != null) {
                    refreshActiveSessions()
                    processActiveNotifications(provider)
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        container.providerHealth.setServiceConnected(true)
        val provider = selectedProvider ?: run {
            serviceScope.launch {
                selectedProvider = container.settings.selectedProviderFlow.first()
            }
            null
        }
        registerSessionListener()
        refreshActiveSessions()
        if (provider != null) processActiveNotifications(provider)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        container.providerHealth.setServiceConnected(false)
        unregisterSessionListener()
        controllers.keys.toList().forEach { releaseController(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        val provider = selectedProvider ?: return
        val notification = sbn?.notification ?: return
        if (sbn.packageName != provider.packageName) return

        val token = MediaSessionExtractor.mediaSessionToken(notification)
        if (token != null) {
            val existing = controllers[provider.packageName]
            if (existing == null || existing.sessionToken != token) {
                adoptController(provider, notification)
            } else {
                processSnapshot(provider, notification, existing)
            }
        } else {
            val controller = controllers[provider.packageName]
            if (controller != null) {
                processSnapshot(provider, notification, controller)
            } else {
                processSnapshot(provider, notification, null)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        val provider = selectedProvider ?: return
        val packageName = sbn?.packageName ?: return
        if (packageName != provider.packageName) return
        val controller = controllers[provider.packageName]
        if (controller == null) {
            serviceScope.launch { container.playbackRepository.onStopped(provider) }
            return
        }
        val state = controller.playbackState
        when {
            state?.state == android.media.session.PlaybackState.STATE_PLAYING -> Unit
            MediaSessionExtractor.isStopped(state) -> {
                releaseController(provider.packageName)
                serviceScope.launch { container.playbackRepository.onStopped(provider) }
            }
            else -> processSnapshot(provider, null, controller)
        }
    }

    override fun onDestroy() {
        unregisterSessionListener()
        controllers.keys.toList().forEach { releaseController(it) }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerSessionListener() {
        runCatching {
            val manager = getSystemService(MediaSessionManager::class.java)
            manager?.addOnActiveSessionsChangedListener(
                activeSessionsListener,
                ComponentName(this, TrackFlowNotificationListener::class.java),
            )
        }
    }

    private fun unregisterSessionListener() {
        runCatching {
            getSystemService(MediaSessionManager::class.java)
                ?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        }
    }

    private fun refreshActiveSessions() {
        val provider = selectedProvider ?: return
        runCatching {
            val manager = getSystemService(MediaSessionManager::class.java) ?: return
            val sessions = manager.getActiveSessions(
                ComponentName(this, TrackFlowNotificationListener::class.java),
            )
            sessions.filter { it.packageName == provider.packageName }.forEach { adoptController(provider, null, it) }
        }
    }

    private fun handleActiveSessions(sessions: List<MediaController>?) {
        val provider = selectedProvider ?: return
        if (!NotificationAccess.isGranted(this)) return
        val matching = sessions.orEmpty().filter { it.packageName == provider.packageName }
        matching.forEach { adoptController(provider, null, it) }
        val activeTokens = matching.map { it.sessionToken }.toSet()
        controllers
            .filterKeys { it == provider.packageName }
            .forEach { (packageName, controller) ->
                if (controller.sessionToken !in activeTokens) releaseController(packageName)
            }
    }

    private fun adoptController(
        provider: MusicProvider,
        notification: Notification?,
        supplied: MediaController? = null,
    ) {
        val controller = supplied ?: run {
            val token = notification?.let { MediaSessionExtractor.mediaSessionToken(it) }
                ?: return
            runCatching { MediaController(this, token) }.getOrNull() ?: return
        }
        if (controller.packageName != provider.packageName) return
        val existing = controllers[provider.packageName]
        if (existing != null && existing.sessionToken == controller.sessionToken) {
            processSnapshot(provider, notification, existing)
            return
        }
        existing?.let { releaseController(provider.packageName) }
        controllers[provider.packageName] = controller
        val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) {
                    if (controllers[provider.packageName]?.sessionToken != controller.sessionToken) return
                    if (state?.state == android.media.session.PlaybackState.STATE_STOPPED ||
                        state?.state == android.media.session.PlaybackState.STATE_NONE ||
                        state?.state == android.media.session.PlaybackState.STATE_ERROR
                    ) {
                        serviceScope.launch { container.playbackRepository.onStopped(provider) }
                    } else {
                        processSnapshot(provider, null, controller)
                    }
                }

                override fun onMetadataChanged(metadata: android.media.MediaMetadata?) {
                    if (controllers[provider.packageName]?.sessionToken != controller.sessionToken) return
                    if (MediaSessionExtractor.isStopped(controller.playbackState)) return
                    processSnapshot(provider, null, controller)
                }

                override fun onSessionDestroyed() {
                    releaseController(provider.packageName)
                    serviceScope.launch { container.playbackRepository.onStopped(provider) }
                }
        }
        controllerCallbacks[provider.packageName] = callback
        runCatching { controller.registerCallback(callback) }
        processSnapshot(provider, notification, controller)
    }

    private fun processSnapshot(
        provider: MusicProvider,
        notification: Notification?,
        controller: MediaController?,
    ) {
        if (selectedProvider != provider) return
        val media = controller?.let {
            runCatching { MediaSessionExtractor.fromController(it) }.getOrNull()
        }
        if (controller != null && MediaSessionExtractor.isStopped(controller.playbackState) && media?.title == null) {
            serviceScope.launch { container.playbackRepository.onStopped(provider) }
            return
        }
        val payload = notification?.let { MediaSessionExtractor.fromNotification(it, provider.packageName) }
            ?: NotificationPayload(
                packageName = provider.packageName,
                postedAt = System.currentTimeMillis(),
                hasMediaSession = controller != null,
            )
        val adapter = PlaybackProviderFactory.get(provider)
        serviceScope.launch {
            when (val result = adapter.parse(payload, media)) {
                is ProviderParseResult.Success -> container.playbackRepository.onPlayback(result.playback)
                is ProviderParseResult.Unavailable ->
                    container.playbackRepository.onDetectionError(provider, result.reason)
                ProviderParseResult.NotPlayback -> Unit
            }
        }
    }

    private fun processActiveNotifications(provider: MusicProvider) {
        val notifications = runCatching { activeNotifications }.getOrNull() ?: return
        notifications
            .filter { it.packageName == provider.packageName }
            .forEach { sbn ->
                val token = MediaSessionExtractor.mediaSessionToken(sbn.notification)
                if (token != null) adoptController(provider, sbn.notification) else
                    processSnapshot(provider, sbn.notification, controllers[provider.packageName])
            }
    }

    private fun releaseController(packageName: String) {
        val controller = controllers.remove(packageName) ?: return
        val callback = controllerCallbacks.remove(packageName) ?: return
        runCatching { controller.unregisterCallback(callback) }
    }
}
