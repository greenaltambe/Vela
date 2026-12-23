package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaAvatar
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.update.versionLabel
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.indication
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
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
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.Account
import com.greenaltambe.vela.auth.AccountKind
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route

/**
 * The avatar button in the top bar: the active account's picture, or "Local" when nobody is signed in.
 * A tap opens the Profile menu, which gets the picture's place in the window. With more than one account (and outside incognito):
 * - holding it opens the account list right under it ([QuickSwitcher]); still holding, slide onto an account and let go to switch to it, or let go
 *   and tap one (secondary click does the same on desktop);
 * - swiping it up switches to the next account, down to the previous one (in the order of the accounts list, wrapping round). The new name is
 *   shown under the button for a moment, as the picture alone can look alike.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileButton(services: AppServices, onOpen: (IntRect?) -> Unit) {
    val place = remember { arrayOfNulls<IntRect>(1) }
    val onClick = { onOpen(place[0]) }
    val account by services.accounts.active.collectAsState()
    val all by services.accounts.all.collectAsState()
    val picture = com.greenaltambe.vela.ui.theme.VelaTheme.styles.topBar.avatar
    val round = androidx.compose.foundation.shape.CircleShape
    val incognito = services.isPrivate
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
        androidx.compose.foundation.layout.Box(Modifier.size(Spacing.minTouch).clip(round).then(gestures).testTag("profile.button"), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.layout.Box(Modifier.size(picture).onGloballyPositioned { place[0] = it.boundsInWindow().roundToIntRect() }.clip(round).background(if (incognito) com.greenaltambe.vela.ui.theme.ExtraColors.incognito else MaterialTheme.colorScheme.surfaceContainerHigh).border(1.dp, MaterialTheme.colorScheme.outlineVariant, round), contentAlignment = Alignment.Center) {
            // Incognito takes the account's picture away: nobody is watching.
            if (incognito) androidx.compose.material3.Icon(AppIcons.incognito, "Incognito", Modifier.size(20.dp).testTag("profile.incognitoIcon"), tint = com.greenaltambe.vela.ui.theme.ExtraColors.onIncognito)
            else androidx.compose.animation.AnimatedContent(
                account, Modifier.graphicsLayer { translationY = drag.value }, contentKey = { it.id }, label = "profile.avatar",
                transitionSpec = {
                    val way = direction ?: if (all.indexOfFirst { it.id == targetState.id } >= all.indexOfFirst { it.id == initialState.id }) 1 else -1
                    val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    (androidx.compose.animation.slideInVertically(slide) { h -> way * h } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)))
                        .togetherWith(androidx.compose.animation.slideOutVertically(slide) { h -> -way * h } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)))
                        .using(androidx.compose.animation.SizeTransform(clip = true))
                },
            ) { a -> Avatar(accountName(a), size = picture, url = a.avatarUrl.takeIf { a.kind != AccountKind.LOCAL }, shape = round) }
            }
        }
        val below = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.unit.IntOffset(0, (Spacing.minTouch).roundToPx()) }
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
 * The Profile menu, from the button of the top bar at [anchor]: who is using the app, the other accounts, incognito, Settings and About, and Sign out last. With touch it
 * is a floating sheet, with a mouse a menu under the button. The rest used to be repeated here (Customize, Downloads, History, Backup, Health); it lives in Settings and
 * the Library. While incognito is on, the accounts are left out: none of them is used. Each line opens its page on top of the current one (Back returns).
 */
