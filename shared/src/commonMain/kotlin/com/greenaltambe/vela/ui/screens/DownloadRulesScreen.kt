package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaChoiceSheet
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import com.greenaltambe.vela.ui.designsystem.VelaRowSwitch
import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.designsystem.VelaSwitchRow
import com.greenaltambe.vela.ui.designsystem.VelaCardGroup
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.settings.settingsSection
import com.greenaltambe.vela.ui.settings.SettingsScaffold
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.downloads.AutoDownloadRule
import com.greenaltambe.vela.ui.nav.Navigator
import kotlinx.coroutines.launch

/** Library > Downloads > Automatic downloads: one rule per channel (or Watch later), each with quality, audio-only and Wi-Fi-only. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DownloadRulesScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    var revision by remember { mutableStateOf(0) }
    val rules = remember(revision) { services.autoDownloadRules.rules() }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AutoDownloadRule?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }

    SettingsScaffold("Automatic downloads", modifier, onBack = { navigator.back() }, listTag = "rules.list") {
        settingsSection("about", "", listOf("about"), { it }) { _ ->
            InfoRow("New videos are downloaded in the background (about every 6 hours on Android, 30 minutes on Linux while the app runs), always without your account. Watched automatic downloads are removed after the number of days set in Settings > Downloads; the storage cap there is enforced too.")
        }
        item(key = "actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
                VelaButton("Add rule", { adding = true }, modifier = Modifier.weight(1f).testTag("rules.add"))
                if (services.autoDownloader != null) VelaButton(if (running) "Running…" else "Run now", { running = true; scope.launch { result = runCatching { services.autoDownloader.run().describe() }.getOrElse { "Failed: ${it.message}" }; running = false } }, enabled = !running, modifier = Modifier.weight(1f).testTag("rules.runNow"), kind = ButtonKind.SECONDARY)
            }
        }
        result?.let { r -> item(key = "result") { VelaNotice(r, Modifier.padding(top = Spacing.sm).testTag("rules.result")) } }
        if (rules.isEmpty()) item(key = "empty") { EmptyState("No rules yet. Add one for Watch later or a channel (or use the switch on a channel page).") }
        if (rules.isNotEmpty()) settingsSection("rules", "Rules", rules, { it.target }) { r ->
            VelaListItem(r.name, Modifier.testTag("rules.row.${r.target}"), summary(r), onClick = { editing = r }, trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VelaRowSwitch(r.enabled, { services.autoDownloadRules.upsert(r.copy(enabled = it)); revision++ }, Modifier.testTag("rules.toggle.${r.target}"))
                    VelaIconButton(AppIcons.delete, "Delete the rule for ${r.name}", { services.autoDownloadRules.remove(r.target); revision++; toasts.show("Rule for ${r.name} deleted") { services.autoDownloadRules.upsert(r); revision++ } }, Modifier.testTag("rules.delete.${r.target}"))
                }
            })
        }
    }

    if (adding) {
        val taken = rules.map { it.target }.toSet()
        val options = buildList {
            if (AutoDownloadRule.WATCH_LATER !in taken) add(AutoDownloadRule.WATCH_LATER to "Watch later")
            services.subscriptions.all().filter { it.channelId !in taken }.forEach { add(it.channelId to it.name) }
        }
        if (options.isEmpty()) VelaInfoSheet("Add a rule for…", { adding = false }) { Text("Everything already has a rule.") }
        else VelaChoiceSheet("Add a rule for…", options.map { (t, n) ->
            VelaAction(n, tag = "rules.option.$t") { services.autoDownloadRules.upsert(AutoDownloadRule(t, n, sinceMs = services.clock.now().toEpochMilliseconds())); revision++ }
        }, { adding = false })
    }
    editing?.let { r ->
        var height by remember(r) { mutableStateOf(r.maxHeight) }; var audio by remember(r) { mutableStateOf(r.audioOnly) }; var wifi by remember(r) { mutableStateOf(r.wifiOnly) }
        VelaInfoSheet(r.name, { editing = null }, form = true, actions = listOf(
            VelaAction("Save", tag = "rules.save") { services.autoDownloadRules.upsert(r.copy(maxHeight = height, audioOnly = audio, wifiOnly = wifi)); revision++; editing = null },
            VelaAction("Cancel") { editing = null },
        )) {
            Text("Quality", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { listOf(360, 480, 720, 1080, null).forEach { h -> VelaChip(h?.let { "${it}p" } ?: "Best", height == h, { height = h }) } }
            VelaCardGroup {
                VelaSwitchRow("Audio only", audio, { audio = it }, Modifier.testTag("rules.audio"), "Download just the sound.")
                if (com.greenaltambe.vela.core.settings.Settings.downloadsWifiOnly in services.shownSettings) VelaSwitchRow("Only on Wi-Fi", wifi, { wifi = it }, Modifier.testTag("rules.wifi"), "Wait for an unmetered connection.")
            }
        }
    }
}

private fun summary(r: AutoDownloadRule) = buildString {
    append(if (r.audioOnly) "Audio only" else r.maxHeight?.let { "up to ${it}p" } ?: "best quality")
    append(if (r.wifiOnly) " · Wi-Fi only" else " · any network")
    if (!r.enabled) append(" · off")
}
