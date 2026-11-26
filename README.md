# Toolbox: 180+ Tools & Utility

An all-in-one utility app for Android with more than 170 tools in over 20 categories, built with Kotlin and Jetpack Compose. Most tools run on the device, so your files stay on your phone.

[![Get it on Google Play](https://img.shields.io/badge/Google%20Play-Download-3DDC84?logo=google-play&logoColor=white)](https://play.google.com/store/apps/details?id=com.toolbox.utilities)

## What it does
| Area | Examples |
|---|---|
| PDF | Merge, split, reorder, rotate, crop, compress (including to a target size), password protect, watermark, sign |
| Files and media | Image, audio and video converters, trim, merge and compress; ZIP, 7z, tar.gz and RAR archive tools |
| DOCX | Edit Word files: find and replace, clean up, convert |
| Scan and QR | Document scanner to PDF, QR and barcode scan and generate, business-card OCR |
| Smart (on-device ML Kit) | Text recognition, background removal, image labelling, object and face detection, translation, language detection |
| Utilities | Unit converters and calculators, colour tools, text tools, password generator, developer tools (JSON, hashes, UUIDs) |
| Business and career | Invoicing and money tools, résumé and job tracking, timers, trackers and journals |
| Creator and design | Content tools for creators, colour, typography and writing generators |

Other features: a searchable home screen, tool history, light animations, secure notes stored with Android Keystore encryption, and a Pro tier (about 70 tools) through Google Play Billing with monthly, yearly and lifetime options. The remaining tools are free.

## How it is built
- **Language and UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Tool framework:** each tool is declared with a small spec (inputs, then a `run` function, then a result), so a new tool is a registry entry plus one implementation
- **PDF and files:** pdfbox-android, Android `PdfRenderer`, commons-compress, junrar
- **Media:** AndroidX Media3 Transformer, CameraX
- **On-device AI:** ML Kit (barcode, text recognition, document scanner, segmentation, vision, translation)
- **Data and security:** DataStore, AndroidX Security (encrypted preferences), Biometric
- **Billing:** Google Play Billing
- **Tests:** unit tests for the tool registry and core logic

```
app/src/main/java/com/toolbox/utilities
├── MainActivity.kt, ToolboxApp.kt
├── model/        Tools.kt (every category and tool, free or Pro)
├── navigation/   NavGraph (routes, bottom bar, Pro gate)
├── billing/      BillingManager
├── data/         preferences and history
├── tools/        framework and one package per category (pdf, image, media, docx, archive, qr, ocr, ...)
└── ui/           home, search, settings, paywall, history, generic tool screen, theme
```

## Build it yourself
1. Open the folder in Android Studio (JDK 17).
2. Let Gradle sync, then run on a device or emulator with Google Play services (Android 8.0 / API 26 or newer). The ML Kit document scanner and billing need Play services.

## Author
**Prince Oppong**, software and web developer and tech educator.
[Portfolio](https://princeoppong.safeoddsfootballtips.com/) · [LinkedIn](https://www.linkedin.com/in/ohenebaoppong/)