@Composable
fun ProfileMenu(services: AppServices, navigator: Navigator, anchor: IntRect?, onDismiss: () -> Unit) {
    val account by services.accounts.active.collectAsState()
    val all by services.accounts.all.collectAsState()
    // The menu closes before what it leads to opens, so this outlives it.
    var open by remember { mutableStateOf(true) }
    var showAbout by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf<Account?>(null) }
    val local = account.kind == AccountKind.LOCAL
    val incognito = services.isPrivate
    val everywhere = services.incognito.on
    val name = accountName(account)
    val others = if (incognito) emptyList() else all.filter { it.id != account.id }
    val newer = services.updates?.state?.collectAsState()?.value?.release

    val accounts = if (incognito || (local && others.isEmpty())) emptyList() else others.map { a ->
        val here = a.kind == AccountKind.LOCAL
        VelaAction(accountName(a), supporting = if (here) "On this device" else a.maskedEmail ?: a.label, avatar = VelaAvatar(a.avatarUrl.takeIf { !here }), tag = "profile.switchTo") { services.accounts.switchTo(a.id) }
    } + VelaAction(
        "Add account", AppIcons.add, tag = "profile.add",
        note = "You can also switch from the top bar: hold your picture, or swipe it up or down.".takeIf { others.isNotEmpty() },
    ) { navigator.push(Route.Accounts) }
    // The full switch. In an incognito tab it is still offered: it turns the other tabs incognito too.
    val incognitoRow = VelaAction(
        if (incognito && !everywhere) "Incognito everywhere" else "Incognito", AppIcons.incognito, checked = everywhere, tag = "profile.incognito",
        supporting = if (everywhere) "Nothing is being recorded." else (if (incognito) "This tab is incognito. " else "") + "No history, no searches, no account. Your IP address stays visible.",
    ) { services.incognito.set(!everywhere) }
    val pages = listOf(
        VelaAction("Settings", AppIcons.settings, tag = "profile.settings") { navigator.push(Route.Settings) },
        VelaAction("About Vela", AppIcons.info, newer?.let { "Version ${versionLabel(it.version)} is available." }, dot = newer != null, tag = "profile.about") { showAbout = true },
    )
    val leave = if (local) emptyList() else listOf(VelaAction(if (incognito) "Sign out $name" else "Sign out", AppIcons.signOut, destructive = true, tag = "profile.signOut") { confirmSignOut = account })

    if (open) VelaItemMenu({ open = false }, emptyList(), listOf(accounts, listOf(incognitoRow), pages, leave), Modifier.testTag("profile.menu"), anchor, "Account", headed = true) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.smd)) {
            ProfileHead(
                account, incognito,
                when {
                    incognito && local -> "Nothing you do here is kept."
                    incognito -> if (everywhere) "$name is not used until you turn this off." else "$name is not used in this tab."
                    local -> "Everything stays on this device."
                    else -> account.maskedEmail ?: account.label
                },
            )
            if (local && !incognito && others.isEmpty()) VelaButton("Sign in", { open = false; navigator.push(Route.Accounts) }, Modifier.fillMaxWidth().testTag("profile.signIn"), icon = AppIcons.account)
        }
    }
    confirmSignOut?.let { leaving ->
        VelaDialog(
            "Sign out of ${leaving.displayName}?", { confirmSignOut = null },
            VelaAction("Sign out", tag = "profile.signOut.confirm") { services.accounts.signOut(leaving.id); confirmSignOut = null },
            text = "The sign-in is removed from this device. Subscriptions and history already copied here stay.",
        )
    }
    if (showAbout) AboutPopup(services) { showAbout = false }
    if (!open && !showAbout && confirmSignOut == null) LaunchedEffect(Unit) { onDismiss() }
}

/** Who is using the app: picture, name and one quiet line. In incognito nobody is, so the picture is the incognito mark, as on the button. */
@Composable
private fun ProfileHead(account: Account, incognito: Boolean, about: String) {
    val picture = if (LocalVelaPlatform.current.pointer) 40.dp else 48.dp
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.xs).testTag("profile.card"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.smd)) {
        if (incognito) Box(Modifier.size(picture).clip(CircleShape).background(ExtraColors.incognito), contentAlignment = Alignment.Center) { Icon(AppIcons.incognito, null, Modifier.size(picture / 2), tint = ExtraColors.onIncognito) }
        else Avatar(accountName(account), size = picture, url = account.avatarUrl.takeIf { account.kind != AccountKind.LOCAL })
        Column(Modifier.weight(1f)) {
            Text(if (incognito) "Incognito" else accountName(account), Modifier.testTag("profile.name"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(about, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
