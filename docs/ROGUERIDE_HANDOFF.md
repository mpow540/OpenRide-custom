# RogueRIDE handoff

**Read this first in every session. Update it before the session ends** (Matt's standing rule, Dec 17 2026).
Add what changed to the change history, move backlog items, and fix anything here that went stale.
A copy lives in the Claude project files at `rogue-ride-handoff/ROGUERIDE_HANDOFF.md`; keep both in step.

Last updated: 2026-12-17. Items marked **(unverified)** were not checked against code, CI or the bike.

---

## 1. What the app is

- **RogueRIDE** is Matt's custom ride app for the **Peloton Bike (Gen 2) / Bike+ tablet**. It is a fork of
  **OpenRide** (`digitalducktape/OpenRide`, Apache-2.0, upstream author Ed Wolf), forked at OpenRide 1.4.0 on 2026-12-07.
- Built for "the Rogue Riders": a dark, 80s-styled replacement home screen with live bike stats, YouTube and
  streaming on the bike, per-rider power zones from FTP, ride history with TCX/CSV export, and uploads to
  Matt's **Health+** web app. No Peloton subscription needed.
- **Name styling:** always "RogueRIDE". (Branch `custom/dark-home-overlay` still has `app_name` = `RogueRide`;
  `main` has `RogueRIDE`. See §4.)
- **Package / applicationId:** `com.rogueriders.rogueride` (the bike build adds the `.real` suffix:
  `com.rogueriders.rogueride.real`, versionName suffix `-real`). Installs alongside stock OpenRide.
  Kotlin package dirs and class names still say `dev.digitalducktape.openride` / `OpenRide*` (only
  user-facing text was rebranded). Don't mass-rename them.
- **Repo:** GitHub `mpow540/OpenRide-custom` (also reachable as `mpow540/openride-custom`).

## 2. Stack

- Kotlin, Jetpack Compose, Room (DB `OpenRideDatabase`, schema **version 13** on `custom/dark-home-overlay`), Java 21.
- Source: `app/src/main/java/dev/digitalducktape/openride/` (`core/` = data, sensors, ride, search, dashboard,
  update…; `ui/` = screens; `overlay/` = the floating ride overlay service).
- Mini-games: Godot 4.7.2 project in `games/` (GL Compatibility). **Hidden from the UI**, but the APK still
  bundles the games pack, so builds need the Godot editor (`GODOT_BIN`). See `CLAUDE.md` and `docs/GAMES.md`
  (GodotPrompter skills are required before touching Godot code).
- Health+ upload: plain HTTPS to Supabase REST/Auth (`core/dashboard/DashboardClient.kt`, `DashboardStore.kt`,
  `DashboardUploader.kt`, `ui/profile/DashboardSignInDialog.kt`).

## 3. Build, install, release

- **Android cannot be built in cloud Claude sessions** (dl.google.com is blocked). Push and read the GitHub
  Actions run instead.
- **On `custom/dark-home-overlay`:** workflow **"Custom build"** (`.github/workflows/custom-build.yml`) runs on
  pushes to `custom/**` and on `workflow_dispatch`. It runs `:app:testDebugUnitTest`, prints the
  `ScreenRenderTest` PNGs as base64 in the log (read them to review screens without the bike), builds
  `:app:assembleDebugReal`, and uploads the APK artifact **`openride-custom-real-apk`** plus a
  **`room-schemas`** artifact. To build a `claude/*` branch:
  `gh api -X POST repos/mpow540/openride-custom/actions/workflows/custom-build.yml/dispatches -f ref=<branch>`.
- **On `main`:** the workflow was renamed **"Build"** (`.github/workflows/build.yml`), runs on `main`,
  `custom/**` and `v*` tags, and a build on `main` publishes a GitHub release for the app's versionName if none
  exists, with one asset `RogueRIDE-<version>.apk`. The old upstream `ci.yml` was removed on main.
- **Install on the bike:** sideload with **OpenPelo → Install local APK**, or `adb install -r <apk>`.
  Optional: Settings → "Set RogueRide as home launcher" (order of steps matters; see `docs/INSTALL.md`).
- **Releases:** `v1.0.0` "RogueRIDE 1.0.0" published 2026-12-16 from `main` @ `deaa740`, asset
  `RogueRIDE-1.0.0.apk`. It does **not** include the Dec 17 work (§6).
- **In-app updater:** on `main` it reads `https://api.github.com/repos/mpow540/RogueRIDE/releases/latest`.
  The repo is actually named `OpenRide-custom`, so this probably 404s and no update is ever offered
  **(unverified: the RogueRIDE repo name could not be checked from the cloud session)**. Fix by renaming the
  repo to `RogueRIDE` or pointing the updater at `mpow540/OpenRide-custom`.

## 4. Branches and PR conventions

| Branch | What's on it |
|---|---|
| `custom/dark-home-overlay` | **Main line of feature work.** Everything through Dec 10, plus the Dec 17 commits (Home fix, overlay Size, YouTube views, captions off, Health+ rename). versionName 1.4.0 / versionCode 11. |
| `main` | Upstream 1.4.0 + everything through Dec 10 (`fa54e48`) + the Dec 16 cleanup/release work (README, banner, renamed docs, Build workflow, updater, version **1.0.0** / code 10000, app_name `RogueRIDE`). Lacks the Dec 17 commits. |
| `custom/rogueride-cleanup`, `custom/graph-realistic`, `custom/readme-screenshots` | Dec 16 cleanup/screenshot branches, already on `main`. |
| `claude/project-thread-cmumw2` | PR #1, guided FTP test, open into `custom/dark-home-overlay`. |

- **The two lines have diverged since `fa54e48`.** Before the next release, merge `main` into
  `custom/dark-home-overlay` (or the reverse) and resolve conflicts (workflow rename, versionName, app_name,
  CLAUDE.md, release notes). This has not been done yet.
- Claude sessions work on their own `claude/*` branch and open a PR into `custom/dark-home-overlay`
  (earlier sessions pushed straight to it). Build the PR branch with `workflow_dispatch` (above) and link the
  green run in the PR.
- PRs: add the attribution header, assign `mpow540`, request his review. Matt merges.

## 5. Matt's requirements and preferences

**Look and brand**
- Dark-only theme in **teal, gold and pink**; Inter font; Peloton-style look (light big numbers, bordered cards,
  pill buttons, glows). Rider accent colours are teal, gold or pink. Launcher icon `rogue_icon.png`.
- Name spelled **RogueRIDE**; wordmark "ROGUERIDE" on launch.
- **Every user-facing "dashboard" label says "Health+"** (code/class names may stay `Dashboard*`).
- Marketing graphic (16:9, modelled on his "Summit" graphic, "Rogue Rider Approved" badge) in project files
  `rogue-ride-marketing/`.

**Navigation and screens**
- The **Home tab must always go Home**, from anywhere (YouTube search included).
- **About & support removed** from Settings (Check for updates lived there too).
- Bottom nav stays visible in YouTube (search is an inner tab route).
- A single rider skips "Who's riding?" at launch. Never show the usage-metrics prompt.
- Games stay hidden.

**Ride overlay / HUD**
- Overlay **Size default 75%** (range 50–125%, per rider), adjustable by a **slider** in Settings → Ride overlay,
  in the HUD gear panel, and by **two-finger pinch** on the HUD.
- Slim bar by default, symmetric around a centred FTP; gear + expand in a tab under the bar; tabular digits so
  numbers never shift; top controls fade after 5 s, tap to bring back; taps pass through to YouTube's player.
- Streaming never auto-starts a ride: floating card offers Start ride / Open RogueRIDE / Hide.

**YouTube**
- **Captions off by default.**
- **Large / Small / List** result views (chips, remembered in prefs). Start ride pinned in the video panel.
- Per-rider saved videos, recent searches, channel/playlist pictures from the page's og:image.

**Profile and Health+**
- FTP lives in the rider profile with a HUD FTP-bar preview. **Guided FTP test under Edit profile** (PR #1).
- Rides auto-upload to Health+ when the summary opens; button reads "Backed up ✓".

**Working style**
- Mock up / render screens for review before he tests on the bike (mock-ups in project files
  `rogue-ride-mockups/`, `rogue-ride-overlay-size/`).
- He tests builds on the actual bike and reports back in batches.

## 6. Custom features (on `custom/dark-home-overlay` unless noted)

- Dark-only teal/gold/pink theme, Inter, Peloton-style components, rider colours/avatars, new icon.
- Four-section Home (YouTube, Scenic rides, Spin classes, Streaming), Continue ride, picks row,
  **Mountain bike** collection, colourful tile icons.
- **Streaming** tile/picker (Netflix, Prime, Disney+, Hulu, Max, Plex, etc.), ride overlay in standby.
- **YouTube search**: length filters, saved filters/types, per-rider saved videos, added channels/playlists with
  real pictures (letter discs as fallback), recent searches, Large/Small/List views, captions off.
- **Video ride overlay**: see-through zone bar or slim bar, springy zone bar, per-rider overlay settings,
  HUD gear + quick panel, FTP bar, Size slider + pinch.
- **Just Ride** music panel slides to a ♪ tab at the left edge.
- **Health+ upload** ("Send to Health+"): sign-in dialog with hidden password and result feedback,
  auto-upload on ride end, sent rides remembered per ride, clear 401/403 messages.
- **FTP**: profile field + note + HUD preview; guided 20-min FTP test (PR #1, open).
- Release notes rewritten for RogueRIDE; updater pointed at the fork.
- `ScreenRenderTest` renders main screens to PNGs in CI (road photo backgrounds and photo thumbnails on `main`).
- `main` only: README with banner/overview/screenshots (`docs/rogueride/`), renamed docs, release workflow.

## 7. Health+ (Matt's health web app)

- Repo `mpow540/health-dashboard` (static PWA in `public/`, no build step). Netlify site
  `health-dashboard-tccy`. Its `PROJECT.md` holds the design rules and workflow: mock up first, **Matt approves
  every deploy**, bump `sw.js` cache `hd-vNN`.
- **Push to `main` = production deploy and costs Netlify credits.** PRs get free previews at
  `deploy-preview-<N>--health-dashboard-tccy.netlify.app` (cloud sessions can't open netlify.app).
- Supabase project **`ygthfmdmooxdkydpxsyd`** (shared by Health+ and RogueRIDE). RogueRIDE signs in with the
  rider's Health+ email/password (`/auth/v1/token`) and upserts into **`public.bike_rides`** with
  `on_conflict=user_id,external_id` (`Prefer: resolution=merge-duplicates`). RLS limits each user to their rows.
- The `bike_rides` table is not defined in the health-dashboard repo's migrations (created in Supabase directly)
  **(unverified beyond a repo grep)**. On 2026-12-10, with Matt's OK, `authenticated` was granted
  select/insert/update on it (migration `grant_bike_rides_to_authenticated`) to fix the 403.
- **Bike rides view:** health-dashboard PR #2 ("Show RogueRIDE bike rides in Workouts": Cycling card + ride
  chart, Activity rows, Bike lane in This week, `public/js/bike.js`, hd-v122, no schema change) is **open,
  awaiting Matt's review/merge**. Health-dashboard PR #1 (Today customize sheet) is also open.

## 8. Change history

| Date | Commits | What |
|---|---|---|
| 2026-12-07 | `f53005d`…`89e3f77` | Fork. Four-section Home, see-through zone-bar overlay, games hidden, updater → fork, Custom build workflow (+Godot), per-rider theme, YouTube search with saved videos, slim bar, per-rider overlay settings, Peloton-style look, CI screen renders. |
| 2026-12-08 | `95b6200`…`9b66414` | Render fixes, controls fade after 5 s, springy zone bar, slim bar default, letter discs. **WIP** commits: RogueRide rebrand + dark-only theme + dashboard upload core; Home Continue ride + Streaming picker + avatars; HUD gear/quick panel + FTP bar; Mountain bike + picks. Release notes. CI green at `9b66414`. |
| 2026-12-10 | `ec2340c`…`fa54e48` | All 14 items from Matt's first bike test (§9). Supabase grant fix. CI green (run 48477681389 at `f5fc785`). |
| 2026-12-15 | — | Marketing graphic (project files). |
| 2026-12-16 | `292c30b`…`c2f7ce1` (on `main`) | Cleanup + release: README/banner/screenshots, RogueRIDE spelling, About drops upstream support tile, updater → `RogueRIDE-<v>.apk`, version 1.0.0, Build workflow publishes releases, old docs/CI/telemetry notes removed. **Release v1.0.0.** Last main run (`c2f7ce1`, screenshot-only) failed in unit tests on network IOExceptions (Robolectric download, likely flaky; not re-run). |
| 2026-12-17 | `5d298f8` | Home tab always returns Home; About & support removed. |
| 2026-12-17 | `a0d1e91`, `8382a28` | Overlay Size per rider (schema 13 `overlaySizePercent`, 50–125%, default 75%), Settings slider, HUD gear, pinch. |
| 2026-12-17 | `6c88593`, `d4689ea` | YouTube Large/Small/List views, Start ride pinned, captions off by default; every Dashboard label → Health+. CI green (run 49948363479 at `d4689ea`). |
| 2026-12-17 | `258cb10` (PR #1) | Guided 20-min FTP test (Edit profile → Take FTP test; `RideGoal.FtpTest`, `core/ride/FtpTest.kt`). CI green (run 49944972372). Open. |
| 2026-12-17 | this doc | Handoff doc created; CLAUDE.md points here. |

## 9. Dec 10 bike-test backlog (from the Dec 8 build `9b66414`)

"Fixed" = code pushed Dec 10; **not yet confirmed on the bike by Matt**.

| # | Item | Status |
|---|---|---|
| 1 | Send to dashboard 403 | Fixed (Supabase grant + better sign-in/err text) |
| 2 | Bottom nav vanished in YouTube | Fixed |
| 3 | Taps on a YouTube video only toggled the HUD | Fixed (pass-through) |
| 4 | Expanded HUD numbers shifted | Fixed (fixed slots, tabular digits) |
| 5 | Netflix auto-started a ride | Fixed (standby floating card) |
| 6 | Peloton clock frozen (photos 27 min apart both 5:29) | Not the app: Android Date & time / reboot. Told Matt |
| 7 | Usage-metrics prompt, wordmark, lone rider skips picker | Fixed |
| 8 | FTP in profile hard to reach | Fixed (note, HUD preview, form scrolls) |
| 9 | Slim HUD symmetry, gear placement | Fixed |
| 10 | Streaming Start ride button | Fixed (see 5) |
| 11 | Auto-upload + "Backed up ✓" | Fixed |
| 12 | Channel/playlist pictures | Fixed |
| 13 | Just Ride music panel | Fixed (slides to ♪ tab) |
| 14 | Settings Dashboard group layout | Fixed |

Dec 17 reports: Home tab did nothing (fixed `5d298f8`); remove About & support (done).

## 10. Open items / untested on the bike

- **Untested on the bike:** everything from Dec 10 and Dec 17 (backlog 1–14 except 6, Home fix, overlay Size
  and pinch, YouTube views, captions off, Health+ labels, FTP test). Whether Matt has installed `v1.0.0` or a
  Custom build APK since Dec 10 is **unknown**.
- **PR #1 (FTP test)** awaiting Matt's review/merge.
- **Health-dashboard PR #2** (bike rides in Workouts) awaiting Matt's review/merge.
- **Reconcile `main` and `custom/dark-home-overlay`** before the next release; then bump the version
  (e.g. 1.1.0) so the release workflow publishes it.
- **Updater repo name** mismatch (§3).
- Room schema JSON: `app/schemas/` only holds up to `8.json` while the DB is version 13 (§11).

## 11. Gotchas

- **Room schema JSON:** `exportSchema = true` writes `app/schemas/<id>/<n>.json` at build time. Cloud sessions
  can't build, so after a DB version bump download the CI **`room-schemas`** artifact and commit the new JSON.
  Versions 9–13 are currently missing from the repo. Every version bump needs a `Migration` in
  `OpenRideDatabase.kt` / `AppContainer.kt`.
- **Peloton clock:** the bike's status-bar clock can freeze or drift. Not an app bug. Fix in Android Settings →
  Date & time, or reboot. Ride timestamps depend on system time.
- **Cloud builds:** no local Android/Gradle build (dl.google.com blocked). Use the CI run; screen renders are in
  its log as base64.
- **Cancelled runs:** pushing several commits quickly cancels earlier runs (concurrency group). Only the last
  run's result counts.
- **Flaky unit tests:** some Robolectric tests fail on network IOExceptions in CI; re-run before chasing them.
- **Code names still say OpenRide/Dashboard.** Only user-visible strings are RogueRIDE/Health+.
- **Health+ deploys cost money:** never push to health-dashboard `main` without Matt's OK; use PR previews.
- **Godot:** builds need Godot 4.7.2 (pinned with a SHA512 in the workflow); GodotPrompter skills before any
  Godot change.
