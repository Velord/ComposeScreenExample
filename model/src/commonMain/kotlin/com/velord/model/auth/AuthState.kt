package com.velord.model.auth

sealed interface AuthState {
    data object Initializing : AuthState
    data class Guest(val firebaseUserUid: GuestFirebaseUid) : AuthState
    data class Registered(val firebaseUserUid: RegisteredFirebaseUid) : AuthState
    data object Failed : AuthState

    fun isInitializing(): Boolean = this is Initializing
    fun isGuest(): Boolean = this is Guest
    fun isRegistered(): Boolean = this is Registered
    fun isFailed(): Boolean = this is Failed
}
