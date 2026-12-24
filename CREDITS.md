# Credits

## techgenius: tvOS Launcher

OneMore Launcher is based on **[tvOS Launcher](https://github.com/techgenius1/tvOS-Launcher)** by
**[techgenius](https://github.com/techgenius1)**, Copyright 2026 techgenius, Apache License 2.0.

techgenius designed and wrote most of this app: the home screen and its Classic and Night Scenes looks, the dock,
Control Panel, Recent Apps, the button mapper, the widgets, setup, the built-in ADB connection, profiles, app lock,
Presentation mode and more. OneMore Launcher renames the app and changes some features. [CHANGES.md](CHANGES.md) lists
every change.

techgenius did not make or endorse this version, so please don't report its problems to them.

### Where the credit appears

- **In the app:** Home settings, About, has a Credits section that starts with tvOS Launcher by techgenius, its link, a thank
  you and the licence.
- **In the code:** the classes keep techgenius's package name, `com.techgenius.tvoslauncher`. Each changed Java file, the
  manifest, the text file and the build scripts say that they were modified and name the original.
- **In the documents:** this file, [README.md](README.md), [NOTICE](NOTICE) and [CHANGES.md](CHANGES.md).
  techgenius's own READMEs are kept, unchanged, in [docs/original](docs/original/ABOUT.md).

## Projects that tvOS Launcher credits

| Project | By | What techgenius credits it for |
|---|---|---|
| [Hume Launcher](https://github.com/petrobot-admin/hume-launcher) | petrobot-admin | The base for the Java structure, Classic layout and system connections |
| [Couch TV](https://github.com/Seagey/couch-tv) | Seagey | Design ideas for Night Scenes, the glass clock and Home settings |
| [CleanYourTV](https://github.com/Gathin23/cleanyourtv) | Gathin23 | Lists of unneeded TV apps and the safety rules for removing them |
| Inter typeface | The Inter Project Authors | Font, SIL Open Font License 1.1 (`assets/fonts/Inter-LICENSE.txt`) |
| QR Code generator | Project Nayuki | QR codes, MIT License (`src/io/nayuki/qrcodegen`) |
| Open-Meteo, MET Norway, wttr.in | | Weather data |

The original documents also say that Presentation mode was ported from PB Marketer TV (`pb-marketer-tv`).

## Added in OneMore Launcher

- OneMore Launcher is customized in Canada by @yxeguy, who also supplied the icon and TV banner.
- The Network widget gets the public IP address from [ipify](https://www.ipify.org), or icanhazip.com if ipify does not answer.

## Saskatchewan wallpapers

The photographers did not make or endorse this app. The photos were cropped and made smaller, and all but Pinehouse Lake
were darkened at the top and bottom for the home screen.

| Photo | Photographer | Licence |
|---|---|---|
| [Saskatoon skyline at dusk](https://www.pexels.com/photo/building-photography-2609257/) | Sarath SunilDutt, on Pexels | [Pexels License](https://www.pexels.com/license/) |
| [Bengough grain elevator](https://www.pexels.com/photo/an-old-factory-under-red-sky-11839783/) | Bryan Smith, on Pexels | [Pexels License](https://www.pexels.com/license/) |
| [Prairie road and big sky](https://www.pexels.com/photo/saskatchewan-prairie-road-under-dramatic-sky-38932991/) | Jola Kedra, on Pexels | [Pexels License](https://www.pexels.com/license/) |
| [Golden fields at sunset](https://www.pexels.com/photo/golden-prairie-landscape-in-saskatchewan-at-sunset-40300134/) | Luka Franzi, on Pexels | [Pexels License](https://www.pexels.com/license/) |
| [Winter hills and spruces](https://www.pexels.com/photo/winter-landscape-in-saskatchewan-with-rolling-hills-35740170/) | Jola Kedra, on Pexels | [Pexels License](https://www.pexels.com/license/) |
| [Autumn on the river](https://www.pexels.com/photo/trees-by-the-lake-during-autumn-9991328/) | Maryam Samadi, on Pexels | [Pexels License](https://www.pexels.com/license/) |
| [Pinehouse Lake](https://unsplash.com/photos/the-aurora-bore-is-reflected-in-the-water-at-night-mGY-pzwunLs) | Dre Erwin, on Unsplash | [Unsplash License](https://unsplash.com/license) |

## Check before sharing the app

These files came with tvOS Launcher 2.5.0, but its NOTICE does not cover them. The Apache License on the code may not
give permission to pass them on.

| File | What it is | To do before sharing |
|---|---|---|
| `assets/fonts/Bahnschrift.ttf` | A Microsoft font; the file itself says "All rights reserved" | Replace it with an open font |
| `assets/sounds/*.ogg` | The code calls these Apple tvOS navigation sounds | Replace them with free sounds |
| `assets/app-logos/*.png` | Logos of Netflix, Disney+ and others | Check each brand's rules, or remove them |
| `assets/backgrounds/*`, except `sk-*` | Photos and scenes, with no source given | Ask techgenius where they came from |
| `assets/fonts/Antonio-Light.ttf`, `VarelaRound-Regular.ttf` | Fonts by The Antonio Project Authors and The Varela Round Project Authors | Confirm the licence and add its text |
