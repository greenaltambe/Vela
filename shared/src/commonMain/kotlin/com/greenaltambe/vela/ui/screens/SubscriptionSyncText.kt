package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.auth.SyncResult

/** What a read of the account's subscriptions did, in the viewer's words. */
internal fun SyncResult.summary(): String {
    failure?.let { return "Sync failed: $it" }
    val added = "Added $added new channel${if (added == 1) "" else "s"}; $alreadyHad already here."
    return listOfNotNull(added, if (removed > 0) "Removed $removed no longer followed on YouTube." else null, note).joinToString(" ")
}
