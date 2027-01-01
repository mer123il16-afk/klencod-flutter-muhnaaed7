# HIND — Smart Action Assistant

Android assistant that lists launchable apps with their real installed icons, guides the user to enable its Accessibility Service, and can attempt one-shot text entry into a visible editable field in the selected app after explicit confirmation.

## Permission setup
1. Install and open HIND.
2. Tap **تفعيل صلاحية HIND**.
3. In Android Accessibility settings, open HIND and enable the service.
4. Accept Android's confirmation dialog, return to HIND, and verify the green enabled status.

## Current capabilities and limits
- Lists launchable apps using Android's package manager and displays each installed app icon.
- Detects common targets such as ChatGPT and YouTube when installed.
- Creates a local rule-based execution plan and extracts a text prompt/search phrase.
- Opens the selected app and attempts to fill a visible editable field for up to 30 seconds.
- Never automatically taps Send, Agree, Purchase, or other confirmation controls.
- App layouts vary; some apps do not expose editable fields to Accessibility, so manual selection/typing may still be needed.
- The planner is local rule-based logic, not a large language model. It does not create a football game itself; it can place a request into ChatGPT for ChatGPT to respond to.

## Build
Requires JDK 17, Android SDK 35, and Gradle 8.9. GitHub Actions workflow builds `:app:assembleDebug` and uploads the APK artifact.
