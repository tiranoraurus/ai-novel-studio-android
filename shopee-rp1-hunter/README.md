# Shopee Rp1 Hunter (Android)

Standalone Android app for personal use. The app is isolated on the `shopee-rp1-hunter` branch and under `shopee-rp1-hunter/`; it does not modify AI Novel Studio source on the main branch.

## Version 0.2.0
- Indonesian-language Android interface.
- Local product watchlist stored on-device using SharedPreferences.
- Accepts a product URL shared from Shopee or a browser through Android's Share menu.
- Validates that the shared or manually entered URL uses a Shopee domain.
- Opens saved product links using Android's normal app-link handling.
- Records a manually verified item price and final payable total.
- Keeps two separate Rp1 targets: item price Rp1 with shipping separate, and final payable total Rp1 including shipping/fees.

## Limitations and safety
This version does **not** automatically search all Shopee Flash Sale products, scrape Shopee, monitor stock in the background, read account/voucher data, or verify the checkout total. Those capabilities require a documented, authorized data source or official integration. No password, OTP, or session cookie is collected. Purchases remain under the user's manual control.

## Build
GitHub Actions workflow: `.github/workflows/shopee-rp1-hunter-android.yml`

Build command:
```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`
