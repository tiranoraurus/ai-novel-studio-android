# Shopee Rp1 Hunter (Android)

## Version 0.4.0
- Shows separate exact-match results for the manually recorded item price (Rp1) and final payable total (Rp1).
- Clearly marks missing price checks as not yet verified; it does not infer or fetch checkout prices.

## Version 0.3.0
- Adds a button to launch the installed Shopee Android app (`com.shopee.id`).
- The user's existing login session remains inside Shopee; this app does not inspect login state or read private account data.
- Keeps product handoff through Android Share and manual product/total price recording.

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
This version does **not** automatically search all Shopee Flash Sale products, scrape Shopee, monitor stock in the background, read account/voucher data, detect whether the user is logged in, or verify the checkout total. Shopee Open Platform documentation found during research primarily describes seller/shop integrations and does not establish buyer-account access to personal Flash Sale or voucher data. Any future account authorization must use an approved Shopee flow and explicitly granted scopes. The app will not collect passwords, OTPs, or session cookies. Those capabilities require a documented, authorized data source or official integration. No password, OTP, or session cookie is collected. Purchases remain under the user's manual control.

## Build
GitHub Actions workflow: `.github/workflows/shopee-rp1-hunter-android.yml`

Build command:
```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`
