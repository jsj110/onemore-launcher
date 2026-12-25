# Install OneMore on your TV

You need an Android TV or Google TV box with Android 7 or later. OneMore has been tested on Android 11 and 14. Amazon Fire TV isn't supported.

## 1. Get the app

1. On your TV, open the Play Store and install **Downloader** (by AFTVnews).
2. Open Downloader, type this address and choose **Go**:

   `github.com/jsj110/onemore-launcher/releases/latest`

3. Scroll down to **Assets** and choose the file that starts with **OneMore-Launcher** and ends in **.apk**.
4. The first time, Android says that Downloader isn't allowed to install apps. Choose **Settings**, turn on
   **Downloader**, then press Back.
5. Choose **Install**, then **Open**.

Get OneMore only from this page. If a file from somewhere else won't install as an update, Android has noticed that it
isn't signed by the same developer. Don't uninstall OneMore to make it fit.

## 2. Go through setup

Setup asks for your name, a background and your weather, then about permissions.

**Set it up for me** is the choice for most people. Maintenance, Restart and the remote buttons need a part of Android
called ADB. If it's off, OneMore shows you how to turn it on. OneMore opens it only for the moments it needs, then closes it again.

If your TV asks **Allow USB debugging?**, tick **Always allow** and choose **Allow**.

You can also skip this. The home screen works, but some features won't until you run setup again.

## 3. Make it your home screen

Choose **Make it my home screen**. If the Home button still opens the old screen, choose **Home still opens the old
screen?** and try the fixes from the top. The first one works on boxes like the Formuler.

## Update

OneMore looks for a new version once a day and asks before installing it. To check yourself, open **Home settings,
Updates, Check for updates**. Your settings stay.

## If something doesn't work

| What you see | What to try |
|---|---|
| Maintenance, Restart or the remote buttons don't work | Home settings, Quick settings, **Run first-time setup again**. Choose **Set it up for me** |
| OneMore can't reach ADB | In your TV's Developer options, turn on USB debugging, and network debugging if your box has it. Then try again |
| Two launchers answer the same button | Uninstall the other one, such as the original tvOS Launcher |

Still stuck? Tell us in [Issues](https://github.com/jsj110/onemore-launcher/issues). Say which box you have and which
version OneMore shows in Home settings, Updates. Please don't post your IP address, PINs or passwords.

## Remove OneMore

Open **Home settings, Advanced, Uninstall OneMore Launcher** and choose to restore your apps and launchers first. That
turns your old home screen back on. If you uninstall OneMore some other way while the old home screen is off, your TV may
have no home screen to show.
