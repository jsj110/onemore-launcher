# Changes from tvOS Launcher 2.5.0

OneMore Launcher starts from [tvOS Launcher 2.5.0](https://github.com/techgenius1/tvOS-Launcher) by techgenius.
This file lists what was changed, by @yxeguy, in December 2026.

## OneMore Launcher 1.2.0

- **Fixed:** the five color gradients in Lock screen settings all had the name of the first photo, and showed that photo.
- When the apps are set smaller than 100%, the widgets move down closer to them. If app names are turned off, they sit
  right above the apps.
- First-time setup is easier to follow. The permissions page uses plain words and marks the choice most people want, the
  steps for turning on ADB are numbered, and one button makes OneMore the home screen. Fixes for boxes where Home still
  opens the old screen have their own page.
- Setup text is larger, and the picture no longer shows through the buttons.
- **Fixed:** on some boxes Android stopped OneMore in the middle of "Set it up for me". Setup then said that ADB was closed
  while it was still on, and skipped a few permissions. The steps that make Android do this now come last, setup carries on
  by itself, and it checks that ADB is off.
- After an update, OneMore shows a short list of what is new, once.
- Data from the internet has a size limit, so a faulty server cannot fill the TV's memory or storage.
- The CleanYourTV lists are kept where other apps cannot change them, not in the Download folder. Download them again if
  you use them; that also removes the old copy.
- Removed the permission to change TV listings, which OneMore never used.
- "Make it my home screen" works after the recommended setup without turning ADB back on for good.

## OneMore Launcher 1.1.9.1

- **Fixed:** first-time setup skipped two pages: the steps for turning on ADB, and the page for allowing things one by one.
  This started in 1.1.5. If you set OneMore up with 1.1.5 to 1.1.9 and Maintenance, Restart or the remote buttons do not
  work, run setup again from Home settings.
- "Customized in Canada" is bigger on the first page of setup.

## OneMore Launcher 1.1.9

- In-app updates work again. OneMore looks at its own GitHub releases once a day, and always asks before it installs a new
  version. Turn the daily check off, or check now, in Home settings, Updates.
- Only files from OneMore's own releases are downloaded, and only if they are this app in the version that was offered.
  Android refuses an update that is signed with another key.

## OneMore Launcher 1.1.8.4

- The weather button and the Weather page in Home settings show the sun behind a cloud. The plain cloud looked like cloud
  storage.

## OneMore Launcher 1.1.8.3

- Continue Watching on the home screen is off by default, so the widgets no longer give way to it when some apps are
  highlighted. Turn it on in Home settings, Apps, Show Continue Watching on Home. A choice already made is kept.

## OneMore Launcher 1.1.8.2

- Speed test: when Cloudflare says there were too many tests, OneMore remembers how long to wait and uses LibreSpeed until
  then, instead of asking Cloudflare again each time. If the nearest LibreSpeed server fails, it tries the next one.

## OneMore Launcher 1.1.8.1

- Secure Mode: ADB that was off is switched off again if it comes back on after a restart, or if OneMore was stopped while
  using it for a restart, for Maintenance or to close an app. ADB you turned on yourself is left alone.
- Choosing Secure Mode now switches ADB off, as its name says. Before, that took a second step.
- Settings backups no longer contain PINs, sign-ins, keys or the ADB setup, and a restore ignores them and keeps the ones
  on the TV.
- App Lock now also asks for the PIN when a locked app is opened from Continue Watching, search, the Control Panel or an
  input. Reset and restore ask for a PIN when one is set. After five wrong tries there is a wait, from 30 seconds to 5
  minutes. Changing or removing a profile PIN during setup asks for the old one.
- OneMore no longer lets every app use Android's blocked internal features (`hidden_api_policy`), and puts the setting
  back. The volume button fix does not need it. On Android 11 only, pairing with a Wi-Fi code may fail without it; use
  network debugging there.
- Links on Continue Watching cards can no longer open OneMore's own or other apps' private screens.
- Other apps can no longer open Settings, Setup or the search overlay, or change OneMore's language or dock size.

## OneMore Launcher 1.1.8

- Added a speed test: open the Network widget and choose Speed test. It measures ping, download and upload in about 10
  to 15 seconds, only when you ask, and uses up to about 250 MB on a fast connection. It uses Cloudflare's test servers, or a LibreSpeed server if
  Cloudflare does not answer.
- The Network tile shows the last internet speed in place of the public IP address, and calls the link speed "Wi-Fi link"
  on Wi-Fi. The public IP address is still in the widget's panel, and is now looked up only while that panel is open.

## OneMore Launcher 1.1.7

- The search button at the top right of the home screen is hidden by default. Turn it on in Home settings, Apps, Home
  screen search shortcut. A remote's search key still opens search.

## OneMore Launcher 1.1.6

- Fixed the big clock in the Classic look stopping after a restart, or after pressing Home while already on the home
  screen.

## OneMore Launcher 1.1.5

- Removed Presentation mode: its web server, player, home tile, setup page, settings and help page. The first start after
  the update deletes any slides, uploads and pairing codes it left on the TV.

## OneMore Launcher 1.1.4

- Removed the photos Golden fields at sunset, Pinehouse Lake, Perdue, Climax and Aberdeen, and the scenes Waterline, Fog
  and Rainforest dawn. A box that used only these goes back to the Saskatoon skyline.

## OneMore Launcher 1.1.3

- Added two more Saskatchewan photos: the Climax and Aberdeen grain elevators.

## OneMore Launcher 1.1.2

- Added an eighth Saskatchewan photo: the Perdue grain elevator.

## OneMore Launcher 1.1.1

- **Fixed:** the Saskatchewan photos were missing from the Night scenes list in Home settings.
- The Saskatchewan photos have their own heading, at the top of each list.

## OneMore Launcher 1.1.0

- Seven Saskatchewan photos, in both looks and on the lock screen. The Saskatoon skyline is the standard background.
- Setup says that Amazon Fire TV isn't supported when it is opened on an Amazon device.

## OneMore Launcher 1.0.5

- The app is signed with a new key. Nothing else changed. Android won't install it over 1.0.4 or earlier: back up your
  settings, uninstall the old version, then install this one.

## OneMore Launcher 1.0.4

- Home settings, Updates, now also says "🍁 Customized in Canada 🍁" at the bottom.
- Home settings, About: removed the "Based on tvOS Launcher by techgenius" line, because Credits right below says the same.
  Credits now names tvOS Launcher as a whole instead of one version, and its note is shorter.

## OneMore Launcher 1.0.3

- The developer is now shown as @yxeguy in Home settings, About, and in the documents and code notes.

## OneMore Launcher 1.0.2

- The first setup page now says "🍁 Customized in Canada 🍁". "Based on tvOS Launcher by techgenius" moved from there to
  Home settings, About, above the full credits.

## OneMore Launcher 1.0.1

- **Fixed:** Full maintenance got stuck for 90 seconds on Android 14. That version does not let ADB clear one app's cache and
  never answers. OneMore now checks first and clears all caches together where needed, protected apps' included.
- If clearing caches gets no answer, it stops after 30 seconds and still reports the apps it closed.
- The tile shows the step being worked on, not the last one finished.
- The build scripts put the version in the file name, such as `OneMore-Launcher-v1.0.1.apk`.

## OneMore Launcher 1.0.0

### Name and identity
- Renamed to OneMore Launcher, with a new icon and TV banner.
- New app ID, `com.jsj110.onemore`. Android treats it as a separate app from tvOS Launcher, so settings do not carry over.
- The version restarts at 1.0.0. Android's internal build number (version code) is 3, because test builds used 1 and 2.
- The settings backup is now `Download/onemore-launcher-settings.json`.
- Credits for techgenius and the other projects on the first setup page and in Home settings, About.

### Added
- **Maintenance & Memory Cleanup** tile, which replaces Memory Cleanup. Its menu offers Free memory and Full maintenance.
  Full maintenance closes apps and clears caches, then shows what it measured. Logins and settings are not touched.
- **Protected apps.** Free memory, Full maintenance and Close All skip them. VPN apps are protected automatically, and
  this can be turned off for each app.
- **Network widget.** Shows the connection type, Wi-Fi generation and band, VPN state, and local and public IP address. OK opens
  a panel that adds link speed and DNS server.
- **Restart button** at the top of the home screen. It asks before restarting.
- **Broom button** at the top of the home screen, which opens the maintenance menu.

### Changed
- In Secure Mode, closing apps, clearing caches and restarting switch ADB on briefly, then off again. The app waits up to
  15 seconds for ADB to answer.
- Recent Apps can close apps in Secure Mode. Before, this needed Persistent ADB Mode.
- Update checks are off, so the app never replaces itself with the original.
- Only the Maintenance & Memory Cleanup, Network and Weather widgets are on by default. Football Matches, Live Cricket
  Scores, Live News, Most Watched, Top Movies & Series and Now in Cinemas are now hidden, as Prayer Times and Verse of the
  Day already were. Any of them can be turned on in Home settings.
- Restoring a settings backup keeps the widgets that were on in the backup.

### Fixed
- The small up arrow above the app row no longer overlaps the widget tiles in the Classic look.
- The app's install-status receiver can no longer be called by other apps (`InstallStatusReceiver` is not exported).

### Removed
- The Shared Notes and Calendar widgets, and the permission to read the TV's calendar.
- All languages except English.
- Two background photos, Grose Valley and Vang Vieng sunset. With the languages, this cut the app from 7.5 MB to 4.0 MB.

### Files
- **New:** `Maintenance.java`, `NetworkWidget.java`, `CREDITS.md`, `CHANGES.md`, `res/drawable-nodpi/ic_launcher.webp`,
  `res/drawable-nodpi/banner.webp`, `docs/original/`.
- **Changed Java files:** each has a "Modified by @yxeguy" note at the top.
- **Also changed:** `AndroidManifest.xml`, `res/values/strings.xml`, `build.sh`, `build.ps1`, `README.md`, `NOTICE`,
  `CONTRIBUTING.md` and the files in `docs/`.
- **Removed:** `NotesCalendarWidgets.java`, `LunarCalendar.java`, the `res/values-*` language folders, the two photos, the old icon and banner, and `techgenius_mark.png`, which was not used.
- **Not changed:** `LICENSE` and `tools/windows-installer`, which still installs the original tvOS Launcher.
