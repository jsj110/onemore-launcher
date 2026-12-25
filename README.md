# OneMore Launcher

<img src="res/drawable-nodpi/banner.webp" alt="OneMore" width="480">

A home screen for Android TV and Google TV boxes. Free, no ads, no account. Version 1.2.0.

**[Download the latest version](https://github.com/jsj110/onemore-launcher/releases/latest)** · [How to install](INSTALL.md) · [Privacy](PRIVACY.md) · [Report a problem](https://github.com/jsj110/onemore-launcher/issues)

![OneMore home screen with a clock, three widgets and a row of apps](docs/images/onemore/home.jpg)

> **For Android TV and Google TV only.** Amazon Fire TV isn't supported: Amazon blocks the on-device ADB connection that
> maintenance, restart and other features need.

> **Based on [tvOS Launcher](https://github.com/techgenius1/tvOS-Launcher) by [techgenius](https://github.com/techgenius1)**,
> Apache License 2.0. techgenius designed and wrote most of this app. See [CREDITS.md](CREDITS.md) for full
> credits and [CHANGES.md](CHANGES.md) for everything that is different. techgenius did not make or endorse this version.

## Install on your TV

You don't need a computer. The full steps, with help if something goes wrong, are in **[INSTALL.md](INSTALL.md)**.

1. On your TV, install **Downloader** from the Play Store.
2. In Downloader, go to `github.com/jsj110/onemore-launcher/releases/latest` and choose the file that ends in **.apk**.
3. Allow Downloader to install apps when Android asks, then choose **Install**.
4. Open OneMore. It walks you through the rest.

After that, OneMore looks for a new version once a day and asks before installing it. You can turn that off in Home
settings, Updates.

## What OneMore adds

- **Maintenance & Memory Cleanup:** one tile that frees memory or runs full maintenance (closes apps and clears caches).
- **Protected apps:** apps you choose are never closed by cleanup. VPN apps are protected automatically.
- **Network widget:** connection type, Wi-Fi generation and band, VPN state, IP addresses, and an internet speed test.
- **Restart and broom buttons** at the top of the home screen.
- **Recent Apps works in Secure Mode.**
- **Setup in plain words,** with one recommended choice for permissions.
- **Five Saskatchewan photos**, with the Saskatoon skyline as the standard background.
- **A simpler start:** only the Maintenance, Network and Weather widgets show at first. Turn on the others in Home settings.

| Network details and speed test | First-time setup |
|---|---|
| ![Network details with a speed test button](docs/images/onemore/network.jpg) | ![Setup page with the recommended choice marked](docs/images/onemore/setup.jpg) |

The pictures use sample apps and numbers.

OneMore is in English only. For the features that come from tvOS Launcher, see [docs/features.md](docs/features.md) and
[techgenius's original README](docs/original/README.md).

## Tested devices

| Device | Android | Home button | Maintenance & Memory Cleanup | Restart button | Recent Apps |
|---|---|---|---|---|---|
| Formuler Z11 Pro MAX | 11 | Works, with "Let OneMore answer the Home button" on | Works | Works | Works |
| BuzzTV G Series | 14 | Works | Works | Works | Works |
| onn. Full HD Streaming Device | 14 | Works | Works | Works | Works |

Checked in December 2026. On the BuzzTV, Restart and Recent Apps were also tried in Secure Mode, with ADB off. Other
Android TV boxes may work too. If you try one, please say how it went in
[Issues](https://github.com/jsj110/onemore-launcher/issues).

## Build

Needs JDK 17 or later and the Android SDK (`build-tools;34.0.0` and `platforms;android-34`).

```sh
./build.sh          # Mac or Linux
```
```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1    # Windows
```

The app is saved as `build/OneMore-Launcher-v1.2.0.apk`, with the version in the name. The first build creates `debug.keystore`. Keep a copy: updates only install
if they are signed with the same key. Never publish it.

### Install your own build

```sh
adb connect <tv-ip>:5555
adb install -r build/OneMore-Launcher-v*.apk
adb shell am start -n com.jsj110.onemore/com.techgenius.tvoslauncher.MainActivity
```

The second half of that last line is techgenius's original package name. The classes still live there. A build you sign
with your own key can't install over a download from this page: uninstall one first.

`tools/windows-installer` is techgenius's installer for the original app. Do not use it for OneMore.

## Documents

| Document | What it covers |
|---|---|
| [INSTALL.md](INSTALL.md) | Installing on a TV, updating and removing |
| [PRIVACY.md](PRIVACY.md) | What OneMore connects to and what stays on the TV |
| [CREDITS.md](CREDITS.md) | Credits, and files to check before sharing the app |
| [CHANGES.md](CHANGES.md) | Every change from tvOS Launcher 2.5.0 |
| [docs](docs/README.md) | techgenius's guides, updated for the new name |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How the code is organised and tested |

## Licence

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
