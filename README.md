# T20MCQ Android App (Kotlin + Jetpack Compose + Full Offline Mode)

Official native Android application for **[t20mcq.com](https://t20mcq.com/)**, designed to share the **exact same database, users, courses, and Admin Panel** without modifying a single file in `bdrosan/t20mcq_new`.

## Highlights
- **Single Account (One Login / Register):** Sign in or register with Email or BD mobile number (`01XXXXXXXXX`), 100% synced with `t20mcq.com`.
- **Full Offline Mode (Room SQLite):**
  - Download any unlocked **MCQ Chapters, Full Subjects, Study Notes, Model Tests, Question Banks, and Blogs** for 100% offline study.
  - Take **Model Tests** and build randomized **Custom Self Tests** completely offline with local timer, `-25%` negative marking, instant grading, explanations, bookmarks, and saved offline attempt history.
- **Online-Only Real-Time Modules:**
  - **Live Exams:** Server-synced countdown timer, `FLAG_SECURE` screenshot blocking, instant submission, published results & Merit List.
  - **Course Purchase:** Browse packages and enroll via bKash / Nagad on `t20mcq.com`.
- **Cloud APK Build (Zero Local Android Studio Required):**
  - GitHub Actions automatically verifies the PHP API syntax, runs JUnit unit tests, and compiles a downloadable **`T20MCQ-Android-APK`** on every push.

## Quick Setup
1. **Upload Mobile API to cPanel (1 minute):** Upload the `mobile-api/` folder into your `t20mcq.com` web root (`public_html/mobile-api/`). See [mobile-api/README.md](mobile-api/README.md).
2. **Download APK from GitHub Actions:** Open the **Actions** tab on this repository → click the latest green run → download **`T20MCQ-Android-APK`** → install on your Android phone.
