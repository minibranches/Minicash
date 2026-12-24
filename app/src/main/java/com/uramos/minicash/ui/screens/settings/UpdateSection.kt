package com.uramos.minicash.ui.screens.settings

import com.uramos.minicash.data.update.parseReleaseNotes
import com.uramos.minicash.i18n.AppLanguage
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uramos.minicash.R
import com.uramos.minicash.data.update.ChecksumMismatchException
import com.uramos.minicash.data.update.ReleaseInfo
import com.uramos.minicash.data.update.canInstallUpdates
import com.uramos.minicash.data.update.downloadUpdate
import com.uramos.minicash.data.update.fetchLatestRelease
import com.uramos.minicash.data.update.installUpdate
import com.uramos.minicash.data.update.isNewerVersion
import com.uramos.minicash.data.update.openInstallPermissionSettings
import com.uramos.minicash.ui.components.MinicashAlertDialog
import com.uramos.minicash.ui.components.MinicashFilledButton
import com.uramos.minicash.ui.components.MinicashOptionRow
import com.uramos.minicash.ui.components.MinicashRowGroup
import com.uramos.minicash.ui.components.MinicashTextButton
import com.uramos.minicash.ui.theme.MinicashShapes
import java.io.IOException
import kotlinx.coroutines.launch

/**
 * Actualizaciones en Acerca de: «Buscar actualizaciones» consulta el último release de GitHub en el momento y el
 * interruptor decide si además se revisa al abrir la app.
 */
@Composable
fun UpdateRow(
    currentVersion: String,
    checkOnOpen: Boolean,
    onCheckOnOpenChange: (Boolean) -> Unit,
    onLater: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var available by remember { mutableStateOf<ReleaseInfo?>(null) }

    MinicashRowGroup {
        MinicashOptionRow(
            index = 0, count = 2,
            title = stringResource(R.string.upd_check),
            subtitle = stringResource(R.string.set_about_version, currentVersion),
            icon = Icons.Default.SystemUpdate,
            onClick = if (!checking && available == null) {
                {
                    checking = true
                    scope.launch {
                        val result = fetchLatestRelease()
                        val release = result.getOrNull()
                        checking = false
                        when {
                            release == null -> {
                                val error = result.exceptionOrNull()
                                onMessage(
                                    if (error is IOException && error.message?.startsWith("HTTP") != true) context.getString(R.string.upd_error_offline)
                                    else context.getString(R.string.upd_error_generic, error?.message ?: "")
                                )
                            }
                            isNewerVersion(release.version, currentVersion) -> available = release
                            else -> onMessage(context.getString(R.string.upd_up_to_date, currentVersion))
                        }
                    }
                }
            } else null,
            trailing = if (checking) {
                { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp) }
            } else null
        )
        SettingsSwitchItem(
            title = stringResource(R.string.upd_auto),
            subtitle = stringResource(R.string.upd_auto_sub),
            icon = Icons.Default.NotificationsActive,
            checked = checkOnOpen,
            onCheckedChange = onCheckOnOpenChange,
            index = 1, count = 2
        )
    }

    available?.let { release ->
        UpdateDialog(
            release = release,
            onLater = {
                available = null
                onLater(release.version)
            },
            onFinished = { available = null },
            onMessage = onMessage
        )
    }
}

/**
 * Ofrece [release]: al aceptar lo descarga, verifica su SHA-256 y abre el instalador del sistema. [onLater] es «Ahora
 * no»; [onFinished] avisa que terminó la descarga, bien o mal.
 */
@Composable
fun UpdateDialog(release: ReleaseInfo, onLater: () -> Unit, onFinished: () -> Unit, onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val english = AppLanguage.current() == AppLanguage.ENGLISH
    val sections = remember(release, english) { parseReleaseNotes(release.notes, english) }
    MinicashAlertDialog(
        onDismissRequest = { if (!downloading) onLater() },
        title = { Text(stringResource(R.string.upd_available_title, release.version), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.upd_available_size, Formatter.formatShortFileSize(context, release.apkSizeBytes)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (downloading) {
                    // Mientras baja, las notas dejan su lugar al avance
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.upd_downloading) + " ${(progress * 100).toInt()} %",
                        style = MaterialTheme.typography.labelMedium
                    )
                } else if (sections.isNotEmpty()) {
                    ReleaseNotesView(sections)
                }
            }
        },
        // Los dos botones apilados y a todo el ancho: con textos largos o letra grande nada se corta
        confirmButton = {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MinicashFilledButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !downloading,
                onClick = {
                    if (!canInstallUpdates(context)) {
                        // Primero hay que permitir a Minicash instalar apps; al volver se toca de nuevo
                        onMessage(context.getString(R.string.upd_allow_install))
                        openInstallPermissionSettings(context)
                        return@MinicashFilledButton
                    }
                    progress = 0f
                    downloading = true
                    scope.launch {
                        val result = downloadUpdate(context, release) { progress = it }
                        result
                            .onSuccess { installUpdate(context, it) }
                            .onFailure {
                                onMessage(
                                    if (it is ChecksumMismatchException) context.getString(R.string.upd_verify_failed)
                                    else context.getString(R.string.upd_error_generic, it.message ?: "")
                                )
                            }
                        onFinished()
                    }
                }
            ) { Text(stringResource(R.string.upd_download), fontWeight = FontWeight.Bold) }
            MinicashTextButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !downloading,
                onClick = onLater
            ) {
                Text(stringResource(R.string.upd_later))
            }
          }
        },
        shape = MinicashShapes.Hero
    )
}
