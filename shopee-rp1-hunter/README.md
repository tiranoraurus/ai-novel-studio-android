# Shopee Rp1 Hunter (Android)

## Version 0.6.0
- One product target per Flash Sale session and date.
- Supported daily sessions: 00.00, 12.00, and 20.00 (device local time).
- Add a product by sharing its Shopee link to the app or pasting the link manually.
- URL extraction accepts Shopee product links embedded in surrounding text and supported Shopee short-link domains.
- Product targets and schedules are stored locally on the phone.
- A local notification is scheduled five minutes before the selected session and again at its start; tapping it opens the saved product link.
- Schedules are restored after device reboot.
- Existing saved product entries remain readable; legacy price fields are retained for data compatibility but are no longer shown or used.

## Privacy and separation
The app is isolated on branch `shopee-rp1-hunter` and under `shopee-rp1-hunter/`. It does not change AI Novel Studio on `main`. Product records and schedules are stored locally. The app does not collect Shopee passwords, OTPs, session cookies, or private account/voucher data.

## Important limitations
This is a scheduled product launcher, not an automatic Shopee Flash Sale scanner or checkout bot. It does not discover campaigns, read live prices or stock, inspect personal vouchers, or place orders. The user must confirm product availability, checkout details, and payment in Shopee. Automated buyer-side actions may only be added if Shopee explicitly authorizes the integration in writing and provides the required official access. Android battery controls and notification permissions may affect delivery. Notifications use Android's inexact allow-while-idle alarm and are not guaranteed at the exact second.

## Build
GitHub Actions workflow: `.github/workflows/shopee-rp1-hunter-android.yml`
Build command: `gradle assembleDebug`
APK output: `app/build/outputs/apk/debug/app-debug.apk`
