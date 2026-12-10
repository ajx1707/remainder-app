# DAYBLOCK Native Android App (Kotlin + Jetpack Compose · 120Hz/144Hz)

Native Android version of DAYBLOCK built with **Jetpack Compose**, recreating the exact Warm Pastel Neo-Brutalist UI while running at your phone's full **90Hz / 120Hz / 144Hz** display refresh rate with native `AlarmManager` exact background alarms and **Supabase Real-Time** sync.

## 1. Supabase Setup (Real-Time Database)
1. Go to [supabase.com](https://supabase.com) → **New Project** (free tier).
2. Open **SQL Editor → New Query**, paste the contents of `../supabase/schema.sql`, and click **Run**.
3. Go to **Project Settings → API** and copy:
   - **Project URL** (`https://xxxx.supabase.co`)
   - **anon public** key (`eyJhbGci...`)
4. Either:
   - Paste them into `app/src/main/java/com/dayblock/app/config/SupabaseConfig.kt` **before** building the APK (recommended so it connects automatically!), **or**
   - Tap the `LOCAL` pill inside the app → paste them in **Supabase Real-Time Sync**.

## 2. Building the APK (Choose Either Option)

### Option A: Android Studio (On Your Windows PC)
1. Download & install **Android Studio** from [developer.android.com/studio](https://developer.android.com/studio).
2. During setup, let it install the **Android SDK** (API 35) and **Java/JDK** automatically.
3. Click **Open** and select this `android-native` folder (`c:\Users\ajith\OneDrive\Documents\reminder-app\android-native`).
4. Wait for **Gradle Sync** to finish (bottom progress bar).
5. In top menu: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. Click **locate** in the popup to get `app/build/outputs/apk/debug/app-debug.apk`, copy it to your phone, and install!

### Option B: Cloud Build via GitHub Actions (Zero Local Install)
1. Push the `reminder-app` folder to a GitHub repository.
2. Open the **Actions** tab → **Build DAYBLOCK Android APK** → **Run workflow**.
3. Download the `DAYBLOCK-debug-apk` artifact zip and install `app-debug.apk` on your phone.
