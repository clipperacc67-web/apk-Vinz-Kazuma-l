package com.example.notifsolver

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.DeepInk
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NotifSolverTheme
import com.example.ui.theme.SkyPulse
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    SolverNotification.ensureChannel(this)

    setContent {
      NotifSolverTheme {
        NotifSolverScreen()
      }
    }
  }
}

@Composable
fun NotifSolverScreen(viewModel: NotifSolverViewModel = viewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val lifecycleOwner = LocalLifecycleOwner.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionStatus()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.refreshPermissionStatus()
      if (granted) {
        viewModel.showPersistentNotification()
      }
    }

  val triggerNotificationOrRequestPermission: () -> Unit = {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !SolverNotification.hasPostNotificationPermission(context)
    ) {
      permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      viewModel.showPersistentNotification()
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          HeroHeaderCard(
            isNotificationActive = state.isNotificationActive,
            hasPermission = state.hasNotificationPermission,
            onTriggerNotification = triggerNotificationOrRequestPermission,
            onDismissNotification = viewModel::dismissPersistentNotification,
          )
        }

        if (!state.hasNotificationPermission) {
          item {
            PermissionAlertCard(
              onGrantClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
              }
            )
          }
        }

        item {
          AiModeSelectorCard(
            activeMode = state.aiMode,
            isOnlineReady = state.isApiKeyConfigured,
            isOfflineModelReady = state.downloadedModelIds.contains(state.selectedOfflineModelId),
            onSelectMode = { newMode ->
              viewModel.setAiMode(newMode)
              scope.launch {
                val label =
                  if (newMode == AiMode.OFFLINE) "Mode Offline aktif" else "Mode Online (Ptero API) aktif"
                snackbarHostState.showSnackbar(label)
              }
            },
          )
        }

        if (state.aiMode == AiMode.OFFLINE) {
          item {
            OfflineModelCard(
              activeMode = state.aiMode,
              selectedModelId = state.selectedOfflineModelId,
              downloadedModelIds = state.downloadedModelIds,
              downloadState = state.downloadState,
              deviceResources = state.deviceResources,
              onSelectModel = viewModel::selectOfflineModel,
              onStartDownload = viewModel::startModelDownload,
              onCancelDownload = viewModel::cancelModelDownload,
              onDeleteModel = { model ->
                viewModel.deleteOfflineModel(model)
                scope.launch { snackbarHostState.showSnackbar("Model offline dihapus.") }
              },
              onActivateOfflineMode = { viewModel.setAiMode(AiMode.OFFLINE) },
            )
          }
        }

        item {
          TokenSetupCard(
            savedToken = state.savedUserToken,
            hasBuildConfigToken = state.hasBuildConfigToken,
            onSaveToken = { newToken ->
              viewModel.saveApiToken(newToken)
              scope.launch {
                snackbarHostState.showSnackbar("Token API tersimpan dan siap digunakan.")
              }
            },
            onClearToken = {
              viewModel.clearApiToken()
              scope.launch { snackbarHostState.showSnackbar("Token tersimpan dihapus.") }
            },
          )
        }

        if (state.aiMode != AiMode.OFFLINE) {
          item {
            OfflineModelCard(
              activeMode = state.aiMode,
              selectedModelId = state.selectedOfflineModelId,
              downloadedModelIds = state.downloadedModelIds,
              downloadState = state.downloadState,
              deviceResources = state.deviceResources,
              onSelectModel = viewModel::selectOfflineModel,
              onStartDownload = viewModel::startModelDownload,
              onCancelDownload = viewModel::cancelModelDownload,
              onDeleteModel = { model ->
                viewModel.deleteOfflineModel(model)
                scope.launch { snackbarHostState.showSnackbar("Model offline dihapus.") }
              },
              onActivateOfflineMode = {
                viewModel.setAiMode(AiMode.OFFLINE)
                scope.launch { snackbarHostState.showSnackbar("Mode Offline aktif.") }
              },
            )
          }
        }

        item { HowItWorksSection() }

        item {
          EndpointSpecCard(
            aiMode = state.aiMode,
            selectedOfflineModelId = state.selectedOfflineModelId,
            downloadedModelIds = state.downloadedModelIds,
            savedUserToken = state.savedUserToken,
            hasBuildConfigToken = state.hasBuildConfigToken,
          )
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.section_recent_history),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            AnimatedVisibility(
              visible = state.history.isNotEmpty(),
              enter = fadeIn(),
              exit = fadeOut(),
            ) {
              TextButton(
                onClick = viewModel::clearHistory,
                modifier = Modifier.testTag("clear_history_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Bersihkan")
              }
            }
          }
        }

        if (state.history.isEmpty()) {
          item { EmptyHistoryCard() }
        } else {
          items(items = state.history, key = { it.id }) { entry ->
            HistoryEntryCard(entry = entry)
          }
        }

        item { OwnerFooterCard() }
      }
    }
  }
}

