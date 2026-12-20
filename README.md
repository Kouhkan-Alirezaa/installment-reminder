# Installment Reminder | یادآور اقساط

An offline Android app for tracking monthly loan installments in Persian. It uses the Jalali calendar, displays amounts in tomans, and reminds you about outstanding installments until they're marked paid.

**[Install the official Android app from Cafe Bazaar](https://cafebazaar.ir/app/com.local.installmentreminder)** · Android 8 (API 26) or newer

## What it does

- View all, paid, and outstanding installments for the current Jalali month. The dashboard groups installments by due date in the Asia/Tehran time zone.
- Add a loan with a Jalali date picker. Update the amount of unpaid installments without changing amounts already recorded as paid.
- Set global or per-loan reminders daily, every 12 hours, or every 3 hours. Shorter intervals can include nighttime notifications.
- Use the app offline with a Persian right-to-left interface and light, dark, or system appearance.

The app stores records locally with Room. It has no account, server, or telemetry. Depending on Android permissions and battery settings, reminders may be delayed or suppressed.

## Build from source

This source snapshot is app version **1.4.0**. Open the repository in Android Studio with JDK 17, Android SDK Platform 35, and Build Tools 35.0.0, or run:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

On Windows use `gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/`. It uses a different signing key and isn't an update for an existing Cafe Bazaar installation. Use Cafe Bazaar for the signed distribution. Production signing files and user data are not included here.

The Kotlin app uses Jetpack Compose, Room, WorkManager, and Android alarms. JVM tests cover the Jalali calendar, monthly filters, and installment and reminder rules. Device tests are provided separately under `app/src/androidTest/`.

See the [Persian product specification](docs/PRODUCT_SPEC_FA.md) for design context and [third-party notices](THIRD_PARTY_NOTICES.md) for attribution.

## فارسی

یادآور اقساط یک اپ اندرویدی فارسی و آفلاین برای مدیریت وام‌ها و یادآوری سررسیدهاست. داشبورد ماه شمسی، تقویم انتخاب سررسید، یادآوری تا زمان پرداخت و حالت تاریک دارد. برای نصب نسخهٔ رسمی به [کافه‌بازار](https://cafebazaar.ir/app/com.local.installmentreminder) مراجعه کنید.
