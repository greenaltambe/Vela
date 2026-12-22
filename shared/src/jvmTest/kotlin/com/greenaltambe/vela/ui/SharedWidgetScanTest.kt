package com.greenaltambe.vela.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Lint-style guard, like ThemeSourceScanTest: a screen builds its controls from `ui/designsystem` (VelaButton, VelaChip, VelaMenu, VelaItemMenu, VelaSwitchRow,
 * VelaVideoCard, ...) and not from Material's own or from the older widgets that the design system replaced. Each of those looks a little different, and the row-edge
 * and spacing tests only measure the components they know of, so an old widget slips through unseen. Files below still hold old ones: their count can only go down.
 * Lower a number when you migrate one; never raise it, and never add a file.
 */
class SharedWidgetScanTest {
    private val banned = listOf(
        "DropdownMenu", "DropdownMenuItem", "ExpressiveChip", "FilledTonalButton", "OutlinedButton", "TextButton", "Switch", "FilterChip", "AssistChip", "AlertDialog",
        "ModalBottomSheet", "SubscribeButton", "ActionChip", "SkeletonCard", "VideoCard", "PrimaryButton", "SecondaryButton", "Button", "FilledTonalIconButton",
    ).map { Regex("(?<![A-Za-z])${it}\\(") }
    private val allowed = setOf("designsystem", "theme", "look", "debug")

    private val baseline = mapOf(
        "AppShell.kt" to 3,
        "DebugScreen.kt" to 5,
        "IncognitoUi.kt" to 5,
        "UpdateUi.kt" to 6,
        "WellbeingDialog.kt" to 6,
        "components/Carousel.kt" to 2,
        "components/Components.kt" to 6,
        "components/DesktopSearchPill.kt" to 1,
        "components/States.kt" to 1,
        "components/VelaSheet.kt" to 1,
        "player/PlayerView.kt" to 6,
        "screens/AccountSafetyUi.kt" to 14,
        "screens/AccountsScreen.kt" to 14,
        "screens/BackupScreen.kt" to 7,
        "screens/BlocklistScreen.kt" to 2,
        "screens/ChannelLinkScreen.kt" to 2,
        "screens/ChannelPlaylistScreen.kt" to 6,
        "screens/Common.kt" to 1,
        "screens/CustomizeScreens.kt" to 1,
        "screens/DownloadRulesScreen.kt" to 6,
        "screens/DownloadsScreen.kt" to 1,
        "screens/HealthScreen.kt" to 2,
        "screens/HistoryScreen.kt" to 2,
        "screens/Lists.kt" to 6,
        "screens/LocalFeedsUi.kt" to 9,
        "screens/NotificationsScreen.kt" to 1,
        "screens/PlaylistUi.kt" to 12,
        "screens/ProfileMenu.kt" to 5,
        "screens/SyncScreen.kt" to 17,
        "screens/YouTubeFeedsUi.kt" to 12,
    )

    @Test fun noScreenGrowsItsOldWidgets() {
        val root = File("src/commonMain/kotlin/com/greenaltambe/vela/ui")
        assertTrue(root.isDirectory, "run from the :shared module")
        val found = root.walkTopDown().filter { it.extension == "kt" && it.relativeTo(root).invariantSeparatorsPath.substringBefore('/') !in allowed }.associate { f ->
            val n = f.readLines().count { line ->
                val t = line.trim()
                !t.startsWith("*") && !t.startsWith("//") && !t.startsWith("/*") && !Regex("""\bfun\s""").containsMatchIn(t.substringBefore("(")) && banned.any { it.containsMatchIn(line) }
            }
            f.relativeTo(root).invariantSeparatorsPath to n
        }.filterValues { it > 0 }
        val worse = found.filter { (file, n) -> n > (baseline[file] ?: 0) }.map { (file, n) -> "$file: $n old widgets, ${baseline[file] ?: 0} allowed" }
        assertTrue(worse.isEmpty(), "use the design system's components (ui/designsystem) instead of Material's or the older ones:\n" + worse.joinToString("\n"))
    }

    /** Files that still draw a video list with the old cards; a new list, or one moved over, is never added here. */
    private val oldVideoLists = setOf("screens/ChannelPlaylistScreen.kt")

    /** A list of videos that does not say `sharedCards = true` is drawn with the old cards, as Explore and Search once were. */
    @Test fun everyVideoListUsesTheSharedCards() {
        val root = File("src/commonMain/kotlin/com/greenaltambe/vela/ui")
        val bad = root.walkTopDown().filter { it.extension == "kt" }.mapNotNull { f ->
            val rel = f.relativeTo(root).invariantSeparatorsPath
            val text = f.readLines().filter { !it.trim().startsWith("*") && !it.trim().startsWith("//") }
            val calls = text.count { Regex("""(?<![A-Za-z])VideoCollection\(""").containsMatchIn(it) && !Regex("""\bfun\s""").containsMatchIn(it) }
            val shared = text.count { "sharedCards = true" in it }
            if (calls > shared && rel !in oldVideoLists) "$rel: $calls video lists, $shared with sharedCards = true" else null
        }.toList()
        assertTrue(bad.isEmpty(), "draw video lists with the shared cards (sharedCards = true):\n" + bad.joinToString("\n"))
    }
}
