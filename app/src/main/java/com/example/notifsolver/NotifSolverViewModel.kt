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
)

class NotifSolverViewModel(application: Application) : AndroidViewModel(application) {
  private val permissionState =
    MutableStateFlow(SolverNotification.hasPostNotificationPermission(application))

  private val buildConfigTokenPresent = TokenStorage.getBuildConfigToken().isNotBlank()

  val uiState: StateFlow<MainUiState> =
    combine(
        permissionState,
        TokenStorage.userTokenFlow(application),
        SolverHistoryStore.state,
      ) { hasPermission, userToken, solverState ->
        MainUiState(
          hasNotificationPermission = hasPermission,
          savedUserToken = userToken,
          hasBuildConfigToken = buildConfigTokenPresent,
          isApiKeyConfigured = userToken.isNotBlank() || buildConfigTokenPresent,
          isNotificationActive = solverState.isNotificationActive,
          isProcessing = solverState.isProcessing,
          history = solverState.history,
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
          ),
      )

  fun refreshPermissionStatus() {
    permissionState.value = SolverNotification.hasPostNotificationPermission(getApplication())
  }

  fun saveApiToken(token: String) {
    viewModelScope.launch { TokenStorage.saveToken(getApplication(), token) }
  }

  fun clearApiToken() {
    viewModelScope.launch { TokenStorage.clearToken(getApplication()) }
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