@Composable
private fun HeroHeaderCard(
  isNotificationActive: Boolean,
  hasPermission: Boolean,
  onTriggerNotification: () -> Unit,
  onDismissNotification: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(
          brush =
            Brush.linearGradient(
              colors = listOf(DeepInk, Color(0xFF132D46), Color(0xFF0E3A4D))
            )
        )
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      drawCircle(
        color = ElectricCyan.copy(alpha = 0.14f),
        radius = size.width * 0.36f,
        center = Offset(size.width * 0.92f, size.height * 0.14f),
      )
      drawCircle(
        color = SkyPulse.copy(alpha = 0.12f),
        radius = size.width * 0.25f,
        center = Offset(size.width * 0.08f, size.height * 0.92f),
      )
    }

    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SkyPulse.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.ChatBubble,
              contentDescription = stringResource(R.string.app_name),
              tint = SkyPulse,
              modifier = Modifier.size(24.dp),
            )
          }
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineSmall,
              color = Color.White,
            )
            Text(
              text = "${stringResource(R.string.hero_subtitle)} • ${stringResource(R.string.owner_name)}",
              style = MaterialTheme.typography.labelMedium,
              color = ElectricCyan,
            )
          }
        }

        StatusPill(
          active = isNotificationActive,
          hasPermission = hasPermission,
        )
      }

      Text(
        text = stringResource(R.string.hero_description),
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFFCBD5E1),
      )

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onTriggerNotification,
          modifier =
            Modifier.fillMaxWidth()
              .height(54.dp)
              .testTag("show_notification_button"),
          shape = RoundedCornerShape(16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = ElectricCyan,
              contentColor = DeepInk,
            ),
        ) {
          Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.action_show_notification),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        AnimatedVisibility(visible = isNotificationActive) {
          OutlinedButton(
            onClick = onDismissNotification,
            modifier =
              Modifier.fillMaxWidth()
                .height(48.dp)
                .testTag("dismiss_notification_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE2E8F0)),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.action_dismiss_notification),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TokenSetupCard(
  savedToken: String,
  hasBuildConfigToken: Boolean,
  onSaveToken: (String) -> Unit,
  onClearToken: () -> Unit,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  var tokenInput by rememberSaveable { mutableStateOf(savedToken) }
  var showToken by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(savedToken) {
    if (savedToken.isNotBlank() && tokenInput.isBlank()) {
      tokenInput = savedToken
    }
  }

  val isConfigured = savedToken.isNotBlank() || hasBuildConfigToken
  val hasUnsavedChanges = tokenInput.trim() != savedToken && tokenInput.isNotBlank()

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Key,
            contentDescription = null,
            tint =
              if (isConfigured) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.section_token_setup),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        Surface(
          color =
            if (isConfigured) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
          shape = CircleShape,
        ) {
          Text(
            text = if (isConfigured) "Aktif" else "Perlu Token",
            style = MaterialTheme.typography.labelMedium,
            color =
              if (isConfigured) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text =
          if (savedToken.isNotBlank()) stringResource(R.string.token_status_saved)
          else if (hasBuildConfigToken) "Menggunakan token bawaan Secrets BuildConfig."
          else stringResource(R.string.token_status_missing),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = tokenInput,
        onValueChange = { tokenInput = it },
        modifier = Modifier.fillMaxWidth().testTag("api_token_input"),
        label = { Text(stringResource(R.string.token_input_label)) },
        placeholder = { Text(stringResource(R.string.token_input_placeholder)) },
        singleLine = true,
        visualTransformation =
          if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions =
          KeyboardActions(
            onDone = {
              focusManager.clearFocus()
              if (tokenInput.isNotBlank()) onSaveToken(tokenInput)
            }
          ),
        trailingIcon = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                val clipboard =
                  context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val pasted =
                  clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                if (!pasted.isNullOrEmpty()) {
                  tokenInput = pasted
                }
              },
              modifier = Modifier.testTag("paste_token_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.ContentPaste,
                contentDescription = stringResource(R.string.token_action_paste),
              )
            }
            IconButton(
              onClick = { showToken = !showToken },
              modifier = Modifier.testTag("toggle_token_visibility_button"),
            ) {
              Icon(
                imageVector =
                  if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (showToken) "Sembunyikan token" else "Tampilkan token",
              )
            }
          }
        },
        shape = RoundedCornerShape(14.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            focusManager.clearFocus()
            onSaveToken(tokenInput)
          },
          enabled = tokenInput.isNotBlank() && (hasUnsavedChanges || savedToken.isBlank()),
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_token_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(
            text = stringResource(R.string.token_action_save),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        if (savedToken.isNotBlank()) {
          OutlinedButton(
            onClick = {
              tokenInput = ""
              onClearToken()
            },
            modifier = Modifier.height(48.dp).testTag("clear_token_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text(
              text = stringResource(R.string.token_action_delete),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusPill(active: Boolean, hasPermission: Boolean) {
  val label =
    when {
      !hasPermission -> "Izin Mati"
      active -> "Aktif"
      else -> "Siap"
    }
  val pillColor =
    when {
      !hasPermission -> Color(0xFFF59E0B)
      active -> ElectricCyan
      else -> SkyPulse
    }

  Surface(
    color = pillColor.copy(alpha = 0.16f),
    shape = CircleShape,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(pillColor))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = pillColor,
      )
    }
  }
}

@Composable
private fun PermissionAlertCard(onGrantClick: () -> Unit) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.NotificationsOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.tertiary,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.permission_status_denied),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = stringResource(R.string.permission_rationale),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Button(
        onClick = onGrantClick,
        modifier = Modifier.testTag("grant_permission_button"),
        shape = RoundedCornerShape(12.dp),
      ) {
        Text(stringResource(R.string.action_grant_permission))
      }
    }
  }
}

