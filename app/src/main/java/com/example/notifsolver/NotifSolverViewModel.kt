package com.example.notifsolver

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val hasNotificationPermission: Boolean = false,
  val savedUserToken: String = "",
  val hasBuildConfigToken: Boolean = false,
  val isApiKeyConfigured: Boolean = false,
  val isNotificationActive: Boolean = false,
  val isProcessing: Boolean = false,
  val history: List<SolvedEntry> = emptyList(),
  val aiMode: AiMode = AiMode.ONLINE,
  val selectedOfflineModelId: String = OfflineModelCatalog.DEFAULT_MODEL_ID,
  val downloadedModelIds: Set<String> = emptySet(),
  val downloadState: OfflineDownloadState = OfflineDownloadState.Idle,
  val deviceResources: DeviceResourceInfo =
    DeviceResourceInfo(
      totalRamBytes = 0L,
      availableRamBytes = 0L,
      availableStorageBytes = 0L,
      isAbiSupported = true,
    ),
)

class NotifSolverViewModel(application: Application) : AndroidViewModel(application) {
  private val permissionState =
    MutableStateFlow(SolverNotification.hasPostNotificationPermission(application))

  private val deviceResourcesState =
    MutableStateFlow(OfflineModelCatalog.inspectDevice(application))

  private val buildConfigTokenPresent = TokenStorage.getBuildConfigToken().isNotBlank()

  init {
    OfflineModelManager.refreshDownloadedModels(application)
  }

  val uiState: StateFlow<MainUiState> =
    combine(
        permissionState,
        TokenStorage.userTokenFlow(application),
        SolverHistoryStore.state,
        TokenStorage.aiModeFlow(application),
        TokenStorage.selectedOfflineModelIdFlow(application),
        OfflineModelManager.downloadedModelIds,
        OfflineModelManager.downloadState,
        deviceResourcesState,
      ) { values ->
        val hasPermission = values[0] as Boolean
        val userToken = values[1] as String
        val solverState = values[2] as SolverStatusState
        val aiMode = values[3] as AiMode
        val selectedModelId = values[4] as String
        @Suppress("UNCHECKED_CAST")
        val downloadedIds = values[5] as Set<String>
        val downloadState = values[6] as OfflineDownloadState
        val deviceResources = values[7] as DeviceResourceInfo

        MainUiState(
          hasNotificationPermission = hasPermission,
          savedUserToken = userToken,
          hasBuildConfigToken = buildConfigTokenPresent,
          isApiKeyConfigured = userToken.isNotBlank() || buildConfigTokenPresent,
          isNotificationActive = solverState.isNotificationActive,
          isProcessing = solverState.isProcessing,
          history = solverState.history,
          aiMode = aiMode,
          selectedOfflineModelId = selectedModelId,
          downloadedModelIds = downloadedIds,
          downloadState = downloadState,
          deviceResources = deviceResources,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue =
          MainUiState(
            hasNotificationPermission = permissionState.value,
            hasBuildConfigToken = buildConfigTokenPresent,
            isApiKeyConfigured = buildConfigTokenPresent,
            downloadedModelIds = OfflineModelManager.downloadedModelIds.value,
            downloadState = OfflineModelManager.downloadState.value,
            deviceResources = deviceResourcesState.value,
          ),
      )

  fun refreshPermissionStatus() {
    val app = getApplication<Application>()
    permissionState.value = SolverNotification.hasPostNotificationPermission(app)
    deviceResourcesState.value = OfflineModelCatalog.inspectDevice(app)
    OfflineModelManager.refreshDownloadedModels(app)
  }

  fun saveApiToken(token: String) {
    viewModelScope.launch { TokenStorage.saveToken(getApplication(), token) }
  }

  fun clearApiToken() {
    viewModelScope.launch { TokenStorage.clearToken(getApplication()) }
  }

  fun setAiMode(mode: AiMode) {
    viewModelScope.launch {
      TokenStorage.saveAiMode(getApplication(), mode)
      if (mode == AiMode.ONLINE) {
        OfflineSolverEngine.unload()
      }
    }
  }

  fun selectOfflineModel(modelId: String) {
    viewModelScope.launch {
      TokenStorage.saveSelectedOfflineModelId(getApplication(), modelId)
    }
  }

  fun startModelDownload(model: OfflineModelSpec) {
    OfflineModelManager.clearDownloadError()
    OfflineModelManager.startDownload(getApplication(), model)
  }

  fun cancelModelDownload() {
    OfflineModelManager.cancelDownload(getApplication())
  }

  fun deleteOfflineModel(model: OfflineModelSpec) {
    viewModelScope.launch {
      OfflineModelManager.deleteModel(getApplication(), model)
      deviceResourcesState.value = OfflineModelCatalog.inspectDevice(getApplication())
    }
  }

  fun showPersistentNotification() {
    refreshPermissionStatus()
    if (permissionState.value) {
      SolverNotification.showReady(getApplication())
    }
  }

  fun dismissPersistentNotification() {
    SolverNotification.dismiss(getApplication())
  }

  fun clearHistory() {
    SolverHistoryStore.clearHistory()
  }
}
