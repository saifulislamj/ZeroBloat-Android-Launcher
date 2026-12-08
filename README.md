# ZeroBloat Android Launcher

An ultra-lightweight (**~77 KB APK**, **~10–18 MB RAM**), dark-mode Android Home Screen launcher by **SAIF**, designed specifically for low-RAM / Android Go phones (such as 2 GB RAM devices).

Built with **100% pure Android SDK Java** — zero third-party libraries, zero ads, and zero background services.

---

## Features

* **Ultra-Fast Dark Home Screen:** Compact 2-column grid with live Clock, Date, Battery %, and quick **+ Add**, **Apps**, and **Settings** buttons.
* **Customizable Tiles (No PC Needed):**
  * Tap **`+ Add`** (or long-press any app in **Apps**) to add it to your Home Screen. Apps already on Home are automatically hidden from the Add list.
  * **Long-press any Home tile** to **Move Up**, **Move Down**, **Remove from Home**, open **App Info**, or **Uninstall App**.
  * Automatically removes uninstalled apps from the Home Screen and re-aligns remaining tiles.
* **Built-In Instant SMS (`SmsActivity`):** Lightweight dark-mode SMS Inbox, conversation view, and `+ New` SMS sender using async batch contact lookup.
* **Built-In Folder Gallery (`GalleryActivity`):** Groups photos by folder (**All Photos**, **Camera**, **WhatsApp Images**, **Screenshots**, etc.) with fast cached thumbnails, fullscreen viewer, Share, and Delete.
* **Instant Flashlight Toggle:** 1-tap torch ON/OFF tile right on the Home Screen.

---

## Requirements & Permissions

* **Android 7.0+ (API 24+)**
* Permissions used:
  * `QUERY_ALL_PACKAGES` — list and launch installed apps
  * `CAMERA` / `FLASHLIGHT` — 1-tap flashlight toggle
  * `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` — built-in Gallery folder viewer & delete
  * `READ_SMS` / `SEND_SMS` / `READ_CONTACTS` — built-in instant SMS inbox & sender
  * `REQUEST_DELETE_PACKAGES` — uninstall apps directly from the launcher

---

## Build from Source

Requires **JDK** and **Android SDK Build-Tools** (`aapt2`, `d8`, `zipalign`, `apksigner`).

1. Edit the SDK/JDK paths at the top of `build_and_install.ps1` if needed.
2. Run:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\build_and_install.ps1
   ```
3. To set as the default Home Screen over ADB:
   ```bash
   adb shell cmd package set-home-activity com.saif.fastlauncher/.MainActivity
   ```
