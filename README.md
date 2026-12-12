<div align="center">

<img src="app/src/main/res/drawable-nodpi/fmhy_logo_hero.png" width="112" alt="FMHY logo">

# FMHY for Android

**The whole FMHY wiki in your pocket: searchable, offline and safer to browse.**

**[Website](https://omeg4-dev.github.io/fmhy-android/)** · Unofficial · Android 8.0+ · Open source · No ads · No tracking

[![Latest release](https://img.shields.io/github/v/release/omeg4-dev/fmhy-android?label=release&color=7f39d5)](https://github.com/omeg4-dev/fmhy-android/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/omeg4-dev/fmhy-android/total?color=7f39d5)](https://github.com/omeg4-dev/fmhy-android/releases)
[![Stars](https://img.shields.io/github/stars/omeg4-dev/fmhy-android?style=flat&color=7f39d5)](https://github.com/omeg4-dev/fmhy-android)
[![License](https://img.shields.io/github/license/omeg4-dev/fmhy-android?color=7f39d5)](LICENSE)

<a href="https://github.com/omeg4-dev/fmhy-android/releases/latest"><img src=".github/readme/download.svg" height="52" alt="Download the latest APK"></a>&nbsp;&nbsp;<a href="https://fmhy.net/misc#:~:text=FMHY%20Android,App"><img src=".github/readme/fmhy.svg" height="52" alt="Featured on FMHY: view the listing"></a>

<br>

<a href="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png"><img src=".github/readme/screenshot-1.png" width="25%" alt="The whole wiki, in your pocket"></a><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png"><img src=".github/readme/screenshot-2.png" width="25%" alt="Find anything in a second"></a><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png"><img src=".github/readme/screenshot-3.png" width="25%" alt="The best sites, starred"></a><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png"><img src=".github/readme/screenshot-4.png" width="25%" alt="Check a link before you click"></a>

</div>

## ✨ Highlights

- **Offline from the first launch.** The GitHub APK ships with the wiki inside, and later syncs only download what changed.
- **Find anything in a second.** Search 22,000+ sites with typo tolerance (`stremo` finds Stremio), filters like `in:video anime` or `is:starred`, and optional Smart search that understands what you mean.
- **Check before you click.** The Link Checker tells you whether a site is on FMHY, starred or a known fake, and the app warns you before unsafe sites and risky downloads.
- **A browser made for the wiki.** Ad, pop-up and redirect blocking, tabs, and a badge that shows whether the page you are on is listed on FMHY.
- **Private by design.** No account, no analytics, no backend. The app reads FMHY's public repository directly.

## 🧰 All features

<p align="center"><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png"><img src=".github/readme/screenshot-5.png" width="25%" alt="A browser made for the wiki"></a><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png"><img src=".github/readme/screenshot-6.png" width="25%" alt="Never miss what changed"></a><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png"><img src=".github/readme/screenshot-7.png" width="25%" alt="Keep what you love"></a><a href="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png"><img src=".github/readme/screenshot-8.png" width="25%" alt="Make it yours"></a></p>

<details>
<summary><b>Wiki and search</b></summary>

- Every section in fmhy.net's order, with the same stars, icons and NEW badges (tap a badge to see the date).
- One row per wiki line: tap it to see every site on that line with mirrors and extra links, hold it to open the site.
- Fuzzy or exact search, starred sites ranked first, filters such as `in:`, `is:` and `site:`. Tap the path under a result to open its section.
- **Smart search** finds sites by meaning, not only by name. Opt-in, a one-time 6.9 MB download.
- The beginner's guide, FAQs, notes and monthly posts are readable in the app, and base64-hidden links are decoded for you.
- Build your own Home from movable blocks: random pick, followed sections, continue browsing and more.

</details>

<details>
<summary><b>Safety and privacy</b></summary>

- **Link Checker:** share, paste or select any link to see whether it is listed, starred, a known clone or a look-alike, with live steps, redirects and an optional VirusTotal check. Based on [FMHY SafeGuard](https://github.com/fmhy/FMHY-SafeGuard).
- Warnings before unsafe sites, before sites FMHY flags with a critical note, and before APK or EXE downloads.
- A VPN and HTTPS ring on every site icon, and an optional VPN-only mode that blocks browsing while no VPN is active.
- **Proxy:** send every tab and app request through Orbot (Tor) or your own SOCKS5 or HTTP server. See the [Orbot setup guide](guides/orbot.md).
- A Private DNS shortcut that shows what your system currently uses.

</details>

<details>
<summary><b>Browser</b></summary>

- uBlock Origin and EasyList filter lists, cookie-banner hiding and optional third-party cookie blocking.
- Pop-up and redirect blocking, with "Always allow on this site" for the ones you want, and "Fix this site" for pages that demand you turn off your ad blocker.
- An FMHY status badge in the address bar for every page.
- Tabs, tab groups and private tabs, with the bar at the top or the bottom and an optional dark mode for pages.
- Picture-in-picture, background audio, per-site video speed and double-tap to seek.
- **Dead-site rescue:** when a page fails to load, the app offers mirrors and alternatives.
- Save a picture of the visible area or the whole page.

</details>

<details>
<summary><b>Downloads</b></summary>

- A download manager with pause and resume.
- File checks that look inside ZIP and APK files and scan them with VirusTotal and Hybrid Analysis, optionally uploading unknown files. The scans need your own free API keys.

</details>

<details>
<summary><b>What's new and notifications</b></summary>

- See every site that was added, removed, starred, renamed or moved since your last visit or in the last 24 hours, 7 days or 30 days.
- Follow sections and categories to get notified when they change. Saved sites are watched too.
- App update notifications on the GitHub build, checking every 6 hours up to once a week.

</details>

<details>
<summary><b>Saved sites and sync</b></summary>

- Save a site with a swipe and sort it into folders with their own icons. Add notes, search, sort and select several at once.
- Saved sites stay put when the wiki changes, and you can share them.
- Backup and restore of your saved sites and settings.
- Optional FMHY X account sync on the GitHub build.

</details>

<details>
<summary><b>Make it yours</b></summary>

- Light, dark and pure-black themes, Material You, ten accent colours or your own, and adjustable text size.
- Home screen widgets and alternative app icons.
- A seasonal Christmas mode with snow, festive colours and a matching app icon, if you want it.

</details>

## 📲 Install

Download the latest APK from [**Releases**](https://github.com/omeg4-dev/fmhy-android/releases/latest) and open it on your phone. The app updates in place and lets you know when a new version is out.

**Which file do I download?** Each release has two APKs. Take the one ending in **`-android.apk`**.

| File ends in | For | Wiki included | In-app updates |
|---|---|---|---|
| `-android.apk` | Everyone | Yes, works offline right away | Yes |
| `-fdroid.apk` | F-Droid (listing pending) | No, downloaded at first launch | No, F-Droid handles them |

Both are built from the same source and signed with the same key. If **Settings → App updates** says "Updates come from the app store on this build.", you have the F-Droid build: install the `-android.apk` over it once and nothing is lost.

<sub>Updating from a version older than 0.4.0? Uninstall it first, the signing key changed.</sub>

## 🔒 Privacy

<!-- privacy:start -->
No account, no analytics and no backend of its own. Everything the app connects to:

- **The wiki:** FMHY's public GitHub repository [fmhy/edit](https://github.com/fmhy/edit) (jsDelivr as a fallback), FMHY SafeGuard, the filter lists, fmhy.net for NEW badges, and the change history from [fmhy-tracker](https://fmhy-tracker.pages.dev/) and a static file on this repository's GitHub Pages. All of it is parsed on your phone.
- **Update checks:** this repository's GitHub releases, on the GitHub build. Switch them off under Settings → App updates.
- **Connection details:** the VPN and Tor status asks `am.i.mullvad.net` which IP address sites see.
- **Only if you turn them on:** VirusTotal and Hybrid Analysis (with your own keys), the Smart search model download from this repository's releases, and FMHY X sync, which sends saved sites and folder names to x.fmhy.bid (mirror d.fmhy.bid). Notes and adult-section saves never leave the phone.
<!-- privacy:end -->

## 🔧 Building

```bash
./gradlew :app:assembleGithubRelease                  # GitHub build
./gradlew :app:assembleFdroidRelease                  # F-Droid build
./gradlew :core:data:test :app:testGithubDebugUnitTest
```

Needs JDK 17 or newer and the Android SDK. Release builds are unsigned unless a release keystore is configured. A fresh clone has no bundled wiki, so the app downloads it at first launch.

| Folder | What it holds |
|---|---|
| `app/` | Android app: Compose UI, browser, downloads, widgets, background work |
| `core/data/` | Parser, SQLite, sync, search, safety checks, ad blocking |
| `schema/` | SQLite schemas for the wiki dataset and user data |
| `pipeline/` | Python pipeline that builds wiki snapshots and the change history from fmhy/edit |
| `baselineprofile/` | Baseline profile for a fast first launch |
| `tools/` | Icons, store screenshots, emulator and release helpers |
| `site/` | The website on GitHub Pages: static pages, build and check scripts |

## 🙏 Credits

- The [FMHY](https://fmhy.net) team and contributors, who curate every site in the wiki.
- [FMHY SafeGuard](https://github.com/fmhy/FMHY-SafeGuard) for the link-check lists.
- [uBlock Origin](https://github.com/gorhill/uBlock) for filter lists and scriptlets, and [EasyList](https://easylist.to) for filter lists.
- [fmhy-tracker](https://fmhy-tracker.pages.dev/) for the change history.
- [potion-base-8M](https://huggingface.co/minishlab/potion-base-8M) by MinishLab for Smart search, and Zenith for the Smart search ranking.

Full list with licences: [THIRD_PARTY.md](THIRD_PARTY.md).

## ⚖️ License and disclaimer

This is an unofficial fan project, not made by the FMHY team. Which sites get listed is up to them: suggest sites at [fmhy.net](https://fmhy.net/other/contributing) and report app bugs in the [issue tracker](https://github.com/omeg4-dev/fmhy-android/issues). Licensed under GPL-3.0-or-later.

Built with the help of AI coding assistants. I design the features and review everything, but AI wrote a good chunk of the code. If you spot a bug, please open an issue!

## ☕ Support the project

FMHY for Android is free, has no ads and never will. If it saved you some time and you want to say thanks, you can support development here. It is entirely optional.

<p align="center">
  <a href="https://buymeacoffee.com/omeg4"><img src=".github/readme/coffee.svg" height="52" alt="Support on Buy Me a Coffee"></a>&nbsp;&nbsp;<a href="https://ko-fi.com/omeg4"><img src=".github/readme/kofi.svg" height="52" alt="Support me on Ko-fi"></a>
</p>
