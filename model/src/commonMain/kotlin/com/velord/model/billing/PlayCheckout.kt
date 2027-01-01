package com.velord.model.billing

import kotlinx.serialization.Serializable

@Serializable
data class PlayCheckout(
    val product: String,
    val basePlan: String,
    val accountTag: String,
)
