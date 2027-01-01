package com.velord.ui.feature.demo.account.viewModel

import com.velord.core.resource.AppString
import com.velord.model.ToastConfig
import com.velord.model.ToastDuration
import com.velord.model.auth.GoogleSignInContext
import com.velord.model.auth.exception.MissingGoogleWebClientIdException
import com.velord.model.billing.PlaySubscriptionStatus
import com.velord.ui.sharedviewmodel.LocalizationVM
import com.velord.usecase.auth.GetAuthStateUC
import com.velord.usecase.auth.RefreshAuthSessionUC
import com.velord.usecase.auth.SignInWithGoogleUC
import com.velord.usecase.auth.SignOutFromGoogleUC
import com.velord.usecase.billing.GetPlaySubscriptionStatusUC
import com.velord.usecase.billing.OpenPlaySubscriptionManagementUC
import com.velord.usecase.event.ShowToastUC
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountDemoVM(
    private val getAuthStateUC: GetAuthStateUC,
    private val refreshAuthSessionUC: RefreshAuthSessionUC,
    private val signInWithGoogleUC: SignInWithGoogleUC,
    private val signOutFromGoogleUC: SignOutFromGoogleUC,
    private val getPlaySubscriptionStatusUC: GetPlaySubscriptionStatusUC,
    private val openPlaySubscriptionManagementUC: OpenPlaySubscriptionManagementUC,
    private val showToastUC: ShowToastUC,
) : LocalizationVM() {

    internal val uiStateFlow = MutableStateFlow(AccountDemoUiState.DEFAULT)
    private val actionFlow = MutableSharedFlow<AccountDemoUiAction>()
    private var playSubscriptionJob: Job? = null

    init {
        observe()
    }

    internal fun onAction(action: AccountDemoUiAction) {
        launch {
            actionFlow.subscriptionCount.first { it > 0 }
            actionFlow.emit(action)
        }
    }

    private fun onRefresh() {
        launchAuthAction { refreshAuthSessionUC() }
        if (playSubscriptionJob?.isActive == true) return

        playSubscriptionJob = launch {
            uiStateFlow.update { it.copy(playSubscriptionStatus = null) }
            var status = PlaySubscriptionStatus.Unavailable
            try {
                status = getPlaySubscriptionStatusUC()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = PlaySubscriptionStatus.Unavailable
            } finally {
                uiStateFlow.update { it.copy(playSubscriptionStatus = status) }
            }
        }
    }

    private fun onSignIn(context: GoogleSignInContext.Available) {
        if (uiStateFlow.value.authState.isGuest().not()) return

        launchAuthAction { signInWithGoogleUC(context) }
    }

    private fun onSignOut() {
        if (uiStateFlow.value.authState.isRegistered().not()) return

        launchAuthAction { signOutFromGoogleUC() }
    }

    private fun launchAuthAction(action: suspend () -> Unit) {
        if (uiStateFlow.value.isAccountBusy) return

        uiStateFlow.update { it.copy(isAccountBusy = true) }
        launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: MissingGoogleWebClientIdException) {
                val message = getString(AppString.account_google_client_id_missing)
                showToastUC(ToastConfig(message = message, duration = ToastDuration.Long))
            } catch (_: Exception) {
                val message = getString(AppString.account_auth_failed)
                showToastUC(ToastConfig(message = message, duration = ToastDuration.Long))
            } finally {
                uiStateFlow.update { it.copy(isAccountBusy = false) }
            }
        }
    }

    private fun onManageSubscription() {
        launch {
            val opened = try {
                openPlaySubscriptionManagementUC()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            uiStateFlow.update { it.copy(hasBillingActionFailed = opened.not()) }
        }
    }

    private fun observe() {
        launch {
            getAuthStateUC().collect { authState ->
                uiStateFlow.update {
                    it.copy(
                        authState = authState,
                        refreshLabel = if (authState.isFailed()) {
                            AppString.account_retry_auth
                        } else {
                            AppString.account_check_billing
                        },
                    )
                }
            }
        }
        launch {
            actionFlow.collect { action ->
                when (action) {
                    AccountDemoUiAction.Refresh -> onRefresh()
                    is AccountDemoUiAction.SignIn -> onSignIn(action.context)
                    AccountDemoUiAction.SignOut -> onSignOut()
                    AccountDemoUiAction.ManageSubscription -> onManageSubscription()
                    // The host app owns checkout.
                    else -> Unit
                }
            }
        }
    }
}
