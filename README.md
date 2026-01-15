# Screen Off On Phone Call (proximity sensor and calls fix)

An Android application that automatically turns off the screen during an active phone call.

## Why is this needed?

This app is useful if your phone has a **broken proximity sensor**. Normally, this sensor automatically turns off the screen when you bring the phone to your ear during a call, preventing accidental button presses with your ear or cheek.

## How does it work?

The app uses [Shizuku](https://shizuku.rikka.app/) to access the system API `PowerManager.goToSleep()`, which allows programmatically turning off the screen.

### Architecture

```
┌─────────────────────────────────────────────────────────┐
│  Screen Off On Phone Call                               │
│                                                         │
│  ┌───────────────────┐    ┌───────────────────────────┐ │
│  │  CallStateService │───▶│  ScreenOffUserService     │ │
│  │  (Foreground)     │    │  (Shizuku UserService)    │ │
│  │                   │    │                           │ │
│  │  PhoneStateListener    │  IPowerManager.goToSleep()│ │
│  └───────────────────┘    └───────────────────────────┘ │
└─────────────────────────────────────────────────────────┘
                    │
                    ▼
         ┌──────────────────┐
         │     Shizuku      │
         │  (shell/root)    │
         └──────────────────┘
```

## Requirements

- Android 8.0+ (API 26+)
- [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) installed and running
- Shizuku started via ADB or root

### Installing Shizuku

1. Download Shizuku from [Google Play](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) or [GitHub](https://github.com/RikkaApps/Shizuku/releases)
2. Start Shizuku using one of these methods:
   - **Via ADB** (without root): connect your phone to a computer and run the command from the Shizuku app
   - **Via root**: if you have root access, Shizuku will start automatically
   - **Wireless Debugging** (Android 11+): can be started directly on the phone without a computer

## Usage

1. Install and start Shizuku
2. Install Screen Off On Phone Call
3. Open the app and grant permissions:
   - Shizuku permission (tap "Request Shizuku Permission")
   - Permission to read phone state
4. Tap "Connect Service"
5. Tap "Enable Monitoring"

Now when you answer a call, the screen will automatically turn off.

## Building

```bash
./gradlew :app:assembleDebug
```

The APK will be at `app/build/outputs/apk/debug/app-debug.apk`

## Permissions

- `READ_PHONE_STATE` - to monitor call state
- `FOREGROUND_SERVICE` - for background service operation
- `FOREGROUND_SERVICE_PHONE_CALL` - foreground service type for Android 14+
- `POST_NOTIFICATIONS` - for service status notification
- `RECEIVE_BOOT_COMPLETED` - for auto-start after reboot

## License

Apache 2.0

## Acknowledgements

- [Shizuku](https://github.com/RikkaApps/Shizuku) by RikkaApps
- [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
