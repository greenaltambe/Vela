package com.greenaltambe.vela.ui.screens

import androidx.compose.material3.toShape
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.Accent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.indication
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.Account
import com.greenaltambe.vela.auth.AccountKind
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.look.pressable
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route

/**
 * The avatar button in the top bar: the active account's picture, or "Local" when nobody is signed in.
 * A tap opens the Profile menu. With more than one account (and outside incognito):
 * - holding it opens the account list right under it ([QuickSwitcher]); still holding, slide onto an account and let go to switch to it, or let go
 *   and tap one (secondary click does the same on desktop);
 * - swiping it up switches to the next account, down to the previous one (in the order of the accounts list, wrapping round). The new name is
 *   shown under the button for a moment, as the picture alone can look alike.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileButton(services: AppServices, onClick: () -> Unit) {
    val account by services.accounts.active.collectAsState()
    val all by services.accounts.all.collectAsState()
    // The picture round, on a tonal ring of the same shape, so none of it is cut away.
    val cookie = androidx.compose.foundation.shape.CircleShape
    val incognito = services.isPrivate
    val ring = if (incognito) com.greenaltambe.vela.ui.theme.ExtraColors.incognito else MaterialTheme.colorScheme.primaryContainer
    val canSwitch = !incognito && all.size > 1
    var quickOpen by remember { mutableStateOf(false) }
    var highlighted by remember { mutableStateOf<String?>(null) }
    var switchedTo by remember { mutableStateOf<Account?>(null) }
    val rows = remember { androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val interactions = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val latest by androidx.compose.runtime.rememberUpdatedState(Triple(all, account, onClick))
    // Which way the picture moves when the account changes: 1, the new one comes up from below (a swipe up, or a later account); -1, down from above.
    // Null: worked out from the accounts' order (a switch made elsewhere, such as the menu).
    var direction by remember { mutableStateOf<Int?>(null) }
    // The picture follows a swiping finger a little, and springs back when it lifts.
    val drag = remember { androidx.compose.animation.core.Animatable(0f) }
    val dragMax = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() }
    androidx.compose.runtime.LaunchedEffect(account.id) { direction = null }
    fun switchTo(a: Account, announce: Boolean, step: Int? = null) {
        val (list, current) = latest
        direction = step ?: if (list.indexOfFirst { it.id == a.id } >= list.indexOfFirst { it.id == current.id }) 1 else -1
        if (a.id != current.id) services.accounts.switchTo(a.id)
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
        if (announce) switchedTo = a
    }
    fun switchBy(step: Int) {
        val (list, current) = latest
        if (list.size < 2) return
        val i = list.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        switchTo(list[(i + step).mod(list.size)], announce = true, step = if (step > 0) 1 else -1)
    }
    fun openQuick() { switchedTo = null; highlighted = null; quickOpen = true; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }

    val gestures = if (!canSwitch) Modifier.clickable(onClick = onClick) else Modifier
        .indication(interactions, androidx.compose.material3.ripple())
        .onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(Unit) { profileGestures(interactions, scope, rows, { origin }, onTap = { latest.third() }, onHold = { openQuick() }, onSwipe = { up -> scope.launch { drag.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.6f)) }; if (up != null) switchBy(if (up) 1 else -1) },
            onSwipeDrag = { dy -> scope.launch { drag.snapTo((dy * 0.4f).coerceIn(-dragMax, dragMax)) } },
            onHover = { highlighted = it }, onRelease = { id -> highlighted = null; latest.first.firstOrNull { it.id == id }?.let { quickOpen = false; switchTo(it, announce = false) } }) }
        .semantics {
            role = androidx.compose.ui.semantics.Role.Button
            onClick(label = "Profile menu") { latest.third(); true }
            onLongClick(label = "Switch account") { openQuick(); true }
            customActions = listOf(
                androidx.compose.ui.semantics.CustomAccessibilityAction("Next account") { switchBy(1); true },
                androidx.compose.ui.semantics.CustomAccessibilityAction("Previous account") { switchBy(-1); true },
            )
        }
    androidx.compose.foundation.layout.Box {
        androidx.compose.foundation.layout.Box(Modifier.size(44.dp).clip(cookie).background(ring).border(1.dp, MaterialTheme.colorScheme.outlineVariant, cookie).then(gestures).padding(4.dp).testTag("profile.button"), contentAlignment = Alignment.Center) {
            // Incognito takes the account's picture away: nobody is watching.
            if (incognito) androidx.compose.material3.Icon(AppIcons.incognito, "Incognito", Modifier.size(24.dp).testTag("profile.incognitoIcon"), tint = com.greenaltambe.vela.ui.theme.ExtraColors.onIncognito)
            else androidx.compose.animation.AnimatedContent(
                account, Modifier.graphicsLayer { translationY = drag.value }, contentKey = { it.id }, label = "profile.avatar",
                transitionSpec = {
                    val way = direction ?: if (all.indexOfFirst { it.id == targetState.id } >= all.indexOfFirst { it.id == initialState.id }) 1 else -1
                    val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    (androidx.compose.animation.slideInVertically(slide) { h -> way * h } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)))
                        .togetherWith(androidx.compose.animation.slideOutVertically(slide) { h -> -way * h } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)))
                        .using(androidx.compose.animation.SizeTransform(clip = true))
                },
            ) { a -> Avatar(accountName(a), size = 36.dp, url = a.avatarUrl.takeIf { a.kind != AccountKind.LOCAL }, shape = cookie) }
        }
        val below = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.unit.IntOffset(0, (44.dp + Spacing.xs).roundToPx()) }
        if (quickOpen && canSwitch) QuickSwitcher(all, account.id, highlighted, below, rows, onPick = { quickOpen = false; switchTo(it, announce = false) }, onDismiss = { quickOpen = false; highlighted = null })
        switchedTo?.let { a ->
            androidx.compose.runtime.LaunchedEffect(a) { kotlinx.coroutines.delay(1600); switchedTo = null }
            androidx.compose.ui.window.Popup(alignment = Alignment.TopEnd, offset = below) {
                val shown = remember { androidx.compose.animation.core.MutableTransitionState(false) }.apply { targetState = true }
                androidx.compose.animation.AnimatedVisibility(shown, enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it / 2 }) {
                Text(
                    accountName(a), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.widthIn(max = 240.dp).clip(CircleShape).background(MaterialTheme.colorScheme.inverseSurface).padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("profile.switched"),
                )
                }
            }
        }
    }
}

private fun accountName(a: Account) = if (a.kind == AccountKind.LOCAL) "Local" else a.displayName

/**
 * The button's own gesture reading. Within the long-press time: a release is a tap; a mostly vertical move past the touch slop is a swipe (the
 * account changes when the finger lifts, up or down by where it ended); any other move cancels. Held that long: [onHold], then the finger is
 * followed over the list ([rows], in root coordinates) and lifting it over a row picks that row. A secondary click opens the list at once.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.profileGestures(
    interactions: androidx.compose.foundation.interaction.MutableInteractionSource,
    scope: kotlinx.coroutines.CoroutineScope,
    rows: Map<String, androidx.compose.ui.geometry.Rect>,
    origin: () -> androidx.compose.ui.geometry.Offset,
    onTap: () -> Unit, onHold: () -> Unit, onSwipe: (up: Boolean?) -> Unit, onSwipeDrag: (dy: Float) -> Unit,
    onHover: (String?) -> Unit, onRelease: (String?) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (currentEvent.buttons.isSecondaryPressed) { down.consume(); onHold(); return@awaitEachGesture }
    val press = androidx.compose.foundation.interaction.PressInteraction.Press(down.position)
    scope.launch { interactions.emit(press) }
    fun end(release: Boolean) = scope.launch { interactions.emit(if (release) androidx.compose.foundation.interaction.PressInteraction.Release(press) else androidx.compose.foundation.interaction.PressInteraction.Cancel(press)) }
    val slop = viewConfiguration.touchSlop
    // 0: lifted (a tap), 1: a vertical swipe began, 2: moved another way, null: still held at the timeout.
    val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull 2
            if (!c.pressed) { c.consume(); return@withTimeoutOrNull 0 }
            val d = c.position - down.position
            if (kotlin.math.abs(d.y) > slop && kotlin.math.abs(d.y) > kotlin.math.abs(d.x)) { c.consume(); return@withTimeoutOrNull 1 }
            if (d.getDistance() > slop) return@withTimeoutOrNull 2
        }
        @Suppress("UNREACHABLE_CODE") 2
    }
    when (early) {
        0 -> { end(true); onTap() }
        1 -> {
            end(false)
            var last = down.position
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                c.consume()
                if (!c.pressed) { last = c.position; break }
                last = c.position
                onSwipeDrag(last.y - down.position.y)
            }
            val dy = last.y - down.position.y
            onSwipe(if (kotlin.math.abs(dy) > slop) dy < 0 else null)
        }
        2 -> end(false)
        else -> {
            end(true)
            onHold()
            var over: String? = null
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                c.consume()
                val at = origin() + c.position
                over = rows.entries.firstOrNull { it.value.contains(at) }?.key
                if (!c.pressed) break
                onHover(over)
            }
            onRelease(over)
        }
    }
}

/** The account list a hold on the profile button opens, under the button: every account, the active one ticked, [highlighted] the one under a held finger. */
@Composable
private fun QuickSwitcher(
    all: List<Account>, activeId: String, highlighted: String?, offset: androidx.compose.ui.unit.IntOffset,
    rows: MutableMap<String, androidx.compose.ui.geometry.Rect>, onPick: (Account) -> Unit, onDismiss: () -> Unit,
) {
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { rows.clear() } }
    androidx.compose.ui.window.Popup(alignment = Alignment.TopEnd, offset = offset, onDismissRequest = onDismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
        Column(
            Modifier.widthIn(min = 220.dp, max = 320.dp).shadow(8.dp, MaterialTheme.shapes.large).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .verticalScroll(rememberScrollState()).padding(vertical = Spacing.xs).testTag("profile.quickSwitcher"),
        ) {
            Text("Switch account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
            all.forEach { a ->
                val local = a.kind == AccountKind.LOCAL
                val active = a.id == activeId
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .background(if (a.id == highlighted) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .onGloballyPositioned { rows[a.id] = it.boundsInRoot() }
                        .clickable { onPick(a) }.padding(horizontal = Spacing.md, vertical = Spacing.xs).testTag("profile.quick.${a.id}"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Avatar(accountName(a), size = 36.dp, url = a.avatarUrl.takeIf { !local })
                    Column(Modifier.weight(1f)) {
                        Text(accountName(a), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (local) "On this device" else a.maskedEmail ?: a.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (active) androidx.compose.material3.Icon(AppIcons.check, "Current account", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * The Profile menu: the account card (name, masked handle, avatar, switch, add, sign out), then Settings and About. The rest used to be repeated
 * here (Customize, Downloads, History, Backup, Health); they live in Settings and the Library. Anonymous / local mode shows a
 * "Local" card with "Sign in". Each line closes the menu and opens its page on top of the current one (Back returns).
 */
@Composable
fun ProfileMenu(services: AppServices, navigator: Navigator, onDismiss: () -> Unit) {
    val account by services.accounts.active.collectAsState()
    val all by services.accounts.all.collectAsState()
    var showAbout by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var switching by remember { mutableStateOf(false) }
    fun go(route: Route) { onDismiss(); navigator.push(route) }
    val local = account.kind == AccountKind.LOCAL
    val incognito = services.isPrivate
    val everywhere = services.incognito.on

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = 420.dp).clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainer).verticalScroll(rememberScrollState()).padding(Spacing.md).testTag("profile.menu"),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm).testTag("profile.card"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Avatar(if (local) "Local" else account.displayName, size = 48.dp, url = account.avatarUrl.takeIf { !local })
                Column(Modifier.weight(1f)) {
                    Text(if (local) "Local" else account.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("profile.name"))
                    Text(if (local) "Nothing is shared: everything stays on this device." else account.maskedEmail ?: account.label, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Account actions only. Everything else (Customize, Downloads, History, Backup, Health) has its own place: the Settings page and the Library tab.
            if (local && !incognito) MenuLine("Sign in", "profile.signIn", AppIcons.account) { go(Route.Accounts) }
            // Switching is offered whenever there is another account to switch to, including from the local profile.
            if (all.size > 1) MenuLine("Switch account", "profile.switch", if (switching) AppIcons.chevronUp else AppIcons.chevronDown, supporting = "Or hold your picture in the top bar, or swipe it up or down.".takeIf { !incognito }) { switching = !switching }
            if (switching) all.filter { it.id != account.id }.forEach { a ->
                MenuLine(if (a.kind == AccountKind.LOCAL) "Local" else a.displayName, "profile.switchTo", null, leading = { Avatar(if (a.kind == AccountKind.LOCAL) "Local" else a.displayName, size = 32.dp, url = a.avatarUrl) }) { services.accounts.switchTo(a.id); onDismiss() }
            }
            if (!local) {
                if (!incognito) MenuLine("Add account", "profile.add", AppIcons.add) { go(Route.Accounts) }
                MenuLine("Sign out", "profile.signOut", AppIcons.close) { confirmSignOut = true }
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = Spacing.xs), color = MaterialTheme.colorScheme.outlineVariant)
            // The full switch. In an incognito tab it is still offered: it turns the other tabs incognito too.
            MenuLine(
                if (everywhere) "Turn off incognito" else if (incognito) "Turn on incognito everywhere" else "Turn on incognito", "profile.incognito", AppIcons.incognito,
                supporting = if (everywhere) "Nothing is being recorded." else (if (incognito) "This tab is incognito. " else "") + "No history, no searches, no account. Your IP address stays visible.",
            ) { onDismiss(); services.incognito.set(!everywhere) }
            MenuLine("Settings", "profile.settings", AppIcons.settings) { go(Route.Settings) }
            val newer = services.updates?.state?.collectAsState()?.value?.release
            MenuLine("About", "profile.about", AppIcons.info, supporting = newer?.let { "Version ${it.version} is available." }) { showAbout = true }
        }
    }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out of ${account.displayName}?") },
        text = { Text("The sign-in is removed from this device. Subscriptions and history already copied here stay.") },
        confirmButton = { TextButton(onClick = { services.accounts.signOut(account.id); confirmSignOut = false; onDismiss() }, modifier = Modifier.testTag("profile.signOut.confirm")) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
    )
    if (showAbout) AboutDialog(services) { showAbout = false }
}

/** One line of the profile menu: a Material list item (icon, text) that closes the menu when it acts. */
@Composable
private fun MenuLine(label: String, tag: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, leading: (@Composable () -> Unit)? = null, supporting: String? = null, onClick: () -> Unit) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = supporting?.let { s -> { Text(s, maxLines = 3, overflow = TextOverflow.Ellipsis) } },
        leadingContent = leading ?: icon?.let { i -> { androidx.compose.material3.Icon(i, null) } },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).testTag(tag),
    )
}

@Composable
fun AboutDialog(services: AppServices, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About Vela") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.verticalScroll(rememberScrollState()).testTag("about.text")) {
                services.updates?.let { com.greenaltambe.vela.ui.UpdateSection(it) }
                Text("A YouTube client that keeps working: several sources for every video, your data on your device.", style = MaterialTheme.typography.bodyMedium)
                Text("NewPipeExtractor ${com.greenaltambe.vela.health.NewPipeVersion.VERSION}; yt-dlp (checked ${com.greenaltambe.vela.health.GeneratedVersions.YTDLP_VERIFIED}).", style = MaterialTheme.typography.bodySmall)
                Text("Vela is free software under the GNU General Public License v3.0 or later. It is an independent project, not affiliated with or endorsed by YouTube or Google.", style = MaterialTheme.typography.bodySmall)
                Text("Open-source parts include NewPipeExtractor and youtubedl-android (GPL-3.0), yt-dlp (Unlicense), Python and QuickJS, libmpv (GPL/LGPL), AndroidX, Compose, OkHttp, SQLDelight and Coil (Apache-2.0), Material icons and symbols (Apache-2.0), Fluent icons (MIT, Copyright (c) 2020 Microsoft Corporation), Phosphor icons (MIT, Copyright (c) 2023 Phosphor Icons), Simple Icons (CC0). The full list with licences is THIRD_PARTY_NOTICES.md in the source repository.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
