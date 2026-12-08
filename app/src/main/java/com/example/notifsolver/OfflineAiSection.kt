package com.example.notifsolver

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun AiModeSelectorCard(
  activeMode: AiMode,
  isOnlineReady: Boolean,
  isOfflineModelReady: Boolean,
  onSelectMode: (AiMode) -> Unit,
) {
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
      Text(
        text = stringResource(R.string.section_ai_mode),
        style = MaterialTheme.typography.titleMedium,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ModeOptionTile(
          modifier = Modifier.weight(1f).testTag("mode_online_button"),
          selected = activeMode == AiMode.ONLINE,
          icon = Icons.Outlined.Cloud,
          title = stringResource(R.string.mode_online_title),
          subtitle = stringResource(R.string.mode_online_subtitle),
          readyLabel = if (isOnlineReady) "Token Siap" else "Perlu Token",
          isReady = isOnlineReady,
          onClick = { onSelectMode(AiMode.ONLINE) },
        )

        ModeOptionTile(
          modifier = Modifier.weight(1f).testTag("mode_offline_button"),
          selected = activeMode == AiMode.OFFLINE,
          icon = Icons.Outlined.Memory,
          title = stringResource(R.string.mode_offline_title),
          subtitle = stringResource(R.string.mode_offline_subtitle),
          readyLabel = if (isOfflineModelReady) "Model Siap" else "Belum Unduh",
          isReady = isOfflineModelReady,
          onClick = { onSelectMode(AiMode.OFFLINE) },
        )
      }
    }
  }
}

@Composable
private fun ModeOptionTile(
  modifier: Modifier,
  selected: Boolean,
  icon: ImageVector,
  title: String,
  subtitle: String,
  readyLabel: String,
  isReady: Boolean,
  onClick: () -> Unit,
) {
  val containerColor =
    if (selected) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
  val borderStroke =
    if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

  Surface(
    modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    color = containerColor,
    shape = RoundedCornerShape(16.dp),
    border = borderStroke,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
        if (selected) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Aktif",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        color =
          if (isReady) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
        shape = CircleShape,
      ) {
        Text(
          text = readyLabel,
          style = MaterialTheme.typography.labelSmall,
          color =
            if (isReady) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
  }
}

@Composable
fun OfflineModelCard(
  activeMode: AiMode,
  selectedModelId: String,
  downloadedModelIds: Set<String>,
  downloadState: OfflineDownloadState,
  deviceResources: DeviceResourceInfo,
  onSelectModel: (String) -> Unit,
  onStartDownload: (OfflineModelSpec) -> Unit,
  onCancelDownload: () -> Unit,
  onDeleteModel: (OfflineModelSpec) -> Unit,
  onActivateOfflineMode: () -> Unit,
) {
  val context = LocalContext.current
  val selectedModel = OfflineModelCatalog.findById(selectedModelId)
  val isSelectedDownloaded = downloadedModelIds.contains(selectedModel.id)
  val activeDownload = downloadState as? OfflineDownloadState.Downloading
  val downloadError = downloadState as? OfflineDownloadState.Error
  val isDownloadingAny = activeDownload != null
  val isDownloadingSelected = activeDownload?.modelId == selectedModel.id

  val totalRamLabel = Formatter.formatShortFileSize(context, deviceResources.totalRamBytes)
  val availRamLabel = Formatter.formatShortFileSize(context, deviceResources.availableRamBytes)
  val freeDiskLabel = Formatter.formatShortFileSize(context, deviceResources.availableStorageBytes)

  Card(
    modifier = Modifier.fillMaxWidth().testTag("offline_model_card"),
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
            imageVector = Icons.Outlined.Memory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.section_offline_model),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        Surface(
          color =
            when {
              isDownloadingAny -> MaterialTheme.colorScheme.primaryContainer
              isSelectedDownloaded -> MaterialTheme.colorScheme.secondaryContainer
              else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
            },
          shape = CircleShape,
        ) {
          Text(
            text =
              when {
                isDownloadingAny -> "Mengunduh"
                isSelectedDownloaded -> "Siap Offline"
                else -> "Belum Unduh"
              },
            style = MaterialTheme.typography.labelMedium,
            color =
              when {
                isDownloadingAny -> MaterialTheme.colorScheme.onPrimaryContainer
                isSelectedDownloaded -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.tertiary
              },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "RAM HP: $totalRamLabel (Bebas: $availRamLabel) • Storage Bebas: $freeDiskLabel",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }

      if (!deviceResources.isAbiSupported) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
              text = "HP 32-bit belum didukung oleh engine AI lokal (butuh ARM64 64-bit).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OfflineModelCatalog.models.forEach { model ->
          val isChosen = model.id == selectedModel.id
          val isModelSaved = downloadedModelIds.contains(model.id)

          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = !isDownloadingAny) { onSelectModel(model.id) }
                .testTag("offline_model_option_${model.id}"),
            color =
              if (isChosen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border =
              if (isChosen) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
              else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              RadioButton(
                selected = isChosen,
                onClick = if (!isDownloadingAny) { { onSelectModel(model.id) } } else null,
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                Text(
                  text = "${model.approxSizeLabel} • ${model.ramRequirementLabel} • ${model.badge}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = model.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isModelSaved) {
                  val actualBytes = OfflineModelManager.downloadedFileSizeBytes(context, model)
                  val sizeText = Formatter.formatShortFileSize(context, actualBytes)
                  Text(
                    text = "Tersimpan di perangkat ($sizeText)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                  )
                }
              }
            }
          }
        }
      }

      if (downloadError != null && downloadError.modelId == selectedModel.id) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = downloadError.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      if (activeDownload != null) {
        val total = activeDownload.totalBytes.coerceAtLeast(1L)
        val fraction = (activeDownload.bytesRead.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val percent = (fraction * 100f).toInt()
        val readText = Formatter.formatShortFileSize(context, activeDownload.bytesRead)
        val totalText = Formatter.formatShortFileSize(context, activeDownload.totalBytes)
        val speedText =
          if (activeDownload.bytesPerSecond > 0L) {
            " • ${Formatter.formatShortFileSize(context, activeDownload.bytesPerSecond)}/s"
          } else {
            ""
          }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text =
                if (isDownloadingSelected) "$readText / $totalText$speedText"
                else "Mengunduh model lain ($readText / $totalText)",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "$percent%",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          OutlinedButton(
            onClick = onCancelDownload,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cancel_download_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.offline_cancel_download),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      } else if (!isSelectedDownloaded) {
        Text(
          text = stringResource(R.string.offline_manual_download_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
          onClick = { onStartDownload(selectedModel) },
          enabled = deviceResources.isAbiSupported,
          modifier =
            Modifier.fillMaxWidth()
              .height(50.dp)
              .testTag("download_offline_model_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Download,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "${stringResource(R.string.offline_download_button)} (${selectedModel.approxSizeLabel})",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (activeMode != AiMode.OFFLINE) {
            Button(
              onClick = onActivateOfflineMode,
              modifier = Modifier.weight(1f).height(48.dp).testTag("activate_offline_mode_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text(
                text = stringResource(R.string.offline_use_mode_button),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }

          OutlinedButton(
            onClick = { onDeleteModel(selectedModel) },
            modifier =
              if (activeMode == AiMode.OFFLINE) {
                Modifier.fillMaxWidth().height(48.dp).testTag("delete_offline_model_button")
              } else {
                Modifier.height(48.dp).testTag("delete_offline_model_button")
              },
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.offline_delete_model),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}
