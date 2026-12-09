# SMS Forwarder ToOfan

A minimal native Android application written in Kotlin. It forwards incoming SMS messages only when the sender number exactly matches the sender configured by the device owner.

## Features

- Configure one sender number and one destination number.
- Choose SIM 1 or SIM 2 for outgoing forwarded SMS.
- Enable or disable automatic forwarding.
- Runtime permission requests for `RECEIVE_SMS`, `SEND_SMS`, and `READ_PHONE_STATE`.
- Handles multipart SMS messages.
- Stores settings locally on the device.
- GitHub Actions workflow builds a debug APK.

## Requirements

- Android Studio with Android SDK Platform 35.
- JDK 17.
- Gradle 8.9.
- Android device with telephony/SMS capability. The app's minimum Android version is 8.0 (API 26); it is configured for Android 13 (API 33).

## Open in Android Studio

1. Extract the repository.
2. Open the `SMSForwarder` folder in Android Studio.
3. Allow Gradle sync to complete.
4. If Android Studio asks for a Gradle JDK, select JDK 17.
5. Connect an Android phone and install/run the app.

This repository intentionally does not include a Gradle Wrapper JAR. Android Studio can import the project and configure Gradle; the GitHub Actions workflow installs Gradle 8.9 directly.

## Build with GitHub Actions

1. Create a GitHub repository and upload the contents of this folder.
2. Push the files to the `main` branch.
3. Open the repository's **Actions** tab.
4. Run **Android APK Build**, or push a commit to `main`.
5. Open the completed workflow run and download the `SMSForwarder-debug` artifact.

The APK is a debug build intended for testing and direct installation. It is not a Play Store release build.

## How to use

1. Install the APK on the phone that owns/controls the receiving SIM.
2. Open SMS Forwarder.
3. Enter the sender number and destination number.
4. Use equivalent number formats for both the configured sender and the sender shown by the mobile network. The current comparison removes non-digits but does not convert local numbers to international format.
5. Grant both SMS permissions.
6. Enable forwarding and save the settings.
7. Send a test SMS from the configured sender number.

## Important notes

- Use only with the informed consent of the device/SIM owner and only for messages you are authorized to forward.
- Forwarding sends SMS through the phone's mobile operator and may incur charges.
- The app does not upload SMS content to a server. Settings are stored locally.
- Android may restrict SMS sending depending on device, carrier, SIM state, and system policy.
- A force-stopped app will not receive broadcasts until it is launched again.
- Select the outgoing SIM in the app settings. The app stores the selected subscription ID and explicitly sends through that subscription; it does not fall back to the default SIM if the selected SIM is unavailable.
- Exact sender-number comparison means `0912...` and `+98912...` will not match unless the incoming and configured formats are equivalent after removing punctuation.
- This project is intended for sideloading/testing. Google Play has additional restrictions for SMS permissions and distribution.

## Permissions

- `RECEIVE_SMS`: receive the system SMS broadcast.
- `SEND_SMS`: send the matching message to the configured destination.
- `READ_PHONE_STATE`: read the active SIM subscriptions so the user can select the outgoing SIM.

## Package details

- Application ID: `com.smsforwarder`
- Version: `1.0.0`
- Target SDK: 33
- Compile SDK: 35
