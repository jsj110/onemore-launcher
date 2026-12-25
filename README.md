# OneMore Launcher

<img src="res/drawable-nodpi/banner.webp" alt="OneMore" width="480">

A home screen for Android TV and Google TV boxes, version 1.1.9.1.

> **For Android TV and Google TV only.** Amazon Fire TV isn't supported: Amazon blocks the on-device ADB connection that
> maintenance, restart and other features need.

> **Based on [tvOS Launcher](https://github.com/techgenius1/tvOS-Launcher) by [techgenius](https://github.com/techgenius1)**,
> Apache License 2.0. techgenius designed and wrote most of this app. See [CREDITS.md](CREDITS.md) for full
> credits and [CHANGES.md](CHANGES.md) for everything that is different. techgenius did not make or endorse this version.

## What OneMore adds

- **Maintenance & Memory Cleanup:** one tile that frees memory or runs full maintenance (closes apps and clears caches).
- **Protected apps:** apps you choose are never closed by cleanup. VPN apps are protected automatically.
- **Network widget:** connection type, Wi-Fi generation and band, VPN state, IP addresses, and an internet speed test.
- **Restart and broom buttons** at the top of the home screen.
- **Recent Apps works in Secure Mode.**
- **Five Saskatchewan photos**, with the Saskatoon skyline as the standard background.
- **A simpler start:** only the Maintenance, Network and Weather widgets show at first. Turn on the others in Home settings.

It is English only. It looks for a new version on this page once a day and asks before installing one; you can turn that
off in Home settings, Updates. For the features that come from tvOS Launcher, see
[docs/features.md](docs/features.md) and [techgenius's original README](docs/original/README.md).

## Tested devices

| Device | Android | OneMore as home screen | Maintenance & Memory Cleanup | Restart button | Recent Apps |
|---|---|---|---|---|---|
| Formuler Z11 Pro MAX | 11 | No: the Home button opens Formuler's own home screen | Works | Works | Works |
| BuzzTV G Series | 14 | Yes | Works | Works | Works |
| onn. Full HD Streaming Device | 14 | Yes | Works | Works | Works |

Checked in December 2026. Version 1.1.9.1 installs and starts on all three. The restart button was tried with ADB left on
(Persistent ADB Mode), not in Secure Mode.

## Build

Needs JDK 17 or later and the Android SDK (`build-tools;34.0.0` and `platforms;android-34`).

```sh
./build.sh          # Mac or Linux
```
```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1    # Windows
```

The app is saved as `build/OneMore-Launcher-v1.1.9.1.apk`, with the version in the name. The first build creates `debug.keystore`. Keep a copy: updates only install
if they are signed with the same key. Never publish it.

## Install

```sh
adb connect <tv-ip>:5555
adb install -r build/OneMore-Launcher-v*.apk
adb shell am start -n com.jsj110.onemore/com.techgenius.tvoslauncher.MainActivity
```

The second half of that last line is techgenius's original package name. The classes still live there.

If tvOS Launcher is also on the TV, finish setting up OneMore, then uninstall the old one. Otherwise both can respond to
the same remote buttons.

`tools/windows-installer` is techgenius's installer for the original app. Do not use it for OneMore.

## Documents

| Document | What it covers |
|---|---|
| [CREDITS.md](CREDITS.md) | Credits, and files to check before sharing the app |
| [CHANGES.md](CHANGES.md) | Every change from tvOS Launcher 2.5.0 |
| [docs](docs/README.md) | techgenius's guides, updated for the new name |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How the code is organised and tested |

## Licence

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
