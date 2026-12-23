package com.greenaltambe.vela

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import com.greenaltambe.vela.ui.playState
import com.greenaltambe.vela.ui.playsShorts
import com.greenaltambe.vela.wellbeing.WellbeingGuard

/**
 * Tells the wellbeing limits about every tab's player for as long as the tab is open. Only the tab in front is composed, so its page reports nothing
 * once another tab is chosen, while its video plays on. (The page in front reports as well; time is measured, not counted per report.)
 */
@Composable
fun TabLimits(workspace: Workspace, guard: WellbeingGuard) {
    for (tab in workspace.allTabs()) key(tab.id) {
        DisposableEffect(tab, guard) {
            val off = guard.register { tab.player?.host.playState(tab.navigator.current.playsShorts, tab.incognito || workspace.incognito?.on == true) }
            onDispose { off() }
        }
    }
}
