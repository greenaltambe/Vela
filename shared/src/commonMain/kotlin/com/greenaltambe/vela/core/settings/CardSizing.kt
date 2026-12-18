package com.greenaltambe.vela.core.settings

/** How wide a video card is at least, in grids and rows of wide windows. [minDp] is the grid's smallest card; everything else scales by [minDp] / 280. */
enum class CardSize(val label: String, val minDp: Float) {
    SMALL("Small", 240f), MEDIUM("Medium", 280f), LARGE("Large", 340f), XLARGE("Extra large", 420f);

    val ratio: Float get() = minDp / MEDIUM.minDp
}

/** The whole interface's scale on desktop. */
enum class UiScale(val label: String, val factor: Float) {
    P90("90%", 0.9f), P100("100%", 1f), P115("115%", 1.15f), P130("130%", 1.3f), P150("150%", 1.5f)
}
