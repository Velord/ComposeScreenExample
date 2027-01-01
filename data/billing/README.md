# Google Play Billing

`:data:billing` reports what Google Play finds for one subscription product on Android.
The check works for guests too. Switching [Firebase users](../auth/README.md) can leave
the Play result unchanged.

If Alice buys a subscription and Bob signs in to the app on that device, Play can
still report `Found`. **The result alone cannot tell you whether Bob has access.**

## Android setup

Set `play.productId` in the root `local.properties` to the subscription product ID
configured for the installed app's package in Play Console. Supply the base plan ID
separately at checkout. Rebuild after changing the property.

The [Account & Billing demo](../../ui/feature-demo-account) checks status on resume.
It can open Play's subscription list. The host app supplies its own checkout action.

## Reading subscription status

Call `GetPlaySubscriptionStatusUC` through the [billing use cases](../../domain/usecase-billing).
The first matching row wins.

| Status | Meaning |
| --- | --- |
| `Unavailable` | The product ID is blank, the query failed or timed out, or the platform lacks Play Billing. |
| `Found` | Play returned a matching purchase in the `PURCHASED` state. |
| `Pending` | Play returned a matching pending purchase and no completed purchase. |
| `None` | The query succeeded with no matching purchased or pending subscription. |

`OpenPlaySubscriptionManagementUC` returns `true` when the Play subscriptions page
opens. The user manages cancellation there. Refresh status when the user returns.

## Checkout and recovery

[BillingGateway](../gateway/src/commonMain/kotlin/com/velord/data/gateway/billing/BillingGateway.kt)
delegates to [PlayBillingDataSource](src/commonMain/kotlin/com/velord/data/billing/PlayBillingDataSource.kt).
The host app owns purchase verification, acknowledgment and access decisions.

1. Call `launchSubscriptionCheckout` with a live activity in `PlayCheckoutContext`
   and a [PlayCheckout](../../model/src/commonMain/kotlin/com/velord/model/billing/PlayCheckout.kt).
   The product must match `play.productId`. Android selects the requested base plan
   without an offer and passes `accountTag` as the obfuscated account ID.
2. **Never grant access from the checkout Boolean.** The
   [Android implementation](src/androidMain/kotlin/com/velord/data/billing/platform/AndroidPlayBillingDataSource.kt)
   returns `true` for both `OK` and `USER_CANCELED`. Launch failures and timeouts return `false`.

### Recovering purchases

Inside `:data:gateway`, collect `getSubscriptionTokenRosterFlow` before checkout to
receive Play updates. Send a refresh event after collection starts to query existing
purchases, including those completed while the app was closed.

Each result contains distinct tokens for matching purchased **and pending** items.
Verify the purchase state and account ownership before granting access.
A successful refresh can emit an empty roster. A failed query emits nothing.
An empty product ID disables the token flow.

## Desktop

Desktop reports `Unavailable`, returns `false` for checkout and management, and emits
no purchase tokens.
