# ehLauncher

A personal Android home-screen launcher built around one thing: getting to any app fast.

## What it does

- **App drawer.** Your wallpaper behind an A to Z list of apps, with apps starting with a number or symbol (#) at the very top, and a search bar above the list.
- **Instant letter jump.** A letter strip on the right edge. Touch or drag on it and the list jumps to that letter with no scrolling animation, with a haptic tick and a big letter bubble. Letters with no apps are dimmed and jump to the next one that has apps.
- **Search on demand.** Opening the launcher or pressing Home never raises the keyboard. Tap the search bar to search, then press Enter to open the top match.
- **Fuzzy search.** Matches, best first: exact name, start of name, start of any word (`maps` → Google Maps), initials (`yt` → YouTube, `gm` → Google Maps), anywhere in the name, then letters in order.
- **Most-used first.** Every launch adds to an app's score, which halves every 7 days, so the list follows what you use now.
- **Instant open.** The app list is saved to disk and shown immediately on start, then refreshed in the background. It only re-reads the system list when an app is installed, updated or removed. Icons load per row and stay in memory.
- **Long-press** an app for App info or Uninstall.

## Build and install

GitHub Actions builds a debug APK on every push: open the latest **Build** run under Actions and download `ehLauncher-debug-apk`.

Locally, with the Android SDK installed:

```
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press Home and pick ehLauncher as the default home app (Settings → Apps → Default apps → Home app).

## Code map

| Path | What it is |
|---|---|
| `app/src/main/java/.../search/AppSearch.kt` | Matching, ranking and score decay. Pure Kotlin, unit tested. |
| `app/src/main/java/.../search/LetterIndex.kt` | Drawer order (# then A to Z) and the letter-to-position map behind the rail. Pure Kotlin, unit tested. |
| `app/src/main/java/.../ui/LetterRail.kt` | The right-edge letter strip: touch handling, bubble, haptics. |
| `app/src/main/java/.../data/AppRepository.kt` | Reads apps via `LauncherApps`, disk cache, change listener, icon cache, launching. |
| `app/src/main/java/.../data/UsageStore.kt` | Launch scores, stored in SharedPreferences. |
| `app/src/main/java/.../LauncherViewModel.kt` | Query state and the ranked result list. |
| `app/src/main/java/.../ui/LauncherScreen.kt` | The Compose UI. |

## Ideas next

- Hide, rename and pin apps from the long-press menu.
- Gestures (swipe down for notifications, double-tap to lock).
- Search contacts and settings from the same box.