@Composable
private fun HowItWorksSection() {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(R.string.section_how_it_works),
        style = MaterialTheme.typography.titleMedium,
      )
      StepRow(
        icon = Icons.Outlined.Notifications,
        stepNumber = "1",
        title = "Simpan Token & Munculkan Notifikasi",
        description = "Tempel token Anda di atas, lalu tekan tombol untuk menempelkan notifikasi di panel status.",
      )
      StepRow(
        icon = Icons.Outlined.ContentPaste,
        stepNumber = "2",
        title = "Tekan 'Balas Pesan' & Tempel Teks",
        description = "Gunakan kotak inline reply pada notifikasi untuk menempel soal beserta opsinya.",
      )
      StepRow(
        icon = Icons.AutoMirrored.Filled.Send,
        stepNumber = "3",
        title = "Jawaban Muncul di Notifikasi Sama",
        description = "Notifikasi berubah ke 'Memproses...' lalu menampilkan huruf opsi + penjelasan 1 kalimat.",
      )
    }
  }
}

@Composable
private fun StepRow(
  icon: ImageVector,
  stepNumber: String,
  title: String,
  description: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier =
        Modifier.size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = "Langkah $stepNumber",
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(20.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = MaterialTheme.typography.labelLarge)
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun EndpointSpecCard(
  aiMode: AiMode,
  selectedOfflineModelId: String,
  downloadedModelIds: Set<String>,
  savedUserToken: String,
  hasBuildConfigToken: Boolean,
) {
  val selectedOfflineModel = OfflineModelCatalog.findById(selectedOfflineModelId)
  val isOfflineReady = downloadedModelIds.contains(selectedOfflineModel.id)
  val authStatus =
    when {
      savedUserToken.isNotBlank() -> "Token tersimpan di aplikasi"
      hasBuildConfigToken -> "Secrets BuildConfig"
      else -> "Belum diisi"
    }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.section_endpoint_config),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      if (aiMode == AiMode.OFFLINE) {
        SpecLine(label = "Mode Aktif", value = "Offline On-Device (LiteRT-LM CPU)")
        SpecLine(label = "Model", value = selectedOfflineModel.displayName)
        SpecLine(
          label = "Status File",
          value = if (isOfflineReady) "Tersimpan lokal (Tanpa Internet)" else "Belum diunduh",
        )
      } else {
        SpecLine(label = "Mode Aktif", value = "Online (Ptero API)")
        SpecLine(label = "Model", value = NotifSolverApi.MODEL_NAME)
        SpecLine(label = "Endpoint", value = NotifSolverApi.ENDPOINT_URL)
        SpecLine(label = "Auth Token", value = authStatus)
      }
    }
  }
}

@Composable
private fun SpecLine(label: String, value: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      fontFamily = MonoFontFamily,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun EmptyHistoryCard() {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Info,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(26.dp),
      )
      Text(
        text = stringResource(R.string.empty_history_tip),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun HistoryEntryCard(entry: SolvedEntry) {
  val timeFormatted = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMs))
  val lines = entry.answer.lines().filter { it.isNotBlank() }
  val firstLine = lines.firstOrNull().orEmpty()
  val secondLine = lines.drop(1).joinToString(" ")

  Card(
    modifier = Modifier.fillMaxWidth().testTag("history_item_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!entry.isError && firstLine.isNotEmpty()) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = firstLine,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              )
            }
          } else {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint =
                if (entry.isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
          }
          Text(
            text = if (entry.isError) "Gagal" else "Jawaban AI",
            style = MaterialTheme.typography.labelLarge,
            color =
              if (entry.isError) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
          )
        }
        Text(
          text = timeFormatted,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (entry.isError) {
        Text(
          text = entry.answer,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
        )
      } else if (secondLine.isNotEmpty()) {
        Text(
          text = secondLine,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = entry.question,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(12.dp),
        )
      }
    }
  }
}

@Composable
private fun OwnerFooterCard() {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("owner_footer_card"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Person,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column {
        Text(
          text = stringResource(R.string.owner_label),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(R.string.owner_name),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}
