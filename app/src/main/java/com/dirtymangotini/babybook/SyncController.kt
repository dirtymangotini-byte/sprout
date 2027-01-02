package com.dirtymangotini.babybook

import com.dirtymangotini.babybook.core.data.AppDatabase
import com.dirtymangotini.babybook.core.data.BabyRepository
import com.dirtymangotini.babybook.core.data.SettingsStore
import com.dirtymangotini.babybook.core.data.SyncStoreImpl
import com.dirtymangotini.babybook.core.sync.JoinPhase
import com.dirtymangotini.babybook.core.sync.LanSyncHost
import com.dirtymangotini.babybook.core.sync.LanSyncJoiner
import com.dirtymangotini.babybook.core.sync.PairingCode
import com.dirtymangotini.babybook.core.sync.SyncErrorReason
import com.dirtymangotini.babybook.core.sync.SyncFailure
import com.dirtymangotini.babybook.core.sync.SyncPeerResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SyncMode { CHOOSE, HOST, JOIN }

enum class SyncPhase { IDLE, STARTING, WAITING, CONNECTING, MERGING, DONE, ERROR }

data class SyncUiState(
    val mode: SyncMode = SyncMode.CHOOSE,
    val phase: SyncPhase = SyncPhase.IDLE,
    val code: String = "",
    val localName: String = "",
    val peerName: String = "",
    val addedEntries: Int = 0,
    val updatedEntries: Int = 0,
    val conflicts: Int = 0,
    val error: SyncErrorReason? = null,
    val lastPeerName: String = "",
    val lastSyncAt: Long = 0L,
)

/** Runs local Wi-Fi carer sharing for one visit to the pairing screen. */
class SyncController(
    database: AppDatabase,
    private val settingsStore: SettingsStore,
    private val repository: BabyRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val syncStore = SyncStoreImpl(database, settingsStore, repository)

    private val _state = MutableStateFlow(SyncUiState())
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    private var syncJob: Job? = null
    private var activeHost: LanSyncHost? = null
    private var activeJoiner: LanSyncJoiner? = null
    private var lastAction: (() -> Unit)? = null

    fun refresh() {
        scope.launch {
            val prefs = settingsStore.current()
            _state.update { state ->
                state.copy(
                    lastPeerName = prefs.lastSyncPeer,
                    lastSyncAt = prefs.lastSyncAt,
                )
            }
        }
    }

    fun setLocalName(name: String) {
        _state.update { it.copy(localName = name) }
    }

    fun showMode(mode: SyncMode) {
        cancelWork()
        _state.update {
            it.copy(
                mode = mode,
                phase = SyncPhase.IDLE,
                code = "",
                peerName = "",
                addedEntries = 0,
                updatedEntries = 0,
                conflicts = 0,
                error = null,
            )
        }
    }

    fun startHost() {
        val name = _state.value.localName.trim()
        if (name.isEmpty()) return
        lastAction = { startHost() }
        cancelWork()
        _state.update {
            it.copy(
                mode = SyncMode.HOST,
                phase = SyncPhase.STARTING,
                code = "",
                peerName = "",
                addedEntries = 0,
                updatedEntries = 0,
                conflicts = 0,
                error = null,
            )
        }
        syncJob = scope.launch {
            try {
                val carer = syncStore.ensureLocalCarer(name)
                val deviceId = settingsStore.deviceId()
                val result = withContext(Dispatchers.IO) {
                    val host = LanSyncHost(store = syncStore, deviceId = deviceId, localName = carer.displayName)
                    activeHost = host
                    try {
                        host.run(
                            onCodeReady = { code -> _state.update { it.copy(code = code, phase = SyncPhase.WAITING) } },
                            onWaiting = { _state.update { it.copy(phase = SyncPhase.WAITING) } },
                            onPeerConnected = { peer -> _state.update { it.copy(phase = SyncPhase.MERGING, peerName = peer) } },
                        )
                    } finally {
                        activeHost = null
                    }
                }
                onSuccess(result)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: SyncFailure) {
                onFailure(failure)
            } catch (_: Exception) {
                onFailure(SyncFailure(SyncErrorReason.FAILED))
            }
        }
    }

    fun startJoin(rawCode: String) {
        val name = _state.value.localName.trim()
        val code = PairingCode.normalize(rawCode)
        if (name.isEmpty() || code == null) return
        lastAction = { startJoin(code) }
        cancelWork()
        _state.update {
            it.copy(
                mode = SyncMode.JOIN,
                phase = SyncPhase.STARTING,
                code = "",
                peerName = "",
                addedEntries = 0,
                updatedEntries = 0,
                conflicts = 0,
                error = null,
            )
        }
        syncJob = scope.launch {
            try {
                val carer = syncStore.ensureLocalCarer(name)
                val deviceId = settingsStore.deviceId()
                val result = withContext(Dispatchers.IO) {
                    val joiner = LanSyncJoiner(
                        store = syncStore,
                        typedCode = code,
                        deviceId = deviceId,
                        localName = carer.displayName,
                    )
                    activeJoiner = joiner
                    try {
                        joiner.run { joinPhase ->
                            val phase = when (joinPhase) {
                                JoinPhase.SEARCHING, JoinPhase.CONNECTING -> SyncPhase.CONNECTING
                                JoinPhase.MERGING -> SyncPhase.MERGING
                            }
                            _state.update { it.copy(phase = phase) }
                        }
                    } finally {
                        activeJoiner = null
                    }
                }
                onSuccess(result)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: SyncFailure) {
                onFailure(failure)
            } catch (_: Exception) {
                onFailure(SyncFailure(SyncErrorReason.FAILED))
            }
        }
    }

    fun retry() {
        lastAction?.invoke()
    }

    fun cancel() {
        cancelWork()
        _state.update { it.copy(phase = SyncPhase.IDLE, code = "", peerName = "", error = null) }
    }

    fun dispose() {
        cancelWork()
        lastAction = null
        scope.cancel()
    }

    private fun cancelWork() {
        activeHost?.cancel()
        activeJoiner?.cancel()
        activeHost = null
        activeJoiner = null
        syncJob?.cancel()
        syncJob = null
    }

    private suspend fun onSuccess(result: SyncPeerResult) {
        val now = System.currentTimeMillis()
        settingsStore.setLastSync(result.peerName, now)
        _state.update {
            it.copy(
                phase = SyncPhase.DONE,
                peerName = result.peerName,
                addedEntries = result.local.addedEntries,
                updatedEntries = result.local.updatedEntries,
                conflicts = result.conflicts,
                error = null,
                lastPeerName = result.peerName,
                lastSyncAt = now,
            )
        }
    }

    private fun onFailure(failure: SyncFailure) {
        if (failure.reason == SyncErrorReason.CANCELLED) {
            _state.update { it.copy(phase = SyncPhase.IDLE, code = "", peerName = "", error = null) }
        } else {
            _state.update { it.copy(phase = SyncPhase.ERROR, code = "", error = failure.reason) }
        }
    }
}
