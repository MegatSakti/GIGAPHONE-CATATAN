# GigaPhone SeaBank Bridge

The Android project listens only to SeaBank notifications from package
`id.co.bankbkemobile.digitalbank`. That package ID was verified against the SeaBank Google Play listing.
The listener extracts a valid amount, direction, timestamp, and a short description; it never stores the
notification body. Ambiguous notifications show a local “Perlu Review” notice and are not uploaded.

## Backend setup

1. Apply `supabase/migrations/20261212130000_seabank_bridge.sql` to the existing Supabase project.
   The migration adds device-token hashes and pending-mutation rows; it does not modify `app_state`.
2. Configure these Vercel environment variables for the API functions:
   - `SUPABASE_URL`
   - `SUPABASE_PUBLISHABLE_KEY` (or `SUPABASE_ANON_KEY`)
   - `SUPABASE_SERVICE_ROLE_KEY`
3. Keep `SUPABASE_SERVICE_ROLE_KEY` server-only. Never add it to `supabase-config.js`, web assets,
   Android build configuration, or the APK.
4. Deploy the web app and API functions after applying the migration. In GigaPhone, sign in and open
   **Pengaturan → Android SeaBank Bridge → Buat Token Perangkat**.

## Android pairing and build

1. Open `android-bridge/` in Android Studio with JDK 17 and Android SDK 35 installed, then sync Gradle.
2. Build the debug APK with `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug`
   on macOS/Linux. The output is `app/build/outputs/apk/debug/app-debug.apk`.
3. Paste the one-time token from GigaPhone into GigaPhone Bridge. The token is stored using
   `EncryptedSharedPreferences` backed by Android Keystore.
4. Grant notification permission and enable **SeaBank GigaPhone Bridge** in Android's Notification
   Access settings. Only the SeaBank package is accepted by the listener.
5. To revoke access, use **Cabut** in GigaPhone's connected-device list. The local token can then be
   removed by clearing the Android app's storage.

## Behavior and verification checklist

- Valid notifications are queued in Room before upload. WorkManager retries when a network is available;
  the API uses a unique idempotency key to prevent duplicate server rows.
- The notification action **Input ke GigaPhone** opens the HTTPS form only after the user taps it.
- The form prefills amount, SeaBank, date, and extracted description. Transaction type must be selected
  and reviewed manually. A non-zero customer fee is accepted only for `Tarik Tunai`, matching the
  existing GigaPhone profit and balance calculation. Saving is explicit and requires confirmation.
- Verify incoming and outgoing samples, unknown messages, action navigation, fee entry, duplicate
  delivery, offline queue/retry, and app restart on a real device before treating the Bridge as ready.

The source project builds successfully and has passed parser unit tests. Real-device notification,
offline, and action-button testing is still required before declaring the Bridge fully verified.
