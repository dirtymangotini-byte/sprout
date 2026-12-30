package com.dirtymangotini.babybook

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dirtymangotini.babybook.core.data.AllergyEntity
import com.dirtymangotini.babybook.core.data.AppSettings
import com.dirtymangotini.babybook.core.data.BackupImportMode
import com.dirtymangotini.babybook.core.data.BackupPayload
import com.dirtymangotini.babybook.core.data.BirthEntity
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.data.ChildRegionHistoryEntity
import com.dirtymangotini.babybook.core.data.HealthRecordEntity
import com.dirtymangotini.babybook.core.data.LogEntity
import com.dirtymangotini.babybook.core.data.MeasurementEntity
import com.dirtymangotini.babybook.core.data.NoteEntity
import com.dirtymangotini.babybook.core.data.RecordDetails
import com.dirtymangotini.babybook.core.data.UpdateInfo
import com.dirtymangotini.babybook.core.exchange.BackupCrypto
import com.dirtymangotini.babybook.core.exchange.CsvCodec
import com.dirtymangotini.babybook.core.exchange.CsvExport
import com.dirtymangotini.babybook.core.exchange.CsvField
import com.dirtymangotini.babybook.core.exchange.CsvImport
import com.dirtymangotini.babybook.core.exchange.CsvTarget
import com.dirtymangotini.babybook.core.exchange.PdfAllergyRow
import com.dirtymangotini.babybook.core.exchange.PdfExporter
import com.dirtymangotini.babybook.core.exchange.PdfField
import com.dirtymangotini.babybook.core.exchange.PdfLabels
import com.dirtymangotini.babybook.core.exchange.PdfMeasurementRow
import com.dirtymangotini.babybook.core.exchange.PdfReport
import com.dirtymangotini.babybook.core.model.AgeRules
import com.dirtymangotini.babybook.core.model.EventTypes
import com.dirtymangotini.babybook.core.model.LogType
import com.dirtymangotini.babybook.core.model.MeasurementType
import com.dirtymangotini.babybook.core.model.NoteType
import com.dirtymangotini.babybook.core.model.RecordKind
import com.dirtymangotini.babybook.core.model.RecordTypes
import com.dirtymangotini.babybook.core.model.Sex
import com.dirtymangotini.babybook.core.model.Units
import com.dirtymangotini.babybook.core.packs.LocalizedText
import com.dirtymangotini.babybook.core.packs.PackCodec
import com.dirtymangotini.babybook.core.packs.PackValidator
import com.dirtymangotini.babybook.core.packs.RegionPack
import com.dirtymangotini.babybook.core.packs.resolve
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

sealed interface UndoAction {
    data class DeleteLog(val id: String) : UndoAction
    data class DeleteHealthRecord(val id: String) : UndoAction
    data class RestoreLog(val id: String) : UndoAction
    data class RestoreMeasurement(val id: String) : UndoAction
    data class RestoreNote(val id: String) : UndoAction
    data class RestoreAllergy(val id: String) : UndoAction
}

data class UiMessage(
    @StringRes val textRes: Int,
    val args: List<Any> = emptyList(),
    val undo: UndoAction? = null,
)

data class BackupPreviewUi(
    val fileName: String,
    val childNames: List<String>,
    val childCount: Int,
    val recordCount: Int,
    val exportedAt: Long,
)

data class CsvFile(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>>,
)

enum class CsvNappyKind { WET, DIRTY, BOTH }

data class CsvDraft(
    val target: CsvTarget,
    val occurredAt: Long,
    val originalDateText: String,
    val endedAt: Long? = null,
    val amountMl: Int? = null,
    val nappyKind: CsvNappyKind? = null,
    val measurementType: MeasurementType? = null,
    val valueMilli: Long? = null,
    val inputValue: String = "",
    val inputUnit: String = "",
    val note: String = "",
)

data class CsvParseResult(
    val drafts: List<CsvDraft>,
    val skipped: Int,
    val total: Int,
)

data class CsvImportSummaryUi(
    val batchId: String,
    val imported: Int,
    val skipped: Int,
)

enum class UpdateCheckStatus { IDLE, CHECKING, UP_TO_DATE, FAILED }

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val percent: Int) : UpdateDownloadState
    data object Downloaded : UpdateDownloadState
    data object Failed : UpdateDownloadState
}

