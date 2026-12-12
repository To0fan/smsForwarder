# SMS Forwarder ToOfan

Native Android SMS forwarding app written in Kotlin.

## Features

- Forward messages from one configured numeric or alphanumeric sender ID (for example, `BANK`) to a destination number.
- Choose the outgoing SIM subscription.
- Optionally prepend custom text to the original SMS.
- Persian is the default interface language; English can be selected in the app.
- Check/request SMS, phone-state, and Android 13+ notification permissions when the app opens.
- Keep a local forwarding log with date, time, sender, destination, and send result.
- Show a notification after the SMS send callback completes.
- Handles multipart SMS messages and avoids forwarding duplicate received messages.
- Supports Android 8.0 (API 26) and newer.

## Package and version

- Application ID: `com.smsforwarder.toofan`
- Version name: `2.0.0`
- Version code: `3`

## Build

- Android SDK Platform 35
- JDK 17
- Gradle 8.9
- Minimum Android version: 8.0 / API 26
- Target SDK: 33

Open the project folder in Android Studio or use the GitHub Actions workflow.

## GitHub Actions signing secrets

The release workflow expects these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Keep the keystore file and passwords backed up securely. Never commit the keystore or passwords to the repository. The workflow signs one APK and publishes it as `SMS Forwarder ToOfan 2.0.0.apk`.

## Permissions

- `RECEIVE_SMS`: receive incoming SMS broadcasts.
- `SEND_SMS`: send matching messages to the configured destination.
- `READ_PHONE_STATE`: read active SIM subscriptions for outgoing SIM selection.
- `POST_NOTIFICATIONS`: show forwarding notifications on Android 13 and newer.

If notification permission is denied on Android 13+, forwarding logs are still stored, but notifications are not shown.

## Logging semantics

The app records the sender, destination, time, and the result of the Android SMS send callback. A successful callback means the message was accepted by the carrier/network for sending; it does not prove that the recipient's handset received or read it. SMS message contents are not stored in the forwarding log.

The log is stored locally on the device and is limited to the most recent 300 records.

## Privacy and use

Use only on a phone/SIM you control or with the informed consent of its owner. Forwarding SMS may incur carrier charges. The app does not upload SMS content or logs to a server.

A force-stopped app will not receive SMS broadcasts until it is launched again. Android and device manufacturers may also impose battery/background restrictions.
