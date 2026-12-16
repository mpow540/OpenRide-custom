<p align="center">
  <img src="docs/rogueride/header.png" width="100%" alt="RogueRIDE — the custom ride app for your Peloton Bike" />
</p>

# RogueRIDE

RogueRIDE is a free ride app for the Peloton Bike (Gen 2) and Bike+, built for the Rogue Riders. It replaces the bike's home screen with a dark, 80s-styled one: live stats while you ride, YouTube and streaming right on the bike, per-rider power zones, and a ride history that backs itself up to your dashboard. It works without a Peloton subscription.

It's installed with [OpenPelo](https://github.com/doudar/Openpelo), a free tool that adds apps to the bike's tablet. Nothing is rooted or unlocked permanently.

<p align="center">
  <img src="docs/rogueride/overview.png" width="100%" alt="RogueRIDE: live stats over anything, YouTube and streaming, power zones from your FTP, every ride backed up" />
</p>

## What it does

- **Live stats over anything** — cadence, output and resistance from the bike itself, floating over a video, a stream or a scenic ride in a slim HUD you can adjust or tuck away
- **Browse YouTube** — search for videos, channels and playlists, filter by length (under 20, 20–45, 45+ minutes), and save favorites per rider. No Google account needed
- **Scenic rides** — curated routes to ride through, plus a **Mountain bike** collection of hand-picked channels, playlists and videos
- **Spin classes** — indoor cycling workouts from free sources
- **Streaming** — open Netflix or your other streaming services from the bike, with your ride still recorded
- **Power zones from your FTP** — set your FTP once in your rider profile and get a live zone bar on every ride
- **A profile for each rider** — your own name, photo and accent color (teal, gold or pink) throughout the app
- **Ride history and export** — every ride is saved, and can be exported as TCX or CSV
- **Send to dashboard** — upload any ride to your dashboard from its summary screen, or turn on automatic upload in Settings

## Screenshots

<p align="center">
  <img src="docs/rogueride/home.png" width="32%" alt="Home: YouTube, Scenic rides, Spin classes and Streaming" />
  <img src="docs/rogueride/live_ride.png" width="32%" alt="Live ride: cadence, output, resistance and the FTP zone bar over a video" />
  <img src="docs/rogueride/hud_slim.png" width="32%" alt="The slim HUD over a video" />
</p>
<p align="center">
  <img src="docs/rogueride/youtube_search.png" width="32%" alt="YouTube search with length filters and a video preview" />
  <img src="docs/rogueride/ride_summary.png" width="32%" alt="Ride complete: totals, output graph, TCX and CSV export, and Send to dashboard" />
  <img src="docs/rogueride/profile.png" width="32%" alt="Rider profile: name, accent color, weight and FTP" />
</p>

<sub>Background and thumbnail photos in the screenshots are from [Unsplash](https://unsplash.com/license); see [PHOTO_CREDITS.txt](docs/rogueride/PHOTO_CREDITS.txt).</sub>

## Getting the app

RogueRIDE isn't in an app store. Download the latest APK from the **[Releases page](https://github.com/mpow540/RogueRIDE/releases/latest)**, then install it on the bike with OpenPelo:

1. **Set up OpenPelo** on your computer and connect it to the bike, following [its instructions](https://github.com/doudar/Openpelo#connect-a-device).
2. **Download** the latest `RogueRIDE-<version>.apk` from the Releases page.
3. In OpenPelo, choose the bike under **Target Device**, then use **Install local APK** and pick the file you downloaded. If you already use `adb`, `adb install -r RogueRIDE-<version>.apk` does the same thing.
4. **Open RogueRIDE** on the bike. Add a rider on the "Who's riding?" screen and you're in.

### Make it the bike's home screen (optional)

Turn on **Settings → Set RogueRide as home launcher** and choose RogueRIDE in Android's prompt. Turning it off puts the bike's previous home app back. [docs/INSTALL.md](docs/INSTALL.md) covers Peloton software updates and what to do if Peloton's own screen still comes up first; please read it before starting, because the order of steps matters.

### Staying up to date

RogueRIDE checks this repo's Releases when it launches and shows a notice at the top of the screen when a newer version is out. Tap it to download and install, no computer needed.

## Privacy

Your rides are stored on the bike. They leave it only if you export one, tap **Send to dashboard**, or turn on automatic upload in Settings, and then they go to the dashboard account you signed in with.

## Built on OpenRide

RogueRIDE is a fork of **[OpenRide](https://github.com/digitalducktape/openride)** by digitalducktape and its contributors, released under the [Apache License 2.0](LICENSE). The sensor access, ride recording and much of the app's foundation are their work, and this project wouldn't exist without it. Thank you. Attributions for prior community work and bundled dependencies are in [NOTICE](NOTICE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). RogueRIDE's changes are released under the same license.

## For developers

- Kotlin and Jetpack Compose, single activity, `minSdk 29`, package `com.rogueriders.rogueride`
- Room database for riders, rides and per-second ride samples
- Sensor access sits behind a `BikeDataSource` abstraction with a simulated ride, so most development runs in a normal emulator
- Pushing to `main` or a `custom/**` branch runs the **Build** workflow on GitHub Actions: unit tests, then the bike APK. A build on `main` with a new version number also publishes it as a release
- More notes in [docs/](docs/)

## Independent project — not affiliated with Peloton

RogueRIDE is an independent, non-commercial project. It is **not affiliated with, authorized, sponsored, or endorsed by Peloton Interactive, Inc.** "Peloton" and "Peloton Bike" are trademarks of their owner, used here only to describe the hardware RogueRIDE runs on.

RogueRIDE ships **no Peloton source code, artwork, branding, audio, video, or class content**. It reads the bike's own sensor values through an existing, unprotected on-device service (no root, no firmware modification) purely for interoperability. For the basis, see [docs/INTEROP.md](docs/INTEROP.md).
