<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/synqt-logo-negative.svg">
    <img alt="Synqt" src="docs/images/synqt-logo-positive.svg" width="160">
  </picture>
</p>

# Synqt Android SDK (core)

The Synqt payins API for Android apps: the request and response models, the client and the errors, with no UI. Use it on its own to build your own checkout screens, or with [synqt-android-ui](https://github.com/synqt-pay/synqt-android-ui), the Synqt-branded payment sheet, which depends on this package.

It covers Synqt API version 2 (spec 2.84). CARD is not in this package: it comes from a separate card add-on, available to PCI DSS compliant merchants on request from Synqt.

## How the packages fit together

The Synqt Android SDK is three packages, so an app includes only what it uses.

| Package | What it holds | Needs | Use it when |
|---|---|---|---|
| **synqt-android-core** (this package) | The API models and client, and nothing else. No UI. The only package that talks to Synqt. | Nothing from Synqt but the API. | You build your own checkout screens, or you only call Synqt from code, such as a service or a background job. |
| [synqt-android-ui](https://github.com/synqt-pay/synqt-android-ui) | The payment sheet, its forms, strings, colours and fonts, and the hosted Payment Web App view. | Core | You want Synqt to draw the payment sheet. This covers every payment method except CARD. |
| [synqt-android-card](https://github.com/synqt-pay/synqt-android-card) | The card fields only: they draw, check and encrypt the card details. | UI (and so Core) | You are PCI DSS compliant, Synqt has enabled CARD for your merchant account, and you want the sheet to take card payments. |

**Core** is the only package that makes calls to Synqt, so any app that creates payins or reads their status needs it. It works on its own, with no UI and no card code.

**UI** holds only the payment sheet and requires Core. Gradle installs Core with it, so you add only `synqt-android-ui`.

**Card** holds only the card fields and requires UI, and so Core. The UI package keeps the header, order summary, Pay button, errors and next steps; Card draws, checks and encrypts the card details and hands them back encrypted. Gradle installs UI and Core with it. Use the same release of all three. Card is available on request from Synqt to PCI DSS compliant merchants. An app without it contains no card code, and neither Core nor UI ever sees a card number.

### Which package do I need?

| You want to | Add | You get |
|---|---|---|
| Call Synqt from your own code: your own checkout screens, or a service or job with no screen | `synqt-android-core` only | The models and the API client. No UI and no card code. |
| Let Synqt draw the payment sheet for your payers | `synqt-android-ui` (Gradle brings Core with it) | The payment sheet and the Payment Web App view, for every payment method except CARD. |
| Take card payments in the payment sheet | `synqt-android-ui` and `synqt-android-card` (Gradle brings UI and Core with it) | The sheet, plus the card fields. Card is for PCI DSS compliant merchants, on request from Synqt. |

There are three stacks: Core alone, Core with UI, and Core with UI and Card. Every stack includes Core, because only Core talks to Synqt. UI and Card hold only their own part and always need the package below them, so UI cannot be used without Core, and Card cannot be used without UI. There is no card-only setup, and no card package without the sheet. You can start with Core alone and add UI, then Card, later without changing your Core calls. Always use the same release of every package you add.

## Requirements

- Android 7.0 (API 24) or later.
- Kotlin with coroutines. Every network call is a `suspend` function.
- A backend of your own that mints a Synqt token for each order. The app never holds the merchant's private key or secret key. See the payment sheet's README for the token and its operations.

No dependencies beyond kotlinx-coroutines.

## Install

The core is on Maven Central as `com.synqt:synqt-android-core`. No token or extra repository is needed:

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("com.synqt:synqt-android-core:0.1.0")
}
```

Apps that show the payment sheet need `com.synqt:synqt-android-ui` instead, which brings this package with it.

Below 1.0, a minor release (0.2.0) may break the API, so pin the minor version on purpose.

## Making a payin

```kotlin
val payin = Synqt(Synqt.Environment.SANDBOX).payin(
    token = response.token,                 // from your backend, one per order, locked to the amount
    payinId = response.payinId,
    money = Money(BigDecimal("1250.00"), "ZAR"),
    returnUrl = "https://shop.example.com/payment/return",  // https only
    callbackUrl = "https://shop.example.com/synqt/callback",
)

// Ask Synqt what this merchant can take for this amount.
val options = payin.availablePaymentOptions()

// Create the payin with a payment method you collected yourself. Check the details
// before you send them: each method's type checks its own fields when it is built.
val result = payin.create(paymentMethod)
when (result) {
    is CreatePayinResult.Redirect -> { /* open result.url, or POST result.formData to it */ }
    is CreatePayinResult.Instructions -> showNextStep(result.nextStep) // QR code, app link, account, reference, expiry
}
```

`payin()` makes no network call. Use `SANDBOX` while testing and `LIVE` for real payments.

## Status

`payin.status()` returns a `PayinStatus` for display. Fulfil orders only from your backend's own `GET /payins/{id}` check, never from the app or from this call.

```kotlin
val status = payin.status()
if (status.status.isFinal) stopPolling()
```

## Errors

Synqt refusals throw `SynqtException`, with `httpCode` and `errors`, a list of `SynqtError(code, field, description)`. `field` names the input the error is about. The raw response is not kept: Synqt echoes what the payer typed in it, so keep it out of logs. Network failures throw `IOException`.

A payin ID can be used once. Creating again with the same ID is a safe retry and returns the existing payin, but only for the same payment method; otherwise it throws `SynqtException` with HTTP 409.

## Other calls

- `payin.setExternalReference(reference)`: the payer's bank or UTR reference, for methods that need it. The token must allow it.
- `payin.paymentAppUrl(merchantCode, extra)`: the link to Synqt's hosted Payment Web App. `openPaymentApp(context, merchantCode)` opens it in the browser.
- `synqt.paymentOperators(token)`: every bank and provider Synqt knows. The token must allow `GET /payment-operators`.

## Compatibility

Payment methods this SDK version does not know are still returned as `PaymentMethodResponse.Unknown`, and statuses this version doesn't know are `PayinStatus.Status.UNKNOWN`. Treat both like a payment still in progress.

## Security and compliance

- Only your backend's own status check proves a payment.
- Payment details include personal information covered by POPIA. Don't log requests, responses or `SynqtError` descriptions alongside customer data.

## Licence

Apache License 2.0: see `LICENSE` and `NOTICE`. The package includes no third-party code or assets; see `THIRD_PARTY_NOTICES.md`.
