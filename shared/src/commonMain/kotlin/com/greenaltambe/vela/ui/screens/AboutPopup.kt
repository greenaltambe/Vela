package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.health.GeneratedVersions
import com.greenaltambe.vela.health.NewPipeVersion
import com.greenaltambe.vela.ui.UpdateCard
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionGroup
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaFact
import com.greenaltambe.vela.ui.designsystem.VelaFactGroup
import com.greenaltambe.vela.ui.designsystem.VelaPagedSheet
import com.greenaltambe.vela.ui.look.VelaMark
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.update.UPDATE_REPO
import com.greenaltambe.vela.update.versionLabel

/** What Vela is, its version and updates, where its source is, and what it is made of. */
@Composable
fun AboutPopup(services: AppServices, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    val source = "github.com/$UPDATE_REPO"
    fun open(url: String) { runCatching { uri.openUri(url) } }
    val rows = listOf(
        VelaAction("Source code", AppIcons.link, source, stays = true, tag = "about.source") { open("https://$source") },
        VelaAction("Open-source parts", AppIcons.document, tag = "about.parts", page = VelaActionPage("Open-source parts") { PartsList { open("https://$source/blob/main/THIRD_PARTY_NOTICES.md") } }),
    )
    VelaPagedSheet(
        onDismiss, listOf(rows), "About Vela", Modifier.testTag("about.text"),
        foot = {
            Column(verticalArrangement = Arrangement.spacedBy(VelaTheme.styles.sheet.gap)) {
                VelaFactGroup(listOf(VelaFact("NewPipeExtractor", NewPipeVersion.VERSION), VelaFact("yt-dlp, checked version", GeneratedVersions.YTDLP_VERIFIED)))
                Text(
                    "Free software under the GNU General Public License v3.0 or later. An independent project, not affiliated with or endorsed by YouTube or Google.",
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            }
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            VelaMark(size = 64.dp)
            Text("Vela", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text("Version ${versionLabel(services.updates?.currentVersion ?: GeneratedVersions.APP)}", Modifier.testTag("update.current"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "A YouTube client that keeps working: several sources for every video, your data on your device.", Modifier.padding(horizontal = Spacing.md).padding(bottom = Spacing.sm),
                style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading), textAlign = TextAlign.Center,
            )
            services.updates?.let { UpdateCard(it) }
        }
    }
}

/** What Vela is built from, by licence. The notices themselves are in the repository. */
@Composable
private fun PartsList(onFullList: () -> Unit) = Column(Modifier.testTag("about.partsList"), verticalArrangement = Arrangement.spacedBy(VelaTheme.styles.sheet.gap)) {
    VelaFactGroup(listOf(VelaFact("NewPipeExtractor, youtubedl-android", supporting = "GPL-3.0"), VelaFact("libmpv", supporting = "GPL/LGPL")), heading = "GPL and LGPL")
    VelaFactGroup(listOf(VelaFact("AndroidX, Compose, OkHttp, SQLDelight, Coil"), VelaFact("Material icons and symbols")), heading = "Apache-2.0")
    VelaFactGroup(listOf(VelaFact("Fluent icons", supporting = "Copyright (c) 2020 Microsoft Corporation"), VelaFact("Phosphor icons", supporting = "Copyright (c) 2023 Phosphor Icons")), heading = "MIT")
    VelaFactGroup(listOf(VelaFact("Fonts", supporting = "Figtree, Archivo, Roboto, Inter, Nunito, Atkinson Hyperlegible Next, Literata")), heading = "SIL Open Font License")
    VelaFactGroup(listOf(VelaFact("yt-dlp", supporting = "Unlicense"), VelaFact("Python and QuickJS"), VelaFact("Simple Icons", supporting = "CC0")), heading = "Other")
    VelaActionGroup(listOf(VelaAction("Full list with licences", AppIcons.link, "THIRD_PARTY_NOTICES.md in the source code", tag = "about.notices", onClick = onFullList)))
}
