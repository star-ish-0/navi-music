package com.subtracks.ui.settings

import android.content.Intent
import android.content.res.Resources
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.subtracks.BuildConfig
import com.subtracks.R
import com.subtracks.data.model.Source
import com.subtracks.data.prefs.DEFAULT_SYNC_INTERVAL_MINUTES
import com.subtracks.data.prefs.MAX_REPLAY_GAIN_PREAMP_DB
import com.subtracks.data.prefs.MIN_REPLAY_GAIN_PREAMP_DB
import com.subtracks.data.prefs.ReplayGainMode
import com.subtracks.data.prefs.SongTapBehavior
import com.subtracks.data.prefs.SortNameMode
import com.subtracks.data.prefs.StreamQuality
import com.subtracks.data.prefs.SyncMode
import com.subtracks.log.Log
import com.subtracks.ui.components.DismissOnRequest
import com.subtracks.ui.glass.GlassCircleButton
import com.subtracks.ui.glass.rememberPageBackdrop
import com.subtracks.ui.icons.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel

private val ACTIVE_GREEN = Color(0xFF34C759)

private val bitrateOptions = listOf(0, 24, 32, 64, 96, 128, 192, 256, 320)
private val streamFormats = listOf(null, "mp3", "opus", "ogg", "webm", "aac", "flac")

private const val PROJECT_HOMEPAGE = "https://github.com/star-ish-0/navi-music"
private const val ISSUES_URL = "$PROJECT_HOMEPAGE/issues"

private enum class SettingsPage {
    Main,
    Application,
    Playback,
    Storage,
}

private enum class SettingsDialog {
    WifiQuality,
    MobileQuality,
    DownloadQuality,
    SyncConcurrency,
    SyncInterval,
    SyncMode,
    ReplayGain,
    ReplayGainPreamp,
    SortNames,
    SongTap,
}

@Composable
fun SettingsRoute(
    onAddServer: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLicenses: () -> Unit,
    onEditServer: (Long) -> Unit,
    onBack: () -> Unit,
    dismissals: Flow<Unit> = emptyFlow(),
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val activeSourceId by viewModel.activeSourceId.collectAsStateWithLifecycle()
    val wifiQuality by viewModel.wifiQuality.collectAsStateWithLifecycle()
    val mobileQuality by viewModel.mobileQuality.collectAsStateWithLifecycle()
    val syncConcurrency by viewModel.syncConcurrency.collectAsStateWithLifecycle()
    val syncMode by viewModel.syncMode.collectAsStateWithLifecycle()
    val syncIntervalMinutes by viewModel.syncIntervalMinutes.collectAsStateWithLifecycle()
    val downloadQuality by viewModel.downloadQuality.collectAsStateWithLifecycle()
    val downloadOverMetered by viewModel.downloadOverMetered.collectAsStateWithLifecycle()
    val scrobbling by viewModel.scrobbling.collectAsStateWithLifecycle()
    val keepScreenOn by viewModel.keepScreenOn.collectAsStateWithLifecycle()
    val offline by viewModel.offline.collectAsStateWithLifecycle()
    val verboseLogging by viewModel.verboseLogging.collectAsStateWithLifecycle()
    val replayGainMode by viewModel.replayGainMode.collectAsStateWithLifecycle()
    val replayGainPreamp by viewModel.replayGainPreamp.collectAsStateWithLifecycle()
    val sortNameMode by viewModel.sortNameMode.collectAsStateWithLifecycle()
    val songTapBehavior by viewModel.songTapBehavior.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    SettingsScreen(
        sources = sources,
        activeSourceId = activeSourceId,
        wifiQuality = wifiQuality,
        mobileQuality = mobileQuality,
        syncConcurrency = syncConcurrency,
        syncMode = syncMode,
        syncInterval = syncIntervalMinutes,
        downloadQuality = downloadQuality,
        downloadOverMetered = downloadOverMetered,
        scrobbling = scrobbling,
        replayGainMode = replayGainMode,
        replayGainPreamp = replayGainPreamp,
        sortNameMode = sortNameMode,
        songTapBehavior = songTapBehavior,
        keepScreenOn = keepScreenOn,
        offline = offline,
        verboseLogging = verboseLogging,
        onSelectSource = viewModel::selectSource,
        onEditServer = onEditServer,
        onWifiQualityChange = viewModel::setWifiQuality,
        onMobileQualityChange = viewModel::setMobileQuality,
        onSyncConcurrencyChange = viewModel::setSyncConcurrency,
        onSyncModeChange = viewModel::setSyncMode,
        onSyncIntervalChange = viewModel::setSyncIntervalMinutes,
        onDownloadQualityChange = viewModel::setDownloadQuality,
        onDownloadOverMeteredChange = viewModel::setDownloadOverMetered,
        onScrobblingChange = viewModel::setScrobbling,
        onReplayGainModeChange = viewModel::setReplayGainMode,
        onReplayGainPreampChange = viewModel::setReplayGainPreamp,
        onSortNameModeChange = viewModel::setSortNameMode,
        onSongTapBehaviorChange = viewModel::setSongTapBehavior,
        onKeepScreenOnChange = viewModel::setKeepScreenOn,
        onOfflineChange = viewModel::setOfflineMode,
        onVerboseLoggingChange = viewModel::setVerboseLogging,
        onAddServer = onAddServer,
        onOpenDownloads = onOpenDownloads,
        onOpenLicenses = onOpenLicenses,
        onShareLogs = {
            scope.launch {
                val result =
                    runCatching {
                        val zip = withContext(Dispatchers.IO) { Log.exportZip() }
                        if (zip != null) Log.share(context, zip)
                        zip
                    }
                val message =
                    when {
                        result.isFailure -> R.string.settings_about_share_logs_failed
                        result.getOrNull() == null -> R.string.settings_about_share_logs_empty
                        else -> null
                    }
                message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
            }
        },
        onBack = onBack,
        dismissals = dismissals,
    )
}

