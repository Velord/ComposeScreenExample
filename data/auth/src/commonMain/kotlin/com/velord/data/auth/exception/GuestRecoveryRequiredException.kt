package com.velord.data.auth.exception

class GuestRecoveryRequiredException : IllegalStateException(
    "The original guest is unavailable. Account recovery is required.",
)
