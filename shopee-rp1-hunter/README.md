# Shopee Rp1 Hunter (Android)

## Version 0.5.0
- Multiple product targets stored locally on the phone.
- Optional date and time for each product promotion.
- Android notifications at user-entered times; schedules are restored after device reboot.
- Tapping a notification opens the saved product link.
- Previous saved product data remains readable; schedule is optional.
- Separate manual checks for item price Rp1 and final payable total Rp1.

## Privacy and separation
The app is isolated on branch `shopee-rp1-hunter` and under `shopee-rp1-hunter/`. It does not change AI Novel Studio on `main`. Product records and schedules are stored locally. The app does not collect Shopee passwords, OTPs, session cookies, or read private account/voucher data.

## Important limitations
This is a scheduled watchlist and quick-launch assistant, not an automatic Shopee scanner. It does not discover Flash Sale campaigns, read live prices or stock, inspect personal vouchers, verify checkout eligibility, or buy items. The user must share or enter product links and promotion times, verify prices and final checkout totals in Shopee, and manually confirm purchases. Android battery controls and notification permissions may affect delivery. Notifications are scheduled with Android's inexact allow-while-idle alarm and are not guaranteed at the exact second.

## Build
GitHub Actions workflow: `.github/workflows/shopee-rp1-hunter-android.yml`
Build command: `gradle assembleDebug`
APK output: `app/build/outputs/apk/debug/app-debug.apk`
