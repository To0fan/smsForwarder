# SMS Forwarder ToOfan 2.1.6

Android SMS forwarding application.

## Build with GitHub Actions

1. Upload this project to a GitHub repository.
2. Configure the repository secrets used by the signing workflow:
   - `ANDROID_KEYSTORE_BASE64`
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`
3. Push to the `main` branch or run the `Android APK Build` workflow manually.
4. The workflow downloads the Vazirmatn Regular font and its SIL Open Font License, builds the Release APK, signs it with the configured JKS keystore, and publishes the APK as an artifact and GitHub Release.

Keep using the same JKS keystore for future updates so that Android accepts them as updates to the installed app.

## Version

- Version name: `2.1.6`
- Version code: `7`
- Application ID: `com.smsforwarder.toofan`

## Persian font

The Persian interface uses Vazirmatn Regular. The font is distributed under the SIL Open Font License 1.1. The workflow downloads the font and license from the upstream project before building.


## Version 2.2.1

- Selecting a forwarding rule in Manage Rules loads its settings into the main screen.
- Edit and save the selected rule directly on the main screen.
- Add a new rule from the Manage Rules screen; long-press a rule to delete it.
- Persian UI uses Vazirmatn at a consistent 16sp size. The GitHub Actions workflow downloads the official Vazirmatn Regular TTF and its OFL license before building.