data class UpdateUiState(
    val info: UpdateInfo? = null,
    val checkStatus: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val download: UpdateDownloadState = UpdateDownloadState.Idle,
    val showDialog: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val container = (application as BabyBookApp).container
    private val repository = container.repository
    private val settingsStore = container.settings
    private val updateChecker = container.updateChecker

    private val backupJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _packs = MutableStateFlow<Map<String, RegionPack>>(emptyMap())
    val packs: StateFlow<Map<String, RegionPack>> = _packs.asStateFlow()

    private val _changelog = MutableStateFlow("")
    val changelog: StateFlow<String> = _changelog.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _openInstallPermission = MutableStateFlow(false)
    val openInstallPermission: StateFlow<Boolean> = _openInstallPermission.asStateFlow()

    private var updateSessionDismissed = false
    private var downloadedApk: File? = null
    private var pendingInstall = false

    private val _backupPreview = MutableStateFlow<BackupPreviewUi?>(null)
    val backupPreview: StateFlow<BackupPreviewUi?> = _backupPreview.asStateFlow()

    private val _csvFile = MutableStateFlow<CsvFile?>(null)
    val csvFile: StateFlow<CsvFile?> = _csvFile.asStateFlow()

    private val _csvSummary = MutableStateFlow<CsvImportSummaryUi?>(null)
    val csvSummary: StateFlow<CsvImportSummaryUi?> = _csvSummary.asStateFlow()

    private val _openWhatsNew = MutableStateFlow(false)
    val openWhatsNew: StateFlow<Boolean> = _openWhatsNew.asStateFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private var pendingBackup: BackupPayload? = null

    val settingsState: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val children: StateFlow<List<ChildEntity>> = repository.children
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val carers = repository.carers.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeChild: StateFlow<ChildEntity?> = combine(children, settingsState) { kids, prefs ->
        kids.firstOrNull { it.id == prefs.activeChildId } ?: kids.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activePack: StateFlow<RegionPack?> = combine(activeChild, _packs) { child, packs ->
        child?.regionId?.let { packs[it] }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val useImperial: StateFlow<Boolean> = combine(activePack, settingsState) { pack, prefs ->
        when (prefs.unitSystem) {
            "metric" -> false
            "imperial" -> true
            else -> pack?.units?.defaultSystem == "imperial"
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val activeId: StateFlow<String?> = activeChild.map { it?.id }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val logs: StateFlow<List<LogEntity>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeLogs(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val measurements: StateFlow<List<MeasurementEntity>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeMeasurements(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val notes: StateFlow<List<NoteEntity>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeNotes(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allergies: StateFlow<List<AllergyEntity>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeAllergies(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val healthRecords: StateFlow<List<HealthRecordEntity>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeHealthRecords(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val birth: StateFlow<BirthEntity?> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeBirth(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val regionHistory: StateFlow<List<ChildRegionHistoryEntity>> = activeId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.regionHistoryFlow(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            launch {
                combine(children, settingsState) { kids, prefs -> kids to prefs }.collect { (kids, prefs) ->
                    if (kids.isNotEmpty() && kids.none { it.id == prefs.activeChildId }) {
                        settingsStore.setActiveChild(kids.first().id)
                    }
                }
            }
            _packs.value = runCatching { loadPacks(app) }.getOrElse { emptyMap() }
            _changelog.value = runCatching { loadChangelog(app) }.getOrDefault("")
            val firstChildren = repository.children.first()
            val prefs = settingsStore.current()
            _ready.value = true
            if (firstChildren.isEmpty()) {
                // onboarding is about to show. no update banner or automatic what's new.
            }
            if (prefs.lastSeenVersionCode == 0) {
                settingsStore.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
            } else if (prefs.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
                _openWhatsNew.value = true
                settingsStore.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
            }
            if (firstChildren.isNotEmpty()) maybeCheckForUpdate(force = true)
        }
    }

    fun consumeOpenWhatsNew() {
        _openWhatsNew.value = false
    }

    fun setActiveChild(id: String) {
        viewModelScope.launch { settingsStore.setActiveChild(id) }
    }

    fun createChild(
        firstName: String,
        surname: String,
        sex: Sex,
        dateOfBirth: String,
        dueDate: String?,
        gestationWeeks: Int?,
        regionId: String?,
        trackTo18: Boolean,
        carerName: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val packVersion = regionId?.let { _packs.value[it]?.version }
            val id = repository.createChild(
                firstName = firstName,
                surname = surname,
                sex = sex,
                dateOfBirth = dateOfBirth,
                dueDate = dueDate,
                gestationWeeks = gestationWeeks,
                regionId = regionId,
                packVersion = packVersion,
                trackTo18 = trackTo18,
                carerName = carerName,
                effectiveFrom = LocalDate.now().toString(),
            )
            settingsStore.setActiveChild(id)
            _messages.emit(UiMessage(R.string.saved))
            onDone()
        }
    }

    fun updateChild(
        child: ChildEntity,
        firstName: String,
        surname: String,
        sex: Sex,
        dateOfBirth: String,
        dueDate: String?,
        gestationWeeks: Int?,
        regionId: String?,
        trackTo18: Boolean,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val packVersion = regionId?.let { _packs.value[it]?.version }
            repository.updateChild(
                child = child,
                firstName = firstName,
                surname = surname,
                sex = sex,
                dateOfBirth = dateOfBirth,
                dueDate = dueDate,
                gestationWeeks = gestationWeeks,
                newRegionId = regionId,
                newPackVersion = packVersion,
                trackTo18 = trackTo18,
                effectiveFrom = LocalDate.now().toString(),
            )
            _messages.emit(UiMessage(R.string.saved))
            onDone()
        }
    }

    fun deleteChild(childId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChild(childId)
            _messages.emit(UiMessage(R.string.deleted))
            onDone()
        }
    }

    fun quickLog(type: LogType) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            val id = repository.addLog(
                child = child,
                type = type,
                startedAt = System.currentTimeMillis(),
                timeZoneId = ZoneId.systemDefault().id,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(R.string.quick_saved, undo = UndoAction.DeleteLog(id)))
        }
    }

    fun undo(action: UndoAction) {
        when (action) {
            is UndoAction.DeleteLog -> viewModelScope.launch {
                repository.deleteLog(action.id)
                _messages.emit(UiMessage(R.string.deleted))
            }
            is UndoAction.DeleteHealthRecord -> viewModelScope.launch {
                repository.restoreHealthRecord(action.id)
                _messages.emit(UiMessage(R.string.restored))
            }
            is UndoAction.RestoreLog -> viewModelScope.launch {
                repository.restoreLog(action.id)
                _messages.emit(UiMessage(R.string.restored))
            }
            is UndoAction.RestoreMeasurement -> viewModelScope.launch {
                repository.restoreMeasurement(action.id)
                _messages.emit(UiMessage(R.string.restored))
            }
            is UndoAction.RestoreNote -> viewModelScope.launch {
                repository.restoreNote(action.id)
                _messages.emit(UiMessage(R.string.restored))
            }
            is UndoAction.RestoreAllergy -> viewModelScope.launch {
                repository.restoreAllergy(action.id)
                _messages.emit(UiMessage(R.string.restored))
            }
        }
    }

    fun saveLog(
        type: LogType,
        startedAt: Long,
        endedAt: Long?,
        amountMl: Int?,
        side: String?,
        text: String,
        onDone: () -> Unit,
    ) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            repository.addLog(
                child = child,
                type = type,
                startedAt = startedAt,
                endedAt = endedAt,
                amountMl = amountMl,
                side = side,
                text = text,
                timeZoneId = ZoneId.systemDefault().id,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(R.string.saved))
            onDone()
        }
    }

    fun deleteLog(id: String) {
        viewModelScope.launch {
            repository.deleteLog(id)
            _messages.emit(UiMessage(R.string.deleted, undo = UndoAction.RestoreLog(id)))
        }
    }

    fun saveMeasurement(
        type: MeasurementType,
        valueMilli: Long,
        inputValue: String,
        inputUnit: String,
        measuredAt: Long,
        onDone: () -> Unit,
    ) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            repository.addMeasurement(
                child = child,
                type = type,
                valueMilli = valueMilli,
                inputValue = inputValue,
                inputUnit = inputUnit,
                measuredAt = measuredAt,
                timeZoneId = ZoneId.systemDefault().id,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(R.string.measurement_saved))
            onDone()
        }
    }

    fun deleteMeasurement(id: String) {
        viewModelScope.launch {
            repository.deleteMeasurement(id)
            _messages.emit(UiMessage(R.string.deleted, undo = UndoAction.RestoreMeasurement(id)))
        }
    }

    fun saveNote(type: NoteType, body: String, includeInExport: Boolean, pinned: Boolean, onDone: () -> Unit = {}) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            repository.addNote(
                child = child,
                type = type,
                body = body,
                includeInExport = includeInExport,
                pinned = pinned,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(R.string.note_saved))
            onDone()
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            repository.deleteNote(id)
            _messages.emit(UiMessage(R.string.deleted, undo = UndoAction.RestoreNote(id)))
        }
    }

    fun saveAllergy(
        allergen: String,
        allergyType: String,
        reaction: String,
        severity: String,
        onsetDate: String?,
        confirmed: Boolean,
        actionPlan: String,
        onDone: () -> Unit = {},
    ) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            repository.addAllergy(
                child = child,
                allergen = allergen,
                allergyType = allergyType,
                reaction = reaction,
                severity = severity,
                onsetDate = onsetDate,
                confirmedByParent = confirmed,
                actionPlan = actionPlan,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(R.string.allergy_saved))
            onDone()
        }
    }

    fun deleteAllergy(id: String) {
        viewModelScope.launch {
            repository.deleteAllergy(id)
            _messages.emit(UiMessage(R.string.deleted, undo = UndoAction.RestoreAllergy(id)))
        }
    }

    fun saveHealthRecord(
        existingId: String?,
        kind: RecordKind,
        itemId: String,
        itemTitle: String,
        done: Boolean,
        occurredDate: String?,
        reason: String,
        notes: String,
    ) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            repository.saveHealthRecord(
                child = child,
                existingId = existingId,
                kind = kind,
                itemId = itemId,
                itemTitle = itemTitle,
                done = done,
                occurredDate = occurredDate,
                reason = reason,
                notes = notes,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(if (existingId == null) R.string.record_saved else R.string.saved))
        }
    }

    fun deleteHealthRecord(id: String) {
        viewModelScope.launch {
            repository.deleteHealthRecord(id)
            _messages.emit(UiMessage(R.string.deleted, undo = UndoAction.DeleteHealthRecord(id)))
        }
    }

    fun saveBirth(
        birthPlace: String,
        gestationWeeksAtBirth: Int?,
        deliveryType: String,
        firstFeed: String,
        feedingAtDischarge: String,
        dischargeDate: String?,
        newbornExamNotes: String,
        pulseOximetry: String,
        vitaminK: String,
    ) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            repository.saveBirth(
                child = child,
                birthPlace = birthPlace,
                gestationWeeksAtBirth = gestationWeeksAtBirth,
                deliveryType = deliveryType,
                firstFeed = firstFeed,
                feedingAtDischarge = feedingAtDischarge,
                dischargeDate = dischargeDate,
                newbornExamNotes = newbornExamNotes,
                pulseOximetry = pulseOximetry,
                vitaminK = vitaminK,
                packVersion = activePack.value?.version,
            )
            _messages.emit(UiMessage(R.string.birth_saved))
        }
    }

    /**
     * Automatic check. At app open (force = true) it offers a newer release straight away,
     * whatever its optional or pre-release flag is. The manual button always works, even
     * when the automatic check switch is off.
     */
    fun maybeCheckForUpdate(force: Boolean = false) {
        viewModelScope.launch {
            val prefs = settingsStore.current()
            if (!prefs.updateCheckEnabled) return@launch
            if (_updateState.value.checkStatus == UpdateCheckStatus.CHECKING) return@launch
            if (_updateState.value.info != null) return@launch
            val now = System.currentTimeMillis()
            if (!force && now - prefs.lastUpdateCheckAt < DAY_MILLIS) return@launch
            performUpdateCheck(manual = false)
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch { performUpdateCheck(manual = true) }
    }

    private suspend fun performUpdateCheck(manual: Boolean) {
        if (_updateState.value.checkStatus == UpdateCheckStatus.CHECKING) return
        _updateState.update { it.copy(checkStatus = UpdateCheckStatus.CHECKING) }
        settingsStore.setLastUpdateCheckAt(System.currentTimeMillis())
        runCatching {
            updateChecker.check(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
        }.onSuccess { info ->
            if (info == null) {
                _updateState.update {
                    it.copy(
                        info = null,
                        checkStatus = if (manual) UpdateCheckStatus.UP_TO_DATE else UpdateCheckStatus.IDLE,
                        download = UpdateDownloadState.Idle,
                        showDialog = false,
                    )
                }
            } else {
                val changed = _updateState.value.info?.versionCode != info.versionCode
                if (changed) updateSessionDismissed = false
                _updateState.update { state ->
                    state.copy(
                        info = info,
                        checkStatus = UpdateCheckStatus.IDLE,
                        download = if (changed) UpdateDownloadState.Idle else state.download,
                        showDialog = !updateSessionDismissed || manual,
                    )
                }
            }
        }.onFailure {
            _updateState.update {
                it.copy(checkStatus = if (manual) UpdateCheckStatus.FAILED else UpdateCheckStatus.IDLE)
            }
        }
    }

    fun dismissUpdateDialog() {
        updateSessionDismissed = true
        _updateState.update { it.copy(showDialog = false) }
    }

    fun downloadUpdate() {
        val info = _updateState.value.info ?: return
        if (_updateState.value.download is UpdateDownloadState.Downloading) return
        _updateState.update { it.copy(download = UpdateDownloadState.Downloading(0)) }
        viewModelScope.launch {
            runCatching {
                container.updateDownloader.download(
                    info = info,
                    destDir = File(app.filesDir, "updates"),
                    versionName = BuildConfig.VERSION_NAME,
                ) { percent ->
                    _updateState.update { state ->
                        if (state.download is UpdateDownloadState.Downloading) {
                            state.copy(download = UpdateDownloadState.Downloading(percent))
                        } else {
                            state
                        }
                    }
                }
            }.onSuccess { file ->
                downloadedApk = file
                _updateState.update { it.copy(download = UpdateDownloadState.Downloaded) }
            }.onFailure {
                _updateState.update { it.copy(download = UpdateDownloadState.Failed) }
            }
        }
    }

    /** Opens the Android installer, first asking for the install permission when it is off. */
    fun installUpdate() {
        val file = downloadedApk
        if (file == null || !file.isFile) return
        if (!UpdateInstaller.canInstall(app)) {
            pendingInstall = true
            _openInstallPermission.value = true
            return
        }
        pendingInstall = false
        UpdateInstaller.install(app, file)
    }

    fun consumeOpenInstallPermission() {
        _openInstallPermission.value = false
    }

    /** Called when the app comes back after the install permission screen. */
    fun onAppResumed() {
        if (!pendingInstall) return
        val file = downloadedApk ?: return
        if (file.isFile && UpdateInstaller.canInstall(app)) {
            pendingInstall = false
            UpdateInstaller.install(app, file)
        }
    }

    fun setUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setUpdateCheckEnabled(enabled)
            if (!enabled) {
                updateSessionDismissed = false
                _updateState.update {
                    it.copy(info = null, showDialog = false, download = UpdateDownloadState.Idle, checkStatus = UpdateCheckStatus.IDLE)
                }
            } else {
                settingsStore.setLastUpdateCheckAt(0L)
                _updateState.update { it.copy(checkStatus = UpdateCheckStatus.IDLE) }
                maybeCheckForUpdate(force = true)
            }
        }
    }

    fun setUnitSystem(system: String) {
        viewModelScope.launch { settingsStore.setUnitSystem(system) }
    }

    // ------------------------------------------------------------ csv import

    fun loadCsvFile(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IOException("no input stream")
                }
                val rows = CsvCodec.parse(text)
                if (rows.isEmpty() || rows.first().all { it.isBlank() }) {
                    _messages.emit(UiMessage(R.string.csv_bad_file))
                    return@launch
                }
                _csvSummary.value = null
                _csvFile.value = CsvFile(
                    name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "file.csv" } ?: "file.csv",
                    headers = rows.first(),
                    rows = rows.drop(1),
                )
            } catch (_: Exception) {
                _messages.emit(UiMessage(R.string.csv_bad_file))
            }
        }
    }

    fun clearCsvFile() {
        _csvFile.value = null
    }

    @StringRes
    fun csvMappingError(target: CsvTarget, mapping: Map<CsvField, Int?>): Int? {
        if (mapping[CsvField.OCCURRED_AT] == null) return R.string.csv_missing_date
        return when (target) {
            CsvTarget.FEED -> null
            CsvTarget.NAPPY -> if (mapping[CsvField.NAPPY_KIND] == null) R.string.csv_missing_kind else null
            CsvTarget.SLEEP -> if (mapping[CsvField.ENDED_AT] == null && mapping[CsvField.DURATION_MINUTES] == null) R.string.csv_missing_end else null
            CsvTarget.GROWTH -> when {
                mapping[CsvField.MEASURE_VALUE] == null -> R.string.csv_missing_value
                mapping[CsvField.MEASURE_UNIT] == null -> R.string.csv_missing_unit
                else -> null
            }
            CsvTarget.NOTE -> if (mapping[CsvField.NOTE] == null) R.string.csv_missing_note else null
        }
    }

    fun parseCsvRows(target: CsvTarget, mapping: Map<CsvField, Int?>, measureType: MeasurementType): CsvParseResult {
        val file = _csvFile.value ?: return CsvParseResult(emptyList(), 0, 0)
        val zone = ZoneId.systemDefault()
        val drafts = mutableListOf<CsvDraft>()
        var skipped = 0
        file.rows.forEach { row ->
            fun cell(field: CsvField): String = mapping[field]?.let { row.getOrNull(it) }?.trim().orEmpty()
            val occurredText = cell(CsvField.OCCURRED_AT)
            val occurredAt = CsvImport.parseDateTime(occurredText, zone)
            if (occurredAt == null) {
                skipped++
                return@forEach
            }
            val note = cell(CsvField.NOTE)
            when (target) {
                CsvTarget.FEED -> {
                    val amountText = cell(CsvField.AMOUNT_ML)
                    val amount = if (amountText.isBlank()) null else amountText.toIntOrNull()
                    if (amountText.isNotBlank() && (amount == null || amount < 0)) {
                        skipped++
                        return@forEach
                    }
                    drafts += CsvDraft(target, occurredAt, occurredText, amountMl = amount, note = note)
                }
                CsvTarget.NAPPY -> {
                    val kind = when (cell(CsvField.NAPPY_KIND).lowercase(Locale.ROOT).filter { it.isLetter() }) {
                        "wet", "wee", "urine", "pee", "nappywet", "diaperwet" -> CsvNappyKind.WET
                        "dirty", "poo", "stool", "bm", "nappydirty", "diaperdirty" -> CsvNappyKind.DIRTY
                        "both", "mixed", "nappyboth", "diaperboth" -> CsvNappyKind.BOTH
                        else -> null
                    }
                    if (kind == null) {
                        skipped++
                        return@forEach
                    }
                    drafts += CsvDraft(target, occurredAt, occurredText, nappyKind = kind, note = note)
                }
                CsvTarget.SLEEP -> {
                    val end = cell(CsvField.ENDED_AT).takeIf { it.isNotBlank() }?.let { CsvImport.parseDateTime(it, zone) }
                    val minutes = cell(CsvField.DURATION_MINUTES).takeIf { it.isNotBlank() }?.toIntOrNull()
                    val endedAt = when {
                        end != null -> end
                        minutes != null && minutes > 0 -> occurredAt + minutes * 60_000L
                        else -> null
                    }
                    if (endedAt == null || endedAt <= occurredAt) {
                        skipped++
                        return@forEach
                    }
                    drafts += CsvDraft(target, occurredAt, occurredText, endedAt = endedAt, note = note)
                }
                CsvTarget.GROWTH -> {
                    val value = cell(CsvField.MEASURE_VALUE).replace(',', '.').toBigDecimalOrNull()
                    val unit = cell(CsvField.MEASURE_UNIT).lowercase(Locale.ROOT)
                    val milli = value?.let { Units.toMetricMilli(measureType, it, unit) }
                    if (value == null || milli == null) {
                        skipped++
                        return@forEach
                    }
                    drafts += CsvDraft(
                        target = target,
                        occurredAt = occurredAt,
                        originalDateText = occurredText,
                        measurementType = measureType,
                        valueMilli = milli,
                        inputValue = value.toPlainString(),
                        inputUnit = unit,
                        note = note,
                    )
                }
                CsvTarget.NOTE -> {
                    if (note.isBlank()) {
                        skipped++
                        return@forEach
                    }
                    drafts += CsvDraft(target, occurredAt, occurredText, note = note)
                }
            }
        }
        return CsvParseResult(drafts, skipped, file.rows.size)
    }

    fun importCsv(target: CsvTarget, mapping: Map<CsvField, Int?>, measureType: MeasurementType, sourceApp: String) {
        val child = activeChild.value ?: return
        val file = _csvFile.value ?: return
        val result = parseCsvRows(target, mapping, measureType)
        if (result.drafts.isEmpty()) {
            viewModelScope.launch { _messages.emit(UiMessage(R.string.csv_no_rows)) }
            return
        }
        viewModelScope.launch {
            val appName = sourceApp.trim().ifBlank { app.getString(R.string.csv_source_app_hint) }
            val batchId = repository.startImportBatch(appName, file.name, target.name)
            var imported = 0
            result.drafts.forEach { draft ->
                val packVersion = activePack.value?.version
                when (target) {
                    CsvTarget.FEED -> {
                        val type = if (draft.amountMl == null) LogType.BREAST_FEED else LogType.BOTTLE_FEED
                        val id = repository.addLog(
                            child = child,
                            type = type,
                            startedAt = draft.occurredAt,
                            amountMl = draft.amountMl,
                            text = draft.note,
                            timeZoneId = ZoneId.systemDefault().id,
                            packVersion = packVersion,
                            importBatchId = batchId,
                            importApp = appName,
                            importOriginal = draft.originalDateText,
                        )
                        repository.addImportItem(batchId, id, RecordTypes.LOG)
                        imported++
                    }
                    CsvTarget.NAPPY -> {
                        val type = when (draft.nappyKind) {
                            CsvNappyKind.WET -> LogType.NAPPY_WET
                            CsvNappyKind.DIRTY -> LogType.NAPPY_DIRTY
                            CsvNappyKind.BOTH, null -> LogType.NAPPY_BOTH
                        }
                        val id = repository.addLog(
                            child = child,
                            type = type,
                            startedAt = draft.occurredAt,
                            text = draft.note,
                            timeZoneId = ZoneId.systemDefault().id,
                            packVersion = packVersion,
                            importBatchId = batchId,
                            importApp = appName,
                            importOriginal = draft.originalDateText,
                        )
                        repository.addImportItem(batchId, id, RecordTypes.LOG)
                        imported++
                    }
                    CsvTarget.SLEEP -> {
                        val id = repository.addLog(
                            child = child,
                            type = LogType.SLEEP,
                            startedAt = draft.occurredAt,
                            endedAt = draft.endedAt,
                            text = draft.note,
                            timeZoneId = ZoneId.systemDefault().id,
                            packVersion = packVersion,
                            importBatchId = batchId,
                            importApp = appName,
                            importOriginal = draft.originalDateText,
                        )
                        repository.addImportItem(batchId, id, RecordTypes.LOG)
                        imported++
                    }
                    CsvTarget.GROWTH -> {
                        val type = draft.measurementType ?: measureType
                        val valueMilli = draft.valueMilli ?: return@forEach
                        val id = repository.addMeasurement(
                            child = child,
                            type = type,
                            valueMilli = valueMilli,
                            inputValue = draft.inputValue,
                            inputUnit = draft.inputUnit,
                            measuredAt = draft.occurredAt,
                            timeZoneId = ZoneId.systemDefault().id,
                            packVersion = packVersion,
                            importBatchId = batchId,
                            importApp = appName,
                            importOriginal = draft.originalDateText,
                        )
                        repository.addImportItem(batchId, id, RecordTypes.MEASUREMENT)
                        imported++
                    }
                    CsvTarget.NOTE -> {
                        val id = repository.addNote(
                            child = child,
                            type = NoteType.GENERAL,
                            body = draft.note,
                            includeInExport = true,
                            pinned = false,
                            packVersion = packVersion,
                            importBatchId = batchId,
                            importApp = appName,
                            importOriginal = draft.originalDateText,
                            createdAtOverride = draft.occurredAt,
                        )
                        repository.addImportItem(batchId, id, RecordTypes.NOTE)
                        imported++
                    }
                }
            }
            repository.finishImportBatch(batchId, imported)
            _csvFile.value = null
            _csvSummary.value = CsvImportSummaryUi(batchId, imported, result.skipped)
        }
    }

    fun undoCsvImport(batchId: String) {
        viewModelScope.launch {
            repository.undoImportBatch(batchId)
            _csvSummary.value = null
            _messages.emit(UiMessage(R.string.csv_undo_done))
        }
    }

    fun clearCsvSummary() {
        _csvSummary.value = null
    }

    // ------------------------------------------------------------ export and backup

    fun exportPdf(uri: Uri, context: Context) {
        val child = activeChild.value ?: return
        viewModelScope.launch {
            try {
                val report = buildPdfReport(context, child)
                val bytes = PdfExporter.generate(report)
                withContext(Dispatchers.IO) { writeBytes(context, uri, bytes) }
                _messages.emit(UiMessage(R.string.share_export_done))
            } catch (_: Exception) {
                _messages.emit(UiMessage(R.string.share_export_failed))
            }
        }
    }

    private suspend fun buildPdfReport(context: Context, child: ChildEntity): PdfReport {
        val locale = localeOf(context)
        val langTag = locale.toLanguageTag()
        val zone = ZoneId.systemDefault()
        val pack = _packs.value[child.regionId]
        val imperial = when (settingsStore.current().unitSystem) {
            "metric" -> false
            "imperial" -> true
            else -> pack?.units?.defaultSystem == "imperial"
        }
        val dob = LocalDate.parse(child.dateOfBirth)
        val due = child.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val fullName = listOf(child.firstName, child.surname).filter { it.isNotBlank() }.joinToString(" ")
        val fields = mutableListOf<PdfField>()
        fields += PdfField(context.getString(R.string.pdf_child), fullName)
        fields += PdfField(context.getString(R.string.pdf_dob), formatIsoDate(child.dateOfBirth, locale))
        fields += PdfField(context.getString(R.string.pdf_sex), sexLabel(context, child.sex))
        fields += PdfField(
            context.getString(R.string.pdf_region),
            pack?.name?.resolve(langTag)?.takeIf { it.isNotBlank() } ?: context.getString(R.string.not_set),
        )
        fields += PdfField(context.getString(R.string.pdf_generated), DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale).format(Instant.now().atZone(zone)))
        carers.value.firstOrNull()?.displayName?.takeIf { it.isNotBlank() }?.let {
            fields += PdfField(context.getString(R.string.pdf_carer), it)
        }
        if (AgeRules.isPreterm(dob, due, child.gestationWeeks)) {
            fields += PdfField("", context.getString(R.string.pdf_preterm_note))
        }
        if (pack != null) {
            fields += PdfField("", context.getString(R.string.pdf_source_pack, pack.name.resolve(langTag), pack.version))
        }
        val history = repository.regionHistory(child.id).filter { it.packVersion.isNotBlank() }
        if (history.size > 1) {
            val names = history.map { entry ->
                val name = _packs.value[entry.regionId]?.name?.resolve(langTag) ?: entry.regionId
                "$name (${formatIsoDate(entry.effectiveFrom, locale)})"
            }
            fields += PdfField("", context.getString(R.string.pdf_region_changed, names.joinToString(" → ")))
        }

        val latestByType = measurements.value
            .groupBy { it.type }
            .mapNotNull { (_, list) -> list.maxByOrNull { it.measuredAt } }
            .sortedBy { it.type.ordinal }
        val correctionYears = pack?.growth?.correctionWindowYears ?: 2
        val measureRows = latestByType.map { item ->
            val measuredDate = Instant.ofEpochMilli(item.measuredAt).atZone(zone).toLocalDate()
            val actualDays = AgeRules.ageDays(dob, measuredDate)
            val chartDays = AgeRules.chartAgeDays(dob, due, child.gestationWeeks, measuredDate, correctionYears)
            val ageText = when {
                actualDays < 31 -> context.getString(R.string.pdf_age_days, actualDays.toInt())
                actualDays < 730 -> context.getString(R.string.pdf_age_months, actualDays / 30)
                else -> context.getString(R.string.pdf_age_years, actualDays / 365)
            }
            val ageWithCorrection = if (chartDays != null && chartDays != actualDays) {
                context.getString(R.string.pdf_age_corrected, ageText)
            } else {
                ageText
            }
            PdfMeasurementRow(
                label = measureLabel(context, item.type),
                value = measurementValueText(item.type, item.valueMilli, imperial, locale),
                date = "$ageWithCorrection, ${formatEpochDate(item.measuredAt, locale, zone)}",
            )
        }

        val allergyRows = allergies.value.map { item ->
            val parts = mutableListOf<String>()
            if (item.reaction.isNotBlank()) parts += item.reaction
            if (item.severity.isNotBlank()) parts += item.severity
            if (item.actionPlan.isNotBlank()) parts += item.actionPlan
            parts += context.getString(if (item.confirmedByParent) R.string.pdf_allergy_confirmed else R.string.pdf_allergy_not_confirmed)
            PdfAllergyRow(item.allergen, parts.joinToString("; "))
        }

        val exportNotes = notes.value
            .filter { it.includeInExport }
            .sortedWith(compareByDescending<NoteEntity> { it.pinned }.thenByDescending { it.details.createdAt })
            .map { it.body }

        return PdfReport(
            pageSize = pack?.export?.pageSize ?: "a4",
            title = pack?.export?.title?.resolve(langTag)?.takeIf { it.isNotBlank() } ?: context.getString(R.string.share_pdf_title),
            childName = fullName,
            fields = fields,
            labels = PdfLabels(
                measurements = context.getString(R.string.pdf_measurements),
                allergies = context.getString(R.string.pdf_allergies),
                notes = context.getString(R.string.pdf_notes),
            ),
            measurements = measureRows,
            allergies = allergyRows,
            notes = exportNotes,
            empty = context.getString(R.string.pdf_none),
            footer = pack?.export?.disclaimer?.resolve(langTag)?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.pdf_footer_fallback),
            moreRecords = context.getString(R.string.pdf_more_records),
        )
    }

    fun exportCsv(uri: Uri, allChildren: Boolean, context: Context) {
        viewModelScope.launch {
            try {
                val payload = repository.exportPayload()
                val ids = if (allChildren) {
                    payload.children.filter { it.details.deletedAt == null }.map { it.id }.toSet()
                } else {
                    setOfNotNull(activeChild.value?.id)
                }
                val csv = CsvExport.build(payload, ids)
                withContext(Dispatchers.IO) { writeBytes(context, uri, csv.toByteArray(Charsets.UTF_8)) }
                _messages.emit(UiMessage(R.string.share_export_done))
            } catch (_: Exception) {
                _messages.emit(UiMessage(R.string.share_export_failed))
            }
        }
    }

    fun exportBackup(uri: Uri, passphrase: String, context: Context) {
        viewModelScope.launch {
            try {
                val payload = repository.exportPayload()
                val json = backupJson.encodeToString(BackupPayload.serializer(), payload)
                val encrypted = BackupCrypto.encrypt(json.toByteArray(Charsets.UTF_8), passphrase.toCharArray())
                withContext(Dispatchers.IO) { writeBytes(context, uri, encrypted) }
                _messages.emit(UiMessage(R.string.share_export_done))
            } catch (_: Exception) {
                _messages.emit(UiMessage(R.string.share_export_failed))
            }
        }
    }

    fun prepareBackupImport(uri: Uri, fileName: String, passphrase: String) {
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("no input stream")
                }
                val jsonBytes = BackupCrypto.decrypt(bytes, passphrase.toCharArray())
                val payload = backupJson.decodeFromString(BackupPayload.serializer(), String(jsonBytes, Charsets.UTF_8))
                if (payload.formatVersion != 1) throw IOException("unsupported backup")
                pendingBackup = payload
                _backupPreview.value = BackupPreviewUi(
                    fileName = fileName.ifBlank { app.getString(R.string.restore_file_unknown) },
                    childNames = payload.children.filter { it.details.deletedAt == null }.map { listOf(it.firstName, it.surname).filter(String::isNotBlank).joinToString(" ") },
                    childCount = payload.children.count { it.details.deletedAt == null },
                    recordCount = payload.recordCount,
                    exportedAt = payload.exportedAt,
                )
            } catch (_: Exception) {
                _messages.emit(UiMessage(R.string.share_wrong_passphrase))
            }
        }
    }

    fun confirmBackupImport(mode: BackupImportMode) {
        val payload = pendingBackup ?: return
        viewModelScope.launch {
            try {
                val summary = repository.importBackup(payload, mode)
                pendingBackup = null
                _backupPreview.value = null
                _messages.emit(UiMessage(R.string.share_import_done, listOf(summary.addedChildren, summary.copiedChildren, summary.records)))
            } catch (_: Exception) {
                _messages.emit(UiMessage(R.string.generic_error))
            }
        }
    }

    fun dismissBackupPreview() {
        pendingBackup = null
        _backupPreview.value = null
    }

    private fun writeBytes(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IOException("no output stream")
    }

    private fun loadPacks(context: Context): Map<String, RegionPack> {
        val ids = context.assets.list("packs").orEmpty().toList()
        return ids.mapNotNull { id ->
            val text = context.assets.open("packs/$id/pack.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val pack = PackCodec.decode(text)
            PackValidator.validateOrThrow(pack)
            pack.id to pack
        }.toMap()
    }

    private fun loadChangelog(context: Context): String =
        context.assets.open("CHANGELOG.md").bufferedReader(Charsets.UTF_8).use { it.readText() }

    companion object {
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

        fun factory(application: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(application) as T
        }
    }
}

fun sexLabel(context: Context, sex: Sex): String = when (sex) {
    Sex.FEMALE -> context.getString(R.string.sex_female)
    Sex.MALE -> context.getString(R.string.sex_male)
    Sex.UNKNOWN -> context.getString(R.string.sex_unknown)
}

fun measureLabel(context: Context, type: MeasurementType): String = when (type) {
    MeasurementType.WEIGHT -> context.getString(R.string.measure_weight)
    MeasurementType.LENGTH -> context.getString(R.string.measure_length)
    MeasurementType.HEIGHT -> context.getString(R.string.measure_height)
    MeasurementType.HEAD -> context.getString(R.string.measure_head)
}

fun noteTypeLabel(context: Context, type: NoteType): String = when (type) {
    NoteType.HEALTH_VISITOR -> context.getString(R.string.note_health_visitor)
    NoteType.GP -> context.getString(R.string.note_gp)
    NoteType.PEDIATRICIAN -> context.getString(R.string.note_pediatrician)
    NoteType.GENERAL -> context.getString(R.string.note_general)
}

private fun RegionPack.nameOrId(tag: String): String = name.resolve(tag).ifBlank { id }
