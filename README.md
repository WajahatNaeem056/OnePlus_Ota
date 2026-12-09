# OnePlus Updater

A native Android app (Kotlin + Jetpack Compose) that finds, downloads and unpacks full OTA firmware for OnePlus phones, straight from OnePlus update servers. It also includes **Flasher Builder**, which builds a flashable package from a full OTA directly on your phone.

The UI uses a flat **Metro** design language: solid tiles, one strong accent colour, hairline borders and big Outfit typography.

Maintained by [abdul-hubbali](https://github.com/abdul-hubbali). Based on the original OnePlus Updater by [WajahatNaeem056](https://github.com/WajahatNaeem056).

## Download

Get the latest APK from the [Releases](../../releases) page.

Every push to `main` also builds an APK on GitHub Actions: open the **Actions** tab, pick the latest run and download its artifact.

## What it does

1. Finds the latest full OTA for your phone, or any other OnePlus model, and shows version, changelog, file name and MD5.
2. Downloads it in the background with pause/resume. It never restarts from zero after an error.
3. Extracts single partitions (`boot`, `init_boot`, `vendor_boot` ...) from an OTA zip without downloading the whole file.
4. Builds a flasher package on the phone with **Flasher Builder** (see below), with optional replacement of images from another ROM.

Useful when you want the OTA zip for a local install, or just a `boot.img` for patching, without pulling the full package every time.

## Features

- **Latest full OTA lookup** with a fresh link on every check, so links are never stale.
- **Multiple sources**, tried in order: OnePlus servers directly, then Oxygen Updater. China devices use the OnePlus China server only.
- **Regions**: Global, EU, India and China.
- **Region guard**: a package is shown only if its own metadata matches your device and region. If it carries no readable model, it is marked unverified, not guessed.
- **Resumable background download** as a foreground service, with a `.part` file kept on errors, MD5 verification, and Save to Downloads for the system updater's local-install picker.
- **Partition extraction** from a link (only the needed parts are fetched using HTTP Range) or from a local OTA `.zip`, with search and multi-select. Output goes to `Downloads/OnePlus Updater/<OTA name>/`.
- **ARB check**: reads the anti-rollback index from the OTA's `xbl_config`.
- **Flasher Builder**: builds a flasher package on the phone from a full OTA (link or local ZIP). See the section below.
- **OnePlus-only**: the app works only on OnePlus devices.
- **Background check**: looks for a new OTA every 6 hours and notifies you. On by default.
- **Settings**: theme, Metro/AMOLED appearance and the background check toggle. On open the app checks for a new app release and shows a popup. The OTA lookup on the Update tab runs only when you press Check for update.

### Tabs

| Tab | Purpose |
|---|---|
| My Phone | Detects your device and region, checks for the latest full OTA. Changelog, download link (copy), Download / Pause / Resume / Cancel. |
| Devices | Flat per-region device list with search, to fetch OTA for other OnePlus devices. |
| Extract | Partition extraction from a link or a local zip. |
| Flasher | Flasher Builder: Build page (package settings, storage, start build) and Log page. |
| Settings | Theme, background check, app update. |

## Flasher Builder

Flasher Builder turns a full OTA into a flasher package, fully on the phone. The build backend is the [Flasher_Builder](https://github.com/koaaN/Flasher_Builder) Python code, which runs inside the app through Chaquopy (Python 3.12). It is not modified; `android_entry.py` only adapts it to Android.

**Requirements:** an arm64 device (the native tools are arm64 only) and an APK built with the tools (the CI APKs already include them).

### How to use

1. Open the **Flasher** tab.
2. Pick the device. **Detect My Device** reads the phone's marketing name and matches it to the catalog, and it never guesses: if the name does not match exactly, you pick the device from the list.
3. Choose the **Flasher type** and **Region**. Only combinations that exist for that device are offered.
4. Give the OTA as a **Link** (full OTA ZIP link) or a **File** from the device. For devices that need it (for example the Ace 6 COS), a BASE OTA ZIP is asked for too.
5. For some builds the app asks whether to pack the vulnerable ABL (16.0.6). Choose Yes or No; the build will not start without an answer.
6. Press **Start build**. Progress is shown in 5 steps: preparing bloat files, downloading or preparing the OTA, preparing flasher files, extracting images, packaging with SHA-256. Tap a step to see its log lines.
7. When it is done, use **Save to Downloads**. The ZIP and its `.sha256` file are copied to `Download/OnePlus Updater/Flasher/`.

### Flasher types

`Super Flasher`, `Regional Flasher`, `SuperHybrid Flasher` and `RegionalHybrid Flasher`. The list of devices, types and regions comes from `app/src/main/assets/catalog.json`, which is generated from the Flasher_Builder `build_tools.yml` tables (17 devices, 86 valid combinations).

### Change image (advanced)

Turn on **Change image** to replace images in the package with images from another ROM.

- Paste an OTA link and press **Scan images**. Only the OTA manifest is downloaded. Select the images you want and press **Extract selected**; only those partitions are downloaded (HTTP Range).
- Or use **Choose image from device**. The file name must be the partition name, for example `odm.img`.
- `vbmeta`, `vbmeta_system`, `vbmeta_vendor` and `super` cannot be replaced, because the builder generates them and replacing them breaks AVB verification. Filesystem images are checked (sparse, erofs or ext4) before the build starts.
- Use only images that are compatible with your device. Wrong images can brick it.

### Storage and running a build

- A build needs about **4x the OTA size** in free space (an 8 GB OTA needs about 32 GB). The app warns when space is low.
- Build files live in the app's internal storage. The bloat cache is kept on purpose so it is not downloaded again for every build. **Clear Workspace** removes everything, including finished builds, so save them to Downloads first.
- Builds can take 10 to 40 minutes. Keep the phone charging and the app open (or its notification showing). A notification tells you when the build is complete or failed.
- You can cancel a running build. Turn on the log (Log page, with Copy and Clear log) if a build fails.
- **Check native tools** (Diagnostics) runs `otaripper` and `lpmake` once and shows their output, to confirm they work on your device.

## How it works

- **Lookup:** requests use the same encrypted v2 protocol as the official updater (AES-256-CTR body, key wrapped with the server's RSA public key).
- **Download:** resume uses HTTP Range with `If-Range` and `Accept-Encoding: identity`, so a changed file is detected instead of corrupting the download.
- **Flasher Builder:** the Python backend runs in-process through Chaquopy. Helper processes, `aria2c` and `curl` do not exist on Android, so `android_entry.py` runs the helpers in-process and downloads with resumable, cancellable `urllib`. `otaripper` and `lpmake` are arm64 binaries shipped as `lib*.so` in `jniLibs`, because Android 10+ only allows running executables from the native library directory. Log lines are sent from Python to Kotlin and grouped by build step.
- **Extraction:** reads the zip's central directory and the `payload.bin` manifest with Range requests, then fetches only the selected partitions. Runs as a background job with saved progress.

## Project structure

```
app/src/main/java/com/oneplus13rgroup/oneplusupdater/
  background/ periodic OTA check and notification
  data/       OTA sources, request crypto, link resolver, region guard, device catalog
  device/     reads the phone's model, product name and region
  download/   resumable downloader and foreground service
  extract/    remote zip and payload parsing, partition extraction, ARB check
  flasher/    Flasher Builder: build service, build engine (LocalEngine), device detection,
              catalog, OTA/image inbox, export to Downloads, native tool probe, Compose screens
  ui/         Compose screens and view models
app/src/main/python/    android_entry.py, the Chaquopy entry point for the Flasher_Builder backend
app/src/main/assets/    oneplus_devices.json (device list), catalog.json (Flasher Builder catalog)
devices/      device catalog (oneplus.json)
tools/        validate_catalog.py, check_new_devices.py, fetch_arm64_tools.sh, bundle_repo.py
.github/      CI workflows: signed test APK on every push, manual signed release
```

## Build

CI builds automatically (see Download). Local build needs JDK 17, Gradle 8.13 and Python 3.12 (Chaquopy needs a matching build Python).

Flasher Builder needs two things that are not stored in git (both are in `.gitignore`). CI runs these steps itself; for a local build run them first:

```
bash tools/fetch_arm64_tools.sh   # otaripper + lpmake (arm64), SHA-256 checked, into jniLibs
python3 tools/bundle_repo.py      # packs the needed part of Flasher_Builder into assets/repo.tar.xz
gradle assembleDebug
```

Without them Flasher Builder cannot run; the app reports the missing tools instead of building.

To publish a release, bump `versionName` / `versionCode` in `app/build.gradle.kts`, push, then open the **Actions** tab, pick **Release APK** and press **Run workflow**.

The workflow builds a signed APK and publishes it as a GitHub Release `v<version>`. It needs the repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`, and fails if that version is already released.

## Device list

`devices/oneplus.json` is the device and region catalog. A copy is bundled at `app/src/main/assets/oneplus_devices.json`, and both files must be identical. CI checks them:

```
python3 tools/validate_catalog.py
```

`tools/check_new_devices.py` lists OnePlus models that exist in the online catalog but not in `devices/oneplus.json`. It only reports; a person adds the market name and region.

## Credits

- **OnePlus Updater** app original design, code and maintenance: [WajahatNaeem056](https://github.com/WajahatNaeem056).
- **Metro redesign and fork maintenance**: [abdul-hubbali](https://github.com/abdul-hubbali).
- [Flasher_Builder](https://github.com/koaaN/Flasher_Builder) by koaaN: the build backend and device tables.
- [FlasherBuilderAndroid](https://github.com/Senan521/FlasherBuilderAndroid) by Senan521: the Android version of Flasher Builder, which the Flasher tab in this app is built from.
- [otaripper](https://github.com/syedinsaf/otaripper) by syedinsaf: OTA payload extraction.
- `lpmake` (arm64) from [MIO-KITCHEN-SOURCE](https://github.com/ColdWindScholar/MIO-KITCHEN-SOURCE).
- **Outfit** font by Rodrigo Fuenzalida, SIL Open Font License (bundled for the Metro UI).
- Accent color palette values adapted from [DiscoLauncher](https://github.com/cherryhoax/DiscoLauncher) by @cherryhoax (MIT).
- Liquid Glass style uses concepts/library reference from [Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android) by QWEA0 (MIT).
- Chaquopy: Python on Android.

Their licenses are bundled in the APK where required.

## Rules for changes

- Keep the `.part` file on download errors.
- Keep `Accept-Encoding: identity` and `If-Range` on resume.
- Keep the source order: OnePlus direct, then Oxygen Updater.
- Keep the OnePlus-only gate.
- Ask a device only on its own region's server.
- Keep the SHA-256 check in `fetch_arm64_tools.sh` when updating `otaripper` or `lpmake`.
- Keep Flasher Builder arm64-only, and keep the native tools as `lib*.so` in `jniLibs`.
- Keep the blocked images (`vbmeta*`, `super`) non-replaceable in Change image.
- Do not edit the upstream Flasher_Builder sources; adapt them in `android_entry.py`.
