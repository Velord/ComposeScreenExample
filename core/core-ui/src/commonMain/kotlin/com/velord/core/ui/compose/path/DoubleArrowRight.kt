package com.velord.core.ui.compose.path

import androidx.compose.ui.graphics.vector.PathBuilder

private const val SHAFT_START = 2.5f
private const val FIRST_BASE = 7.5f
private const val FIRST_TIP = 11.5f
private const val SECOND_BASE = 13f
private const val SECOND_TIP = 17f
private const val TOP = 6f
private const val CENTER = 10f
private const val BOTTOM = 14f

fun PathBuilder.doubleArrowRightPath() {
    moveTo(SHAFT_START, CENTER)
    lineTo(FIRST_TIP, CENTER)
    moveTo(FIRST_BASE, TOP)
    lineTo(FIRST_TIP, CENTER)
    lineTo(FIRST_BASE, BOTTOM)
    moveTo(SECOND_BASE, TOP)
    lineTo(SECOND_TIP, CENTER)
    lineTo(SECOND_BASE, BOTTOM)
}
