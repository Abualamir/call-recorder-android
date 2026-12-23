# 🎙️ Call Recorder for Android (مسجل المكالمات)

> **Language / اللغة:** [🇸🇦 الشرح باللغة العربية (Arabic Guide)](README.md) &nbsp;|&nbsp; 🇬🇧 English (You are here)

An open-source Android call recording application built with **Kotlin, Jetpack Compose, and Material 3**. It records outgoing and incoming phone calls **automatically and silently without playing any voice announcement or beep to the other caller**, and automatically saves the **caller/recipient name, phone number, call direction, and exact call date & time** in both the app UI and the `.m4a` filename.

[![Download APK v1.1.0](https://img.shields.io/badge/Download_APK-CallRecorder--v1.1.0.apk-0F766E?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Abualamir/call-recorder-android/raw/main/releases/CallRecorder-v1.1.0.apk)

---

## ✨ Key Features

* **Silent Automatic Call Recording:** Automatically starts recording when outgoing or incoming calls connect, with zero announcement or alert to the call recipient and a silent background notification.
* **Complete Call Metadata Saved Automatically:**
  * Contact display name (resolved from Contacts and Call Log).
  * Dialed or incoming phone number.
  * Call direction badge (Outgoing / Incoming / Manual).
  * Exact date & time (to the second), duration, and file size.
  * Descriptive `.m4a` filenames containing call type, contact name, phone number, and timestamp.
* **Built-in Audio Player:** Interactive seek bar, `-10s` / `+10s` skip buttons, variable playback speed (`1x` to `2x`), and direct sharing (audio file + call metadata summary).
* **Search & Organization:** Instant search by name, number, or notes; category filters (All / Incoming / Outgoing / Manual / Favorites); custom notes and renaming; optional automatic retention cleanup (favorites are always protected).
* **Android 8–15 Compatible:** Includes a privacy-preserving `AccessibilityService` helper (`canRetrieveWindowContent="false"`) and `TelephonyCallback` integration for reliable background recording on Android 10–15, plus smart audio source fallback (`VOICE_RECOGNITION` → `VOICE_COMMUNICATION` → `MIC`).
* **100% Local & Private:** All recordings stay exclusively on your device—no cloud servers, no tracking, no ads.

---

## 📲 Illustrated Installation & Permissions Guide

### Step 1: Download & Install the APK

1. Download [**`CallRecorder-v1.1.0.apk`**](https://github.com/Abualamir/call-recorder-android/raw/main/releases/CallRecorder-v1.1.0.apk) directly onto your Android device (or via the [**Releases**](https://github.com/Abualamir/call-recorder-android/releases/latest) page).
2. Tap the downloaded file. If Android prompts *Install unknown apps*, tap **Settings** and toggle ON **Allow from this source**.
3. Tap **Install**, then **Open**.

![Step 1: Download and Install APK](docs/images/en/step1_install_en.png)

---

### Step 2: Approve Required Permissions

When you open the app for the first time, use the **Quick Setup Checklist** at the top of the home screen:

1. Tap **Grant Permissions** (منح الصلاحيات).
2. Tap **Allow** on all five system dialogs:
   * **Microphone (Record Audio):** Captures call audio.
   * **Phone Calls:** Automatically detects when a call begins and ends.
   * **Call Logs (Essential):** Saves the dialed/caller phone number and exact call timestamp.
   * **Contacts:** Displays the saved contact name alongside the phone number.
   * **Notifications:** Required by Android for the silent foreground recording service.

![Step 2: Approve Required Permissions](docs/images/en/step2_permissions_en.png)

---

### Step 3: Allow Restricted Settings (Android 13 / 14 / 15)

> This is a **one-time step** required by Android 13+ for apps installed via APK outside Google Play before enabling an Accessibility helper.

1. If Android shows a **Restricted setting** dialog when attempting to enable the Accessibility helper in Step 4, tap **OK**.
2. Open **Settings (⚙️)** inside the app → tap **System App Settings** (or long-press the app icon → **App info**).
3. Tap the **3-dot menu (⋮)** in the top corner → select **Allow restricted settings** → confirm with your PIN or fingerprint.

![Step 3: Allow Restricted Settings](docs/images/en/step3_restricted_settings_en.png)

---

### Step 4: Enable «Call Recorder Helper» (Accessibility)

This step ensures reliable silent auto-recording and clear call audio capture on Android 10–15:

1. Inside the app, tap **Enable** next to **Call Recorder Helper (Accessibility)** (or open Phone Settings → **Accessibility** → **Installed apps**).
2. Select **Call Recorder Helper** (`مساعد تسجيل المكالمات`).
3. Toggle ON **Use Call Recorder Helper** and tap **Allow**.

![Step 4: Enable Call Recorder Helper](docs/images/en/step4_accessibility_en.png)

---

### Step 5: Exempt from Battery Optimization

To prevent Android or OEM battery managers from stopping automatic recording in the background:

1. Inside the app, tap **Allow** next to **Battery Optimization Exemption**.
2. Confirm **Allow** in the system dialog (on Samsung/Xiaomi/Oppo devices, you can also verify Battery is set to **Unrestricted** in App Info).
3. You're all set! All outgoing and incoming calls will now be recorded **automatically and silently**, with the contact name, phone number, and exact date/time saved automatically.

![Step 5: Battery Exemption and Automatic Recording](docs/images/en/step5_battery_and_app_en.png)

---

## ⚙️ Audio Quality Tips

* By default, the app uses **Smart Auto** audio source selection (`VOICE_RECOGNITION` → `VOICE_COMMUNICATION` → `MIC`).
* If the remote caller's voice sounds quiet on your specific phone model, open **Settings (⚙️)** inside the app and try:
  * Switching the audio source (`VOICE_COMMUNICATION` or `VOICE_CALL`).
  * Enabling **Auto Speakerphone** during calls.

---

## 🛠️ Building from Source

* **Requirements:** Android Studio / JDK 17+ / Android SDK 35 / Gradle 8.8+

```bash
git clone https://github.com/Abualamir/call-recorder-android.git
cd call-recorder-android
gradle testDebugUnitTest assembleDebug
```

The built APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## ⚖️ Legal & Privacy Notice

Call recording laws vary by jurisdiction. You are solely responsible for complying with all applicable local laws and regulations in your country or region. All audio files are stored locally on your device.
