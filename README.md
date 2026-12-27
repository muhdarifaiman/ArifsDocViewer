# ArifsDocViewer

A minimal, native Android document viewer, light editor, and offline PDF toolkit built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive**.

## Features
- **Document Viewers & Light Editors**: PDF, Word (`.docx`), Excel/CSV (`.xlsx` / `.csv`), and PowerPoint (`.pptx`).
- **Pro PDF Annotation Studio**: Pen, straight-line highlighter, shapes, redaction boxes, styled text boxes, vector signatures, image stamps, swipe-to-erase, full Undo/Redo, and 2-finger zoom & pan while annotating.
- **PDF Tools**: Merge, Split, Compress, Organize/Reorder/Delete pages, Watermark, Protect/Unlock, Images to PDF, Scan to PDF, Office to PDF, and On-Device OCR.
- **Self-Hosted In-App APK Updates**: Automatically checks GitHub Releases (`version.json`) on startup and on demand via **Settings → Check for Updates**, downloads the APK with live progress, handles Android's "Allow from this source" flow, and launches the system package installer.

## Automated Releases (GitHub Actions)
Pushing any `v*` tag (e.g., `git tag v3.2 && git push origin v3.2`) runs [`.github/workflows/release.yml`](.github/workflows/release.yml), which:
1. Sets up JDK 21 and decodes `KEYSTORE_BASE64` (if configured).
2. Builds the release APK via `./gradlew assembleRelease`.
3. Renames the output to `app-release.apk` and generates `version.json` from `app/build.gradle.kts`.
4. Publishes both `app-release.apk` and `version.json` to GitHub Releases.

### Required GitHub Repository Secrets (for Release Signing)
Configure these under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`base64 -w 0 release.jks`)
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Signing key alias
- `KEY_PASSWORD`: Signing key password

See [`version.json.example`](version.json.example) for the self-hosted update manifest schema.
