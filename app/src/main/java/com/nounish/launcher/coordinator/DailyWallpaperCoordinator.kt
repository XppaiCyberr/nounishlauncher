package com.nounish.launcher.coordinator

import com.nounish.launcher.data.DailyWallpaperRepository
import com.nounish.launcher.data.DailyWallpaperState
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates daily animated wallpaper syncing, cycling, and randomization.
 * Prevents offset race conditions and deduplicates concurrent sync requests.
 */
class DailyWallpaperCoordinator(
    private val scope: CoroutineScope,
    private val settingsFlow: StateFlow<LauncherSettings>,
    private val settingsStore: SettingsStore,
    val repository: DailyWallpaperRepository
) {
    private val _state = MutableStateFlow(DailyWallpaperState())
    val state: StateFlow<DailyWallpaperState> = _state.asStateFlow()

    private var syncJob: Job? = null
    @Volatile
    private var lastSyncedOffset: Int? = null
    @Volatile
    private var lastSyncedTimeMs: Long = 0L

    fun sync(forceManifestRefresh: Boolean = false, overrideOffset: Int? = null) {
        val pref = settingsFlow.value
        if (!pref.enableDailyWallpaper) return

        val targetOffset = overrideOffset ?: pref.dailyWallpaperOffset
        val now = System.currentTimeMillis()

        // Deduplicate rapid back-to-back syncs for the exact same offset (e.g. LaunchedEffect + cycle/onResume)
        if (!forceManifestRefresh &&
            lastSyncedOffset == targetOffset &&
            _state.value.file != null &&
            (now - lastSyncedTimeMs) < 5_000L
        ) {
            return
        }

        syncJob?.cancel()
        syncJob = scope.launch(Dispatchers.IO) {
            val cached = repository.getCachedWallpaperSync(targetOffset)
            if (cached.file != null) {
                _state.value = cached
            }
            val synced = repository.syncTodayWallpaper(
                manualOffset = targetOffset,
                forceManifestRefresh = forceManifestRefresh
            )
            _state.value = synced
            lastSyncedOffset = targetOffset
            lastSyncedTimeMs = System.currentTimeMillis()
        }
    }

    fun cycle() {
        syncJob?.cancel()
        syncJob = scope.launch(Dispatchers.IO) {
            // Atomically increment in DataStore and use the exact returned offset (no race)
            val nextOffset = settingsStore.incrementDailyWallpaperOffset()
            lastSyncedOffset = nextOffset
            lastSyncedTimeMs = System.currentTimeMillis()

            val cached = repository.getCachedWallpaperSync(nextOffset)
            if (cached.file != null) {
                _state.value = cached
            }
            val synced = repository.syncTodayWallpaper(
                manualOffset = nextOffset,
                forceManifestRefresh = true
            )
            _state.value = synced
            lastSyncedTimeMs = System.currentTimeMillis()
        }
    }

    fun randomize() {
        syncJob?.cancel()
        syncJob = scope.launch(Dispatchers.IO) {
            val count = repository.getManifestCount(forceManifestRefresh = true)
            if (count <= 0) return@launch
            val currentOffset = settingsFlow.value.dailyWallpaperOffset
            val randomOffset = repository.computeRandomOffset(count, currentOffset)
            lastSyncedOffset = randomOffset
            lastSyncedTimeMs = System.currentTimeMillis()

            settingsStore.setDailyWallpaperOffset(randomOffset)
            val cached = repository.getCachedWallpaperSync(randomOffset)
            if (cached.file != null) {
                _state.value = cached
            }
            val synced = repository.syncTodayWallpaper(
                manualOffset = randomOffset,
                forceManifestRefresh = false
            )
            _state.value = synced
            lastSyncedTimeMs = System.currentTimeMillis()
        }
    }
}