@Composable
fun SettingsScreen(
    sources: List<Source>,
    activeSourceId: Long?,
    wifiQuality: StreamQuality,
    mobileQuality: StreamQuality,
    syncConcurrency: Int,
    downloadQuality: StreamQuality,
    downloadOverMetered: Boolean,
    scrobbling: Boolean,
    modifier: Modifier = Modifier,
    keepScreenOn: Boolean = false,
    offline: Boolean = false,
    verboseLogging: Boolean = false,
    syncMode: SyncMode = SyncMode.WifiOnly,
    syncInterval: Int = DEFAULT_SYNC_INTERVAL_MINUTES,
    replayGainMode: ReplayGainMode = ReplayGainMode.Auto,
    replayGainPreamp: Float = 0f,
    sortNameMode: SortNameMode = SortNameMode.Name,
    songTapBehavior: SongTapBehavior = SongTapBehavior.InOrder,
    onSelectSource: (Long) -> Unit,
    onEditServer: (Long) -> Unit,
    onWifiQualityChange: (StreamQuality) -> Unit,
    onMobileQualityChange: (StreamQuality) -> Unit,
    onSyncConcurrencyChange: (Int) -> Unit,
    onSyncModeChange: (SyncMode) -> Unit = {},
    onSyncIntervalChange: (Int) -> Unit = {},
    onDownloadQualityChange: (StreamQuality) -> Unit,
    onDownloadOverMeteredChange: (Boolean) -> Unit,
    onScrobblingChange: (Boolean) -> Unit,
    onReplayGainModeChange: (ReplayGainMode) -> Unit = {},
    onReplayGainPreampChange: (Float) -> Unit = {},
    onSortNameModeChange: (SortNameMode) -> Unit = {},
    onSongTapBehaviorChange: (SongTapBehavior) -> Unit = {},
    onKeepScreenOnChange: (Boolean) -> Unit = {},
    onOfflineChange: (Boolean) -> Unit = {},
    onVerboseLoggingChange: (Boolean) -> Unit = {},
    onAddServer: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLicenses: () -> Unit,
    onShareLogs: () -> Unit,
    onBack: () -> Unit,
    dismissals: Flow<Unit> = emptyFlow(),
) {
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var page by rememberSaveable { mutableStateOf(SettingsPage.Main) }
    DismissOnRequest(dismissals) { dialog = null }
    BackHandler(enabled = page != SettingsPage.Main) { page = SettingsPage.Main }
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val shareLabel = stringResource(R.string.settings_share_app)
    val shareApp = {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, PROJECT_HOMEPAGE)
        context.startActivity(Intent.createChooser(send, shareLabel))
    }
    val openUrl = { url: String ->
        runCatching { uriHandler.openUri(url) }
        Unit
    }
    val title =
        stringResource(
            when (page) {
                SettingsPage.Main -> R.string.navigation_tabs_settings
                SettingsPage.Application -> R.string.settings_application
                SettingsPage.Playback -> R.string.settings_music_name
                SettingsPage.Storage -> R.string.settings_storage
            },
        )

    // Each page keeps its own scroll position.
    key(page) {
        SettingsPageFrame(
            title = title,
            onBack = if (page == SettingsPage.Main) null else ({ page = SettingsPage.Main }),
            onClose = if (page == SettingsPage.Main) onBack else null,
            modifier = modifier,
        ) {
            when (page) {
                SettingsPage.Main -> {
                    item { SectionHeader(stringResource(R.string.settings_music_sources)) }
                    item {
                        SettingsCard {
                            sources.forEach { source ->
                                val active = source.id == activeSourceId
                                SettingsRow(
                                    title = source.name,
                                    subtitle = source.address,
                                    onClick = { if (active) onEditServer(source.id) else onSelectSource(source.id) },
                                    onClickLabel =
                                        stringResource(
                                            if (active) R.string.edit_source_description else R.string.use_source_description,
                                            source.name,
                                        ),
                                    trailing = {
                                        if (active) {
                                            Icon(
                                                AppIcons.CheckCircle,
                                                contentDescription = null,
                                                tint = ACTIVE_GREEN,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                        IconButton(onClick = { onEditServer(source.id) }) {
                                            Icon(
                                                AppIcons.ChevronRight,
                                                contentDescription =
                                                    stringResource(R.string.edit_source_description, source.name),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                )
                            }
                            SettingsRow(
                                title = stringResource(R.string.settings_servers_actions_add),
                                icon = AppIcons.Add,
                                titleColor = MaterialTheme.colorScheme.primary,
                                onClick = onAddServer,
                                divider = false,
                            )
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                    item {
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.settings_application),
                                icon = AppIcons.Paintbrush,
                                onClick = { page = SettingsPage.Application },
                                trailing = { Chevron() },
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_music_name),
                                icon = AppIcons.PlayCircle,
                                onClick = { page = SettingsPage.Playback },
                                trailing = { Chevron() },
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_storage),
                                icon = AppIcons.Storage,
                                onClick = { page = SettingsPage.Storage },
                                trailing = { Chevron() },
                                divider = false,
                            )
                        }
                    }
                    item { SectionHeader(stringResource(R.string.settings_about_name)) }
                    item {
                        SettingsCard {
                            SettingsRow(title = shareLabel, icon = AppIcons.Share, onClick = shareApp)
                            SettingsRow(
                                title = stringResource(R.string.settings_report_issue),
                                icon = AppIcons.Report,
                                onClick = { openUrl(ISSUES_URL) },
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_view_github),
                                icon = AppIcons.Link,
                                onClick = { openUrl(PROJECT_HOMEPAGE) },
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_acknowledgements),
                                icon = AppIcons.Acknowledgements,
                                onClick = onOpenLicenses,
                                trailing = { Chevron() },
                                divider = false,
                            )
                        }
                    }
                    item {
                        val version = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME)
                        Text(
                            if (BuildConfig.COMMIT_HASH.isEmpty()) version else "$version (${BuildConfig.COMMIT_HASH})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        )
                    }
                }

                SettingsPage.Application -> {
                    item { SectionHeader(stringResource(R.string.settings_network_name)) }
                    item {
                        SettingsCard {
                            SwitchRow(
                                title = stringResource(R.string.settings_network_options_offline_mode),
                                subtitle =
                                    stringResource(
                                        if (offline) {
                                            R.string.settings_network_options_offline_mode_on
                                        } else {
                                            R.string.settings_network_options_offline_mode_off
                                        },
                                    ),
                                checked = offline,
                                onCheckedChange = onOfflineChange,
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_sync_auto_title),
                                subtitle = syncModeLabel(resources, syncMode),
                                onClick = { dialog = SettingsDialog.SyncMode },
                            )
                            SettingsRow(
                                title = stringResource(R.string.sync_interval),
                                subtitle = syncIntervalLabel(resources, syncInterval),
                                onClick = { dialog = SettingsDialog.SyncInterval },
                            )
                            SettingsRow(
                                title = stringResource(R.string.sync_concurrency),
                                subtitle = concurrencyLabel(resources, syncConcurrency),
                                onClick = { dialog = SettingsDialog.SyncConcurrency },
                                divider = false,
                            )
                        }
                    }
                    item { SectionHeader(stringResource(R.string.settings_library_name)) }
                    item {
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.settings_sort_names_title),
                                subtitle = sortNameModeLabel(resources, sortNameMode),
                                onClick = { dialog = SettingsDialog.SortNames },
                                divider = false,
                            )
                        }
                    }
                    item { SectionHeader(stringResource(R.string.settings_troubleshooting_name)) }
                    item {
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.settings_about_actions_share_logs),
                                icon = AppIcons.Share,
                                onClick = onShareLogs,
                            )
                            SwitchRow(
                                title = stringResource(R.string.settings_about_verbose_logging),
                                subtitle = stringResource(R.string.settings_about_verbose_logging_description),
                                checked = verboseLogging,
                                onCheckedChange = onVerboseLoggingChange,
                                divider = false,
                            )
                        }
                    }
                }

                SettingsPage.Playback -> {
                    item { SectionHeader(stringResource(R.string.settings_network_name)) }
                    item {
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.settings_network_options_max_bitrate_wifi_title),
                                subtitle = qualityLabel(wifiQuality),
                                onClick = { dialog = SettingsDialog.WifiQuality },
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_network_options_max_bitrate_mobile_title),
                                subtitle = qualityLabel(mobileQuality),
                                onClick = { dialog = SettingsDialog.MobileQuality },
                                divider = false,
                            )
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                    item {
                        SettingsCard {
                            SwitchRow(
                                title = stringResource(R.string.settings_music_options_scrobble_title),
                                subtitle = stringResource(R.string.settings_music_options_scrobble_description_on),
                                checked = scrobbling,
                                onCheckedChange = onScrobblingChange,
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_replay_gain_title),
                                subtitle = replayGainModeLabel(resources, replayGainMode),
                                onClick = { dialog = SettingsDialog.ReplayGain },
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_replay_gain_preamp_title),
                                subtitle = replayGainPreampLabel(resources, replayGainPreamp),
                                onClick = { dialog = SettingsDialog.ReplayGainPreamp },
                            )
                            SwitchRow(
                                title = stringResource(R.string.settings_music_options_keep_screen_on_title),
                                subtitle = stringResource(R.string.settings_music_options_keep_screen_on_description),
                                checked = keepScreenOn,
                                onCheckedChange = onKeepScreenOnChange,
                            )
                            SettingsRow(
                                title = stringResource(R.string.settings_music_options_song_tap_title),
                                subtitle = songTapBehaviorLabel(resources, songTapBehavior),
                                onClick = { dialog = SettingsDialog.SongTap },
                                divider = false,
                            )
                        }
                    }
                }

                SettingsPage.Storage -> {
                    item { SectionHeader(stringResource(R.string.downloads_title)) }
                    item {
                        SettingsCard {
                            SettingsRow(
                                title = stringResource(R.string.download_quality),
                                subtitle = qualityLabel(downloadQuality),
                                onClick = { dialog = SettingsDialog.DownloadQuality },
                            )
                            SwitchRow(
                                title = stringResource(R.string.download_over_mobile),
                                subtitle =
                                    stringResource(
                                        if (downloadOverMetered) {
                                            R.string.download_network_wifi_and_mobile
                                        } else {
                                            R.string.download_network_wifi_only
                                        },
                                    ),
                                checked = downloadOverMetered,
                                onCheckedChange = onDownloadOverMeteredChange,
                            )
                            SettingsRow(
                                title = stringResource(R.string.manage_downloads),
                                icon = AppIcons.Download,
                                onClick = onOpenDownloads,
                                trailing = { Chevron() },
                                divider = false,
                            )
                        }
                    }
                }
            }
        }
    }

    when (dialog) {
        SettingsDialog.WifiQuality -> {
            QualityDialog(
                title = stringResource(R.string.settings_network_options_max_bitrate_wifi_title),
                quality = wifiQuality,
                onSelect = onWifiQualityChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.MobileQuality -> {
            QualityDialog(
                title = stringResource(R.string.settings_network_options_max_bitrate_mobile_title),
                quality = mobileQuality,
                onSelect = onMobileQualityChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.DownloadQuality -> {
            QualityDialog(
                title = stringResource(R.string.download_quality),
                quality = downloadQuality,
                onSelect = onDownloadQualityChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.SyncConcurrency -> {
            ConcurrencyDialog(
                selected = syncConcurrency,
                onSelect = onSyncConcurrencyChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.SyncInterval -> {
            SyncIntervalDialog(
                selected = syncInterval,
                onSelect = onSyncIntervalChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.SyncMode -> {
            SyncModeDialog(
                selected = syncMode,
                onSelect = onSyncModeChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.ReplayGain -> {
            ReplayGainModeDialog(
                selected = replayGainMode,
                onSelect = onReplayGainModeChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.ReplayGainPreamp -> {
            ReplayGainPreampDialog(
                selected = replayGainPreamp,
                onSelect = onReplayGainPreampChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.SortNames -> {
            SortNameModeDialog(
                selected = sortNameMode,
                onSelect = onSortNameModeChange,
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.SongTap -> {
            SongTapBehaviorDialog(
                selected = songTapBehavior,
                onSelect = onSongTapBehaviorChange,
                onDismiss = { dialog = null },
            )
        }

        null -> {
            Unit
        }
    }
}

@Composable
private fun qualityLabel(quality: StreamQuality): String {
    val resources = LocalResources.current
    val format = quality.format ?: stringResource(R.string.stream_quality_server_default)
    return stringResource(R.string.download_status_summary, format, bitrateLabel(resources, quality.maxBitrate))
}

private fun bitrateLabel(
    resources: Resources,
    kbps: Int,
): String =
    if (kbps == 0) {
        resources.getString(R.string.settings_network_values_unlimited_kbps)
    } else {
        resources.getString(R.string.settings_network_values_kbps, kbps.toString())
    }

private val syncConcurrencyOptions = listOf(1, 2, 4, 8, 16)

private val syncIntervalOptions = listOf(15, 60, 360, 720, DEFAULT_SYNC_INTERVAL_MINUTES)

private fun concurrencyLabel(
    resources: Resources,
    value: Int,
): String = if (value <= 1) resources.getString(R.string.sync_concurrency_sequential) else value.toString()

private fun syncIntervalLabel(
    resources: Resources,
    minutes: Int,
): String =
    if (minutes >= 60 && minutes % 60 == 0) {
        resources.getQuantityString(R.plurals.sync_interval_hours, minutes / 60, minutes / 60)
    } else {
        resources.getQuantityString(R.plurals.sync_interval_minutes, minutes, minutes)
    }

@Composable
private fun SyncIntervalDialog(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableIntStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sync_interval)) },
        text = {
            ChoiceGroup(
                header = stringResource(R.string.sync_interval_prompt),
                options = syncIntervalOptions.map { it to syncIntervalLabel(resources, it) },
                selected = draft,
                onSelect = { draft = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

@Composable
private fun ConcurrencyDialog(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableIntStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sync_concurrency)) },
        text = {
            ChoiceGroup(
                header = stringResource(R.string.sync_concurrency_parallel),
                options = syncConcurrencyOptions.map { it to concurrencyLabel(resources, it) },
                selected = draft,
                onSelect = { draft = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

private val syncModeOptions = SyncMode.entries

private fun syncModeLabel(
    resources: Resources,
    mode: SyncMode,
): String =
    when (mode) {
        SyncMode.Off -> resources.getString(R.string.sync_mode_off)
        SyncMode.WifiOnly -> resources.getString(R.string.sync_mode_wifi)
        SyncMode.Always -> resources.getString(R.string.sync_mode_always)
    }

@Composable
private fun SyncModeDialog(
    selected: SyncMode,
    onSelect: (SyncMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_sync_auto_title)) },
        text = {
            ChoiceGroup(
                header = stringResource(R.string.sync_mode_prompt),
                options = syncModeOptions.map { it to syncModeLabel(resources, it) },
                selected = draft,
                onSelect = { draft = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

private val sortNameModeOptions =
    listOf(SortNameMode.Name, SortNameMode.SortName, SortNameMode.NonLatin)

private fun sortNameModeLabel(
    resources: Resources,
    mode: SortNameMode,
): String =
    when (mode) {
        SortNameMode.SortName -> resources.getString(R.string.sort_name_mode_sort_name)
        SortNameMode.Name -> resources.getString(R.string.sort_name_mode_name)
        SortNameMode.NonLatin -> resources.getString(R.string.sort_name_mode_non_latin)
    }

@Composable
private fun SortNameModeDialog(
    selected: SortNameMode,
    onSelect: (SortNameMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_sort_names_title)) },
        text = {
            ChoiceGroup(
                header = stringResource(R.string.settings_sort_names_prompt),
                options = sortNameModeOptions.map { it to sortNameModeLabel(resources, it) },
                selected = draft,
                onSelect = { draft = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

private fun songTapBehaviorLabel(
    resources: Resources,
    behavior: SongTapBehavior,
): String =
    when (behavior) {
        SongTapBehavior.InOrder -> resources.getString(R.string.settings_music_options_song_tap_in_order)
        SongTapBehavior.KeepShuffle -> resources.getString(R.string.settings_music_options_song_tap_keep_shuffle)
        SongTapBehavior.Shuffle -> resources.getString(R.string.settings_music_options_song_tap_shuffle)
    }

@Composable
private fun SongTapBehaviorDialog(
    selected: SongTapBehavior,
    onSelect: (SongTapBehavior) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_music_options_song_tap_title)) },
        text = {
            ChoiceGroup(
                header = stringResource(R.string.settings_music_options_song_tap_prompt),
                options = SongTapBehavior.entries.map { it to songTapBehaviorLabel(resources, it) },
                selected = draft,
                onSelect = { draft = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

@Composable
private fun ReplayGainModeDialog(
    selected: ReplayGainMode,
    onSelect: (ReplayGainMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_replay_gain_title)) },
        text = {
            ChoiceGroup(
                header = stringResource(R.string.settings_replay_gain_prompt),
                options = ReplayGainMode.entries.map { it to replayGainModeLabel(resources, it) },
                selected = draft,
                onSelect = { draft = it },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReplayGainPreampDialog(
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(selected) { mutableFloatStateOf(snapReplayGainPreampDb(selected)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_replay_gain_preamp_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.settings_replay_gain_preamp_prompt),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { draft = stepReplayGainPreampDb(draft, -1) },
                        enabled = draft > MIN_REPLAY_GAIN_PREAMP_DB,
                    ) {
                        Icon(
                            AppIcons.Remove,
                            contentDescription = stringResource(R.string.settings_replay_gain_preamp_decrease),
                        )
                    }
                    Slider(
                        value = draft,
                        onValueChange = { draft = snapReplayGainPreampDb(it) },
                        valueRange = MIN_REPLAY_GAIN_PREAMP_DB..MAX_REPLAY_GAIN_PREAMP_DB,
                        steps = REPLAY_GAIN_PREAMP_STEPS,
                        // Compose Material 3 draws one track tick per step, and at 59 steps they
                        // smear together, so the ticks are suppressed and the snapping kept.
                        track = { state -> SliderDefaults.Track(sliderState = state, drawTick = { _, _ -> }) },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { draft = stepReplayGainPreampDb(draft, 1) },
                        enabled = draft < MAX_REPLAY_GAIN_PREAMP_DB,
                    ) {
                        Icon(
                            AppIcons.Add,
                            contentDescription = stringResource(R.string.settings_replay_gain_preamp_increase),
                        )
                    }
                }
                Text(
                    replayGainPreampLabel(resources, draft),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = { draft = 0f },
                    enabled = draft != 0f,
                ) { Text(stringResource(R.string.settings_replay_gain_preamp_reset)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
                TextButton(
                    onClick = {
                        onSelect(draft)
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.action_done)) }
            }
        },
    )
}

@Composable
private fun QualityDialog(
    title: String,
    quality: StreamQuality,
    onSelect: (StreamQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    var draft by remember(quality) { mutableStateOf(quality) }
    val scrollState = rememberScrollState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box {
                Column(modifier = Modifier.verticalScroll(scrollState)) {
                    ChoiceGroup(
                        header = stringResource(R.string.maximum_bitrate),
                        options = bitrateOptions.map { it to bitrateLabel(resources, it) },
                        selected = draft.maxBitrate,
                        onSelect = { draft = draft.copy(maxBitrate = it) },
                    )
                    Spacer(Modifier.height(16.dp))
                    ChoiceGroup(
                        header = stringResource(R.string.settings_network_options_stream_format),
                        options =
                            streamFormats.map {
                                it to
                                    (it ?: resources.getString(R.string.settings_network_options_stream_format_server_default))
                            },
                        selected = draft.format,
                        onSelect = { draft = draft.copy(format = it) },
                    )
                }
                if (scrollState.canScrollForward) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(32.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, MaterialTheme.colorScheme.surfaceContainerHigh),
                                    ),
                                ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelect(draft)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.actions_cancel)) }
        },
    )
}

@Composable
private fun <T> ChoiceGroup(
    header: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(header, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        options.forEach { (value, label) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onSelect(value) },
            ) {
                RadioButton(selected = value == selected, onClick = { onSelect(value) })
                Spacer(Modifier.width(8.dp))
                Text(label)
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** A page of the settings sheet: a centred title between floating glass buttons. */
@Composable
private fun SettingsPageFrame(
    title: String,
    onBack: (() -> Unit)?,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val backdrop = rememberPageBackdrop()
    val background = MaterialTheme.colorScheme.background
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(modifier.fillMaxSize().background(background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop),
            contentPadding = PaddingValues(top = statusBar + 60.dp, bottom = navBar + 24.dp),
            content = content,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to background, 0.75f to background.copy(alpha = 0.9f), 1f to Color.Transparent))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp)) {
                onBack?.let {
                    GlassCircleButton(backdrop, it) {
                        Icon(
                            AppIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigation_back),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(44.dp)) {
                onClose?.let {
                    GlassCircleButton(backdrop, it) {
                        Icon(
                            AppIcons.Close,
                            contentDescription = stringResource(R.string.info_close),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/** The inset rounded group that holds related rows. */
@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

@Composable
private fun SettingsRow(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    titleColor: Color = Color.Unspecified,
    onClickLabel: String? = null,
    divider: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let {
                Icon(it, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing()
        }
        if (divider) {
            HorizontalDivider(
                Modifier.padding(start = if (icon == null) 20.dp else 58.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    divider: Boolean = true,
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        onClick = { onCheckedChange(!checked) },
        divider = divider,
        trailing = {
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors =
                    SwitchDefaults.colors(
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
            )
        },
    )
}

@Composable
private fun Chevron() {
    Icon(
        AppIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 8.dp).size(18.dp),
    )
}
