@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.bropines.lens.app.ui.about

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.produceLibraries
import io.github.bropines.lens.app.data.AppSettings
import io.github.bropines.lens.app.data.SettingsRepository
import io.github.bropines.lens.app.data.UpdatePrefs
import io.github.bropines.lens.app.platform.PlatformServices
import io.github.bropines.lens.app.resources.*
import io.github.bropines.lens.app.ui.components.AppTopBar
import io.github.bropines.lens.app.ui.components.HelpText
import io.github.bropines.lens.app.ui.asString
import io.github.bropines.lens.app.update.DownloadState
import io.github.bropines.lens.app.update.UpdateController
import io.github.bropines.lens.app.update.UpdateStatus
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The app and its updates on one page, as TailSocks has them: who Seenly is and which version,
 * the update check and install right under it, then what it sends where and the licences.
 * Opened from the ⓘ on the home screen and from Settings.
 */
@Composable
fun AboutScreen(
    services: PlatformServices,
    updates: UpdateController,
    repository: SettingsRepository,
    settings: AppSettings,
    onBack: () -> Unit,
) {
    var licences by remember { mutableStateOf(false) }
    if (licences) {
        LicencesScreen(onBack = { licences = false })
        return
    }
    Scaffold(
        topBar = { AppTopBar(stringResource(Res.string.about_title), stringResource(Res.string.about_version, services.appVersion), onBack) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { AboutContent(services, updates, repository, settings, onLicences = { licences = true }) }
    }
}

/**
 * About as TailSocks shows it: a sheet that rises from the bottom over whatever opened it (the
 * ⓘ on the home screen, the Settings tile), and goes back down with a swipe.
 */
@Composable
fun AboutSheet(
    services: PlatformServices,
    updates: UpdateController,
    repository: SettingsRepository,
    settings: AppSettings,
    onLicences: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { AboutContent(services, updates, repository, settings, onLicences) }
    }
}

@Composable
private fun AboutContent(
    services: PlatformServices,
    updates: UpdateController,
    repository: SettingsRepository,
    settings: AppSettings,
    onLicences: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    fun prefs(transform: (UpdatePrefs) -> UpdatePrefs) = scope.launch { repository.update { it.copy(updates = transform(it.updates)) } }
            UpdateCard(services, updates)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                UpdateToggle(
                    Icons.Rounded.Update, stringResource(Res.string.update_auto), stringResource(Res.string.update_auto_desc),
                    settings.updates.autoCheck,
                ) { on -> prefs { it.copy(autoCheck = on) } }
                UpdateToggle(
                    Icons.Rounded.Science, stringResource(Res.string.update_beta), stringResource(Res.string.update_beta_desc),
                    settings.updates.beta,
                ) { on -> prefs { it.copy(beta = on) } }
            }
            // The long explanations fold to a few lines; a tap unfolds each.
            Block(Icons.Rounded.Gavel, stringResource(Res.string.about_unofficial)) {
                HelpText(stringResource(Res.string.about_unofficial_1) + "\n\n" + stringResource(Res.string.about_unofficial_2), lines = 3)
            }
            Block(Icons.Rounded.Lock, stringResource(Res.string.about_data)) {
                val data = listOf(
                    Res.string.about_data_1, Res.string.about_data_2, Res.string.about_data_3, Res.string.about_data_4,
                    Res.string.about_data_5, Res.string.about_data_6, Res.string.about_data_7, Res.string.about_data_8,
                ).map { stringResource(it) }
                HelpText(data.joinToString("\n"), lines = 3)
            }
            Block(Icons.Rounded.Code, stringResource(Res.string.about_source)) {
                Text(stringResource(Res.string.about_author))
                FilledTonalButton(onClick = onLicences, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.about_licences_button))
                }
            }
}

/**
 * Seenly, its version and its update in one card: the check, what it found, the download and the
 * install, then "What's new" and the project's page. Each state keeps the card's shape, so the
 * buttons do not jump about.
 */
@Composable
private fun UpdateCard(services: PlatformServices, updates: UpdateController) {
    val status by updates.status.collectAsState()
    val download by updates.download.collectAsState()
    val release = (status as? UpdateStatus.Available)?.release
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
            Text("Seenly", style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(Res.string.update_installed, updates.installedVersion),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.about_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
            // What the last check found, in the accent colour.
            val line: Pair<ImageVector, String>? = when (val s = status) {
                UpdateStatus.UpToDate -> Icons.Rounded.CheckCircle to stringResource(Res.string.update_up_to_date, updates.installedVersion)
                is UpdateStatus.Available -> Icons.Rounded.Download to stringResource(Res.string.update_available, s.release.version)
                is UpdateStatus.Failed -> Icons.Rounded.ErrorOutline to s.message.asString()
                else -> null
            }
            if (line != null) {
                val failed = status is UpdateStatus.Failed
                val tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(line.first, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(line.second, style = MaterialTheme.typography.titleSmall, color = tint)
                }
            }
            val d = download
            when {
                d is DownloadState.Running -> {
                    val progress = d.progress
                    val bar = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                    if (progress == null) LinearProgressIndicator(bar) else LinearProgressIndicator(progress = { progress }, modifier = bar)
                    Text(
                        stringResource(Res.string.update_downloading) + (progress?.let { " ${(it * 100).toInt()}%" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                release != null && updates.installer == null -> Button(onClick = { updates.openReleasePage(release) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.update_open_page))
                }
                d is DownloadState.NeedsPermission -> {
                    HelpText(stringResource(Res.string.update_needs_permission), style = MaterialTheme.typography.bodySmall, lines = 2)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = updates::openInstallPermission, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.update_allow)) }
                        Button(onClick = { updates.install(d.path) }, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.update_install)) }
                    }
                }
                d is DownloadState.Ready -> Button(onClick = { updates.install(d.path) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.update_install))
                }
                release != null -> {
                    if (d is DownloadState.Failed) {
                        Text(d.message.asString(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Button(onClick = updates::downloadAndInstall, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.update_download))
                    }
                }
                else -> {
                    val checking = status is UpdateStatus.Checking
                    FilledTonalButton(onClick = { updates.check() }, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                        if (checking) {
                            LoadingIndicator(Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(Res.string.update_checking))
                        } else {
                            Text(stringResource(Res.string.update_check))
                        }
                    }
                }
            }
            if (release != null) {
                // The release's own notes, in the dialog that has room for them.
                androidx.compose.material3.TextButton(onClick = updates::showDetails, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.update_details))
                }
            }
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = updates::showWhatsNew, modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Icon(Icons.Rounded.NewReleases, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.whats_new), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { if (release != null) updates.openReleasePage(release) else services.openUrl(PROJECT_URL) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("GitHub", maxLines = 1)
                }
            }
        }
    }
}

private const val PROJECT_URL = "https://github.com/bropines/seenly"

@Composable
private fun UpdateToggle(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { HelpText(subtitle, inClickableRow = true) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
private fun Block(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
            }
            content()
        }
    }
}

@Composable
fun LicencesScreen(onBack: () -> Unit) {
    val libraries by produceLibraries { Res.readBytes("files/aboutlibraries.json").decodeToString() }
    Scaffold(
        topBar = { AppTopBar(stringResource(Res.string.licences_title), onBack = onBack) },
    ) { padding ->
        LibrariesContainer(libraries, Modifier.fillMaxSize().padding(padding))
    }
}
