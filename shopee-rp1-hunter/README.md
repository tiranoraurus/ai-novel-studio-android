# Shopee Rp1 Hunter (Android)

Standalone Android app module for personal use. This project is isolated on the `shopee-rp1-hunter` branch and under `shopee-rp1-hunter/`; it does not modify the AI Novel Studio application source.

## Current MVP
- Indonesian-language Android interface.
- Local product watchlist stored on-device using SharedPreferences.
- Accepts Shopee product links and opens them with Android's normal app-link handling.
- Records a manually verified product price and a manually verified final payable total.
- Keeps the two Rp1 targets distinct:
  1. Item price exactly Rp1 (shipping separate).
  2. Final payable amount exactly Rp1 (shipping and fees included).

## Important limitations
This MVP does **not** scrape Shopee, automatically discover all Flash Sale items, monitor stock in the background, or read account/voucher data. Those functions require a documented, authorized data source or official integration. No Shopee password, OTP, or session cookie is collected. Purchases remain under the user's manual control.

## Build
GitHub Actions workflow: `.github/workflows/shopee-rp1-hunter-android.yml`

Build command from this directory:
```bash
gradle assembleDebug
```

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

The Android SDK setup in the workflow uses the SDK already present on GitHub's Ubuntu runner.
