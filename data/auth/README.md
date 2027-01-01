# Firebase Auth

`:data:auth` keeps a guest session available while the user signs in with Google.
Signing out returns the user to the same guest UID as long as that session remains valid.

## Android setup

1. Register the build variant's application ID in Firebase and supply the matching
   `app/android/google-services.json`. Enable Anonymous and Google sign-in.
2. Set `firebase.googleWebClientId` in the root `local.properties` to the OAuth **web**
   client ID. A Gradle property with the same name takes precedence.
3. Configure App Check for the build. `DevelopDebug` uses the debug provider.
   Other builds use Play Integrity.

With an empty web client ID, guest access still works. An explicit Google sign-in attempt
raises `MissingGoogleWebClientIdException` before the account picker opens.

## Session flow

[AuthGateway](../gateway/src/commonMain/kotlin/com/velord/data/gateway/auth/AuthGateway.kt)
coordinates two Firebase Auth instances in the same Firebase project. The default
`FirebaseApp` holds the guest. A second instance named `registered-auth` holds the
Google user. Firebase persists each session independently.

| Action | What the app observes |
| --- | --- |
| Refresh | Restore or create the guest, validate its Firebase ID token, then check any restored registered session. |
| Sign in | Open the Google picker from a live Android activity. Exchange the Google ID token for a registered Firebase session. |
| Dismiss the picker | Keep the current guest and its UID. |
| Sign out | Clear the registered session and return to the existing guest. |

If the registered token requires a new sign-in, the gateway returns to the guest.
If Firebase reports an invalid guest, the gateway replaces that guest and retries once.
A network error alone leaves the guest intact. Refresh never opens the Google picker.

## Integration

[AuthModule](src/commonMain/kotlin/com/velord/data/auth/DI.kt) supplies the platform
implementations to the [gateway module](../gateway/src/commonMain/kotlin/com/velord/data/gateway/DI.kt).
Use the [auth use cases](../../domain/usecase-auth) from the feature layer.
Collect the flow from `GetAuthStateUC` for `Initializing`, `Guest`, `Registered` or `Failed`.
Call `RefreshAuthSessionUC` when the screen resumes. Run `SignInWithGoogleUC` with
`GoogleSignInContext.Available` on user request and `SignOutFromGoogleUC` on sign-out.

- [GoogleSignInDataSource](src/commonMain/kotlin/com/velord/data/auth/GoogleSignInDataSource.kt)
  obtains the Google credential through Android Credential Manager.
- [FirebaseAuthDataSource](src/commonMain/kotlin/com/velord/data/auth/FirebaseAuthDataSource.kt)
  manages Firebase sessions and provides Firebase ID tokens and App Check tokens.

`GuestFirebaseUid` and `RegisteredFirebaseUid` identify users. The corresponding
`GuestFirebaseIdToken` and `RegisteredFirebaseIdToken` authenticate requests.
The Google ID token is used only for the Firebase sign-in exchange.

Desktop binds unavailable implementations for both providers. The demo shows the
platform limitation. [Google Play Billing](../billing/README.md) runs independently
of the selected Firebase user.
