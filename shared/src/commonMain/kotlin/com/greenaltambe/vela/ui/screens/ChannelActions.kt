package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.player.HapticKind
import com.greenaltambe.vela.ui.player.rememberPlayerHaptics
import com.greenaltambe.vela.ui.theme.AppIcons

/** Subscribe, as the app's button: the main one before, the quiet one with a check once subscribed, with the haptic that tells which way it went. */
@Composable
fun ChannelSubscribeButton(subscribed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberPlayerHaptics()
    VelaButton(
        if (subscribed) "Subscribed" else "Subscribe", { haptics.perform(if (subscribed) HapticKind.TOGGLE_OFF else HapticKind.CONFIRM); onClick() }, modifier,
        if (subscribed) ButtonKind.SECONDARY else ButtonKind.PRIMARY, if (subscribed) AppIcons.check else null,
    )
}
