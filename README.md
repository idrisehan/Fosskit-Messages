<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="Fosskit Messages Logo" width="110" />

# Fosskit Messages

**A minimalist, pure-black OLED offline open-source SMS app for Android.**

[![License](https://img.shields.io/badge/License-GPL--3.0-black.svg?style=flat-square)](LICENSE)
[![Release](https://img.shields.io/github/v/release/idrisehan/Fosskit-Messages?color=black&style=flat-square)](https://github.com/idrisehan/Fosskit-Messages/releases)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-black.svg?style=flat-square)](https://github.com/idrisehan/Fosskit-Messages/releases)

</div>

---

## Overview

**Fosskit Messages** is an ad-free, open-source Android SMS app crafted for speed, clarity, and privacy on AMOLED/OLED displays. Built with **Kotlin**, **Jetpack Compose**, and **Material 3**, it pairs a zero-clutter monochrome interface with Dual-SIM messaging, smart OTP notifications, multi-select inbox management, and local JSON backup—operating completely offline without telemetry or internet permissions.

---

## Features

- **Pure-Black OLED Interface:** True `#000000` OLED default, Dark (`#1E1E1E`), and Light themes with 6 custom accent color palettes.
- **Clean Inbox Management:** Instant search, unread badges, multi-select mode, Select All, Mark All as Read, pin, archive, and bulk delete.
- **Full Default SMS App:** Handles incoming and outgoing SMS, `sms:`/`smsto:` deep links, and quick-reply from incoming calls (`RESPOND_VIA_MESSAGE`).
- **Smart Notifications:** Custom incoming SMS notifications with **Mark as Read**, **Inline Reply**, and a one-tap **Copy OTP** button.
- **Dual-SIM Support:** Built-in SIM switcher pill in the message composer for Dual-SIM devices.
- **Local Backup & Restore:** Export and import your SMS history locally as JSON.
- **Fosskit Suite Integration:** Seamlessly opens **Fosskit Contacts** and **Fosskit Phone**.
- **Offline & Private:** Zero ads, zero analytics, and zero internet permissions—your messages stay strictly on your device.

---

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="100%" alt="Fosskit Messages Showcase" />
</p>

---

## Download & Installation

### GitHub Releases (Direct APK)
Download the latest release APK (`v1.0.0`) directly from the [**Releases**](https://github.com/idrisehan/Fosskit-Messages/releases/latest) page.

### F-Droid
Official F-Droid inclusion is currently in review ([`rfp#5139`](https://gitlab.com/fdroid/rfp/-/work_items/5139)).

---

## Tech Stack

- **Language:** Kotlin
- **UI Toolkit:** Jetpack Compose (Material 3)
- **Messaging Engine:** Android Telephony APIs (`SmsManager`, `RoleManager`, `BroadcastReceiver`)
- **Data & Storage:** Jetpack DataStore, `ContentProvider` & `ContentObserver`

---

## Building from Source

```bash
git clone [https://github.com/idrisehan/Fosskit-Messages.git](https://github.com/idrisehan/Fosskit-Messages.git)
cd Fosskit-Messages
./gradlew assembleRelease
