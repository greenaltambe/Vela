package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaCardGroup
import com.greenaltambe.vela.ui.designsystem.VelaCheckRow
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.settings.settingsSection
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.AuthState
import com.greenaltambe.vela.auth.BreakerState
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import kotlinx.coroutines.delay

/**
 * Shown on every screen: the active account signed out, or its breaker open ("paused"). The plain explanation says what
 * happened and that nothing is being sent; "Try now" asks first. Null while there is nothing to say.
 */
@Composable
fun rememberAccountBanner(services: AppServices, navigator: Navigator): (@Composable () -> Unit)? {
    val account by services.accounts.active.collectAsState()
    if (account.kind != com.greenaltambe.vela.auth.AccountKind.GOOGLE) return null
    val breaker by services.governors.forAccount(account.id).status.collectAsState()
    var confirming by remember { mutableStateOf(false) }
    val message: String? = when {
        account.authState != AuthState.OK -> "${account.displayName} is signed out. Add the account again to use it."
        breaker.state == BreakerState.OPEN -> "The account is paused" + (services.governors.forAccount(account.id).cooldownUntil()?.let { " until ${it.toString().substring(11, 16)} UTC" } ?: "") +
            " because ${breaker.lastSignal?.label ?: "Google pushed back"}. Vela sends nothing with it meanwhile; videos still play through the other sources."
        else -> null
    }
    if (message == null) return null
    return {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag("account.banner")) {
            Row(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 4, overflow = TextOverflow.Ellipsis)
                if (account.authState != AuthState.OK) VelaButton("Accounts", { navigator.push(Route.Accounts) }, kind = ButtonKind.TEXT)
                else VelaButton("Try now", { confirming = true }, Modifier.testTag("account.tryNow"), ButtonKind.TEXT)
            }
        }
        if (confirming) VelaDialog(
            "Try the account now?", { confirming = false },
            VelaAction("Try now", tag = "account.tryNowConfirm") { services.governors.forAccount(account.id).tryNow(); confirming = false }, dismissLabel = "Keep paused",
            text = "The pause exists to protect the account. Trying early sends one request; if Google pushes back again the pause gets longer.",
        )
    }
}

/**
 * At start and then daily, ask Google (through the governor) whether the active account's session still works. A network error changes nothing.
 * At start it lets Home go first: requests of an account are spaced seconds apart, and Home's own answer already tells when the session is over.
 */
@Composable
fun SessionCheckEffect(services: AppServices) {
    val account by services.accounts.active.collectAsState()
    val login = services.login ?: return
    LaunchedEffect(account.id) {
        if (account.kind != com.greenaltambe.vela.auth.AccountKind.GOOGLE || account.authState != AuthState.OK) return@LaunchedEffect
        services.homeFirst.await()
        while (true) {
            runCatching { login.checkSession(account.id) }
            delay(24L * 60 * 60 * 1000)
        }
    }
}

/** Right after signing in: an account starts with an empty history here, so the one kept without an account is offered to it. Asked once per sign-in. */
@Composable
fun HistoryCopyOffer(services: AppServices) {
    val id = services.accounts.signedInNow.collectAsState().value ?: return
    val count = rememberAsync(id, first = { null as Long? }, compute = {
        fun of(account: String) = com.greenaltambe.vela.data.HistoryLibrary(services.database, account)
        if (services.isPrivate || of(id).count() > 0) 0L else of(com.greenaltambe.vela.data.LOCAL_ACCOUNT).count()
    }) ?: return
    if (count == 0L) { LaunchedEffect(id) { services.accounts.signInSeen() }; return }
    VelaDialog(
        "Keep your watch history?", { services.accounts.signInSeen() },
        VelaAction("Copy history", tag = "history.copy") {
            com.greenaltambe.vela.data.HistoryLibrary(services.database, com.greenaltambe.vela.data.LOCAL_ACCOUNT).copyTo(id)
            services.accountHistory.revision.value++
            services.accounts.signInSeen()
        }, dismissLabel = "Start empty",
        text = "What you watched before signing in is kept apart from this account. Copy it, and videos resume where you left them. It stays in Vela and isn't sent to YouTube.",
    )
}

/**
 * The gate before a Google account is added: the risk in plain words, and the activity-reporting choice (off). Kept short on purpose. [onAccepted] runs only after both acknowledgements are ticked.
 */
