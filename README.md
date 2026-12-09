# GigWake

GigWake is a 100% on-device Android app that wakes freelancers up when a real client message arrives at night on Fiverr, Upwork, Gmail, WhatsApp Business, or any selected app.

## Privacy and Stack
- Everything runs locally on your phone using Android `NotificationListenerService`, DataStore Preferences, and WorkManager.
- No server, no cloud database, no login, no API keys, and no `INTERNET` permission.
- Built in native Kotlin and Jetpack Compose (Material 3) with a free stack and cloud APK builds on GitHub Actions.

## How to Build the APK (GitHub Actions)
1. Push your changes to the `main` branch (or run **Build Debug APK** manually from the GitHub **Actions** tab).
2. Wait for the workflow (`./gradlew testDebugUnitTest assembleDebug`) to turn green.
3. Open the run summary, scroll down to **Artifacts**, and download **`gigwake-debug-apk`**.
4. Unzip the file and install `app-debug.apk` on your Android phone.

## First-Time Phone Setup
Open **GigWake** -> **Setup** tab and turn on all required steps:
1. **Read app notifications**: Allows GigWake to check incoming alerts locally.
   - *Android 13/14/15 tip for sideloaded APKs:* If Android greys out Notification Access with "Restricted setting", open Android **Settings -> Apps -> GigWake -> top-right 3 dots -> Allow restricted settings**, then come back and toggle Notification Access on.
2. **Show GigWake alerts**: Allows nightly status and alarm foreground notices.
3. **Wake your lock screen**: Allows the full-screen alarm to appear when your phone is locked.
4. **Run all night**: Disables battery optimization so Android does not stop GigWake overnight.
5. **Ring during Do Not Disturb** (optional): Lets client alarms bypass Do Not Disturb.

Next, open the **Apps** tab and select Fiverr (or Upwork, Gmail, WhatsApp Business).

## How to Test on Your Phone
1. **Full Alarm Test (anytime):** On the **Tonight** tab, tap **Test Alarm**. Check looping alarm sound volume ramp, spoken TTS alert, vibration, flashlight blinking, and press-and-hold (3 seconds) to stop.
2. **Word Filter Test:** Tap **Test Word Filter** on the **Tonight** tab. Run the **Client** preset (`Alarm will ring`) and the **Promo** preset (`Phone stays quiet`).
3. **Real App Test:** In **Settings**, turn on **Watch all day and night** temporarily, lock your phone, and send a test message from another account on your selected app. Confirm the full-screen alarm wakes the screen, a single tap does not stop it, and holding for 3 seconds stops the alarm and opens the app.
4. **Promo Ignore Test:** Verify promo notifications containing words like `discount`, `% off`, `promo`, or `sale` are logged in **History** as `Skipped (promo or filter)` without ringing.
5. **Reboot Test:** Restart your phone without reopening GigWake, then send a test message during armed hours to verify protection continues automatically.
