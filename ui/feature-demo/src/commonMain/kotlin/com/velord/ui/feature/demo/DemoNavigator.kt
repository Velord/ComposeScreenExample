package com.velord.ui.feature.demo

enum class DemoNavigationEvent {
    Shape,
    Modifier,
    FlowSummator,
    Morph,
    Horizon,
    HintPhoneNumber,
    Movie,
    Dialog,
    Account,
}

interface DemoNavigator {
    fun goTo(dest: DemoNavigationEvent)
    fun goBack()
}