@Composable
fun AccountOnboardingDialog(services: AppServices, onDismiss: () -> Unit, onAccepted: () -> Unit) {
    var understandsTerms by remember { mutableStateOf(false) }
    var throwaway by remember { mutableStateOf(false) }
    VelaDialog(
        "Before you add an account", onDismiss,
        VelaAction("Continue", enabled = understandsTerms && throwaway, tag = "onboarding.continue") { onAccepted() },
    ) {
        Text("YouTube's terms don't allow third-party apps like Vela, so Google could limit or close the account you add. A spare account is safer.", style = MaterialTheme.typography.bodyMedium)
        VelaCardGroup {
            VelaCheckRow("I understand", understandsTerms, { understandsTerms = it }, Modifier.testTag("onboarding.terms"))
            VelaCheckRow("I'm using a spare account", throwaway, { throwaway = it }, Modifier.testTag("onboarding.throwaway"), "Or I'm fine with using this one")
        }
        Text("What you watch isn't added to your YouTube history unless you turn that on in Settings > Privacy.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("onboarding.noReporting"))
    }
}

/** Account activity: everything the account did, newest first, with the governor's decision. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountActivityScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val account by services.accounts.active.collectAsState()
    var revision by remember { mutableStateOf(0) }
    val rows = remember(revision, account.id) { services.audit.recent(account.id, 300) }
    var clearing by remember { mutableStateOf(false) }
    if (clearing) VelaDialog(
        "Clear the account activity?", { clearing = false },
        VelaAction("Clear", destructive = true, tag = "activity.purgeConfirm") { services.audit.purge(account.id); revision++; clearing = false },
        text = "The list of requests made with this account is deleted from this device for good. The account itself and its limits stay as they are.",
    )
    com.greenaltambe.vela.ui.settings.SettingsScaffold("Account activity", modifier, onBack = { navigator.back() }, listTag = "activity.list") {
        item(key = "summary") {
            // The buttons go under the words where large text leaves no room beside them.
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically) {
                Text("${rows.size} request(s) with ${account.label}", Modifier.padding(horizontal = Spacing.md), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VelaButton("Refresh", { revision++ }, kind = ButtonKind.TEXT)
                VelaButton("Clear", { clearing = true }, Modifier.testTag("activity.purge"), ButtonKind.TEXT, enabled = rows.isNotEmpty())
            }
        }
        if (rows.isEmpty()) item(key = "none") { EmptyState("The account has not been used yet.") }
        settingsSection("activity", "", rows, { "${it.at}-${it.kind}-${it.host}" }) { r ->
            VelaListItem("${r.kind} · ${r.host}", supporting = "${r.at.toString().substring(0, 19).replace('T', ' ')} · ${r.result} · ${r.decision}")
        }
    }
}

/**
 * "Playback may be broken": shown when every source failed the health checks twice in a row. Not spammy: one line, dismissed
 * for as long as the failure streak stays at the length it had when dismissed (it returns if it gets worse after a recovery). Null while there is nothing to say.
 */
@Composable
fun rememberHealthBanner(services: AppServices, navigator: Navigator): (@Composable () -> Unit)? {
    val health = services.health ?: return null
    val alert by health.alert.collectAsState()
    var dismissedAt by remember { mutableStateOf(0) }
    val a = alert ?: return null
    if (a.streak <= dismissedAt) return null
    return {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag("health.banner")) {
            Row(Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(a.message(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 4, overflow = TextOverflow.Ellipsis)
                VelaButton("Details", { navigator.push(Route.Health) }, kind = ButtonKind.TEXT)
                VelaButton("Dismiss", { dismissedAt = a.streak }, Modifier.testTag("health.banner.dismiss"), ButtonKind.TEXT)
            }
        }
    }
}

/** "YouTube wants to check you are human": shown while a request waits on a captcha; Solve opens the platform's solver, Not now gives up. Null while none waits. */
@Composable
fun rememberCaptchaBanner(services: AppServices): (@Composable () -> Unit)? {
    val coordinator = services.captcha ?: return null
    val url by coordinator.pending.collectAsState()
    val challenge = url ?: return null
    return {
        Column(Modifier.fillMaxWidth().padding(Spacing.sm).testTag("captcha.banner"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("YouTube wants to check that you are not a robot before it answers.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (services.solveCaptcha != null) VelaButton("Solve it", { services.solveCaptcha(challenge) }, Modifier.testTag("captcha.solve"))
                VelaButton("Not now", { coordinator.dismiss() }, Modifier.testTag("captcha.dismiss"), ButtonKind.SECONDARY)
            }
        }
    }
}
