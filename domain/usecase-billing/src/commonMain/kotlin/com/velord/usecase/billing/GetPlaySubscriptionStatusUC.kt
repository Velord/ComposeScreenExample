package com.velord.usecase.billing

import com.velord.model.billing.PlaySubscriptionStatus

fun interface GetPlaySubscriptionStatusUC : suspend () -> PlaySubscriptionStatus
