# Live

A zero-network, privacy-hardened native Android app built to break multi-hour phone doomscrolling, anchor mornings and nights in Scripture, and redirect intercepted urges into real-world living.

Built with **Kotlin + Jetpack Compose + Material 3 + Room + DataStore + CameraX/ZXing**, tailored for Android 13–15 including dedicated **Infinix XOS** background-survival engineering.

## Core Architecture

- **Zero-Network Privacy Guarantee:** `AndroidManifest.xml` intentionally omits `android.permission.INTERNET`. The Android OS kernel itself enforces that zero Accessibility data, URLs, usage history, or prayer reflections can ever leave your device.
- **3-Tier Layered Defense:**
  1. **Always-On Surgical Short-Form & Browser Loophole Killer:** Exits YouTube Shorts, Instagram Reels/Explore (keeping DMs usable), Facebook Reels, Snapchat Spotlight, TikTok/Reddit/X feeds, and mobile browser `/shorts`, `/reels`, and social domains.
  2. **Shared Daytime Doomscroll Budget + Guided Detox Ramp:** One shared budget across distracting apps (stops app-hopping), tapering week-by-week (`3h → 2h → 1h → 30m`) with escalating breathing + Scripture pauses and deliberate `2m / 5m / 10m` micro-sessions.
  3. **Hard Blackout Schedules:** Overnight-safe Bedtime Wind-Down, Morning Guard, and Focus blocks.
- **"First & Last" Christian Faith Loop:** Morning Word Gate lifts morning restrictions via *either* tracked Bible app reading (YouVersion, Blue Letter Bible, Olive Tree, Dwell, Logos, ESV, etc.) or Physical Bible reading (wall-clock offline timer + printable Bible Bookmark QR + 1-line prayer/reflection log).
- **"Live Instead" Replacement Loop:** Every pause and block screen surfaces time-matched offline micro-actions and tracks Redirect Wins and Hours of Life Reclaimed.
- **Ironclad Solo Vault:** Instant rule tightening, mandatory 24-hour cooldown for loosening rules, narrowly scoped Settings/Uninstall tamper shield (with an immutable Safety Allowlist for Phone, Emergency, Contacts, SMS, Maps, Clock, Launcher, and your Bible app), and printable offline Room Anchor / Bible Bookmark QR cards (+ optional NFC tag support).

## Build & Install

Requires **JDK 17+** and **Android SDK 35**.

```bash
# Run all 59 unit & security invariant tests
./gradlew testDebugUnitTest

# Build R8-minified Release APK (2.8 MB)
./gradlew assembleRelease

# Install via USB (skips Android 13/14 sideload Restricted Settings guard)
adb install -r app/build/outputs/apk/release/app-release.apk
```
