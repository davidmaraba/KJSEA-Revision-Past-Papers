# KJSEA Revision (Android)

An offline-first Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Hilt**, **Room**, **DataStore**, **Retrofit/OkHttp**, **WorkManager**, and Android's built-in **PdfRenderer** for preparing for the Kenya Junior School Education Assessment (KJSEA).

## Features

- **Server-driven catalogue**: Fetches `https://kjsea.jorabtravel.com/catalog.json` over HTTPS with HTTP `ETag` / `Last-Modified` conditional caching, schema validation, and local Room persistence.
- **Offline-first reading**: Renders cached catalogue immediately on launch; streams PDFs for reading and downloads them reliably in the background via `WorkManager` with `.tmp` staging, `Content-Length` & `%PDF-` header validation, atomic rename, retry, and startup reconciliation.
- **Clear document separation**: Displays Question Papers and Marking Schemes as separate actions; omits missing document types instead of showing broken buttons.
- **Integrated PDF viewer**: Vertical scrolling, pinch-to-zoom, double-tap zoom, jump-to-page, Share via `FileProvider`, Bookmark, Download, and quick switching to the companion Marking Scheme / Question Paper. Zero ads inside the PDF canvas.
- **Local search, Saved & Downloads**: Fast local-only search (queries are never sent to a server), persistent bookmarks independent of downloads, bounded recently viewed history (last 20 items), and storage management with single-file and clear-all confirmation.
- **Themes & compliance**: System/Light/Dark themes, accessible icon + text status indicators, HTTPS-only network security config, independent-app disclaimer with KNEC & Ministry of Education reference links, and UMP consent + child-directed AdMob configuration behind build-type flags.

## Live Catalogue Schema

See [docs/CATALOG_SCHEMA.md](docs/CATALOG_SCHEMA.md) for the verified schema served by `https://kjsea.jorabtravel.com/catalog.json`.

## Release Checklist Before Play Store Upload

1. Replace `manifestPlaceholders["ADMOB_APP_ID"]` and `release` `ADMOB_BANNER_UNIT_ID` / `ENABLE_ADS` in `app/build.gradle.kts` with verified production IDs (or keep ads disabled).
2. Confirm redistribution permissions and source attribution for all hosted PDFs.
3. Publish the live privacy policy at `https://kjsea.jorabtravel.com/privacy-policy` and update the Play Console Data safety and Families declarations.
4. Configure release signing in a local keystore (never commit credentials).

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```
# KJSEA-Revision-Past-Papers
