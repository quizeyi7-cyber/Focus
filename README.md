# 🌲 Focus — Living Focus Tree Sanctuary & Biometric App Shield

**Focus** is a native Android deep-work and study sanctuary built with **Kotlin** and **Jetpack Compose (Material 3)**. It combines a **Living 5-Stage Focus Tree**, a **Strict Anti-Tamper App Shield**, **Call-Safe Do Not Disturb**, and **On-Device 3D Biometric Peer Face Unlock** to help students and professionals eliminate digital distractions.

---

## ✨ Key Features

- **🌱 Living 5-Stage Focus Tree (`Seed → Sprout → Sapling → Young Tree → Fully Grown`)**:
  - Watch your Focus Tree grow in real time with dynamic day-to-night sky transitions, gentle wind sway, fireflies, and falling leaves.
  - Leaving early or giving up causes the tree to wither; completing your timer adds a healthy tree to your **Personal Forest**.
- **⏱️ Direct Hours & Minutes Timer Control**:
  - Clean `-` / `+` buttons for **Hours** (`00–12`) and **Minutes** (`00–59`) plus direct numeric keyboard input on the main screen.
- **🛡️ Strict Anti-Tamper App Shield (120 FPS Smooth List)**:
  - Blocks all distracting apps, system Settings, notification shade pull-downs, and split-screen bypasses while your Focus session is active.
  - Whitelist essential study apps (e.g., Calculator, PDF reader, Dictionary) from the **Shield** tab.
  - Incoming and ongoing phone calls are always allowed so you never miss an urgent call.
- **👤 Deep 3-Angle Face Biometric Guard & Peer Unlock**:
  - Enrolls the **Owner's Face** across 3 angles (7 multi-sample craniofacial + 2D spatial wavelet templates) 100% offline on-device.
  - During an active Focus lock, if an emergency arises, **Peer Face Unlock** verifies a *different real person* (friend, parent, or study partner) with active liveness (blink + 3D head turn) while blocking the Owner's face (including partial hand/finger occlusion attempts).
- **📊 Forest Insights & Study Tasks**:
  - Track your **Personal Forest** (Healthy vs. Withered trees), daily streak, 7-day focus minutes bar chart, shielded distraction attempts, and Pomodoro task progress.
- **🎨 5 Curated Glass Themes & Multi-Device Adaptive Layout**:
  - Choose between **Obsidian Violet**, **Emerald Forest**, **Midnight Ocean**, **Sunset Amber**, and **Arctic Frost (Light Glass)**.
  - Optimized for compact phones, standard phones, foldables, and large tablets.

---

## 📱 How to Use the App

### 1. First-Time Setup & Permissions
1. Open **Focus** and grant the core protection permissions on the onboarding checklist:
   - **Camera**: Required for on-device Owner Face enrollment and Peer Face Unlock.
   - **Usage Access**: Detects when a blocked app is opened during an active Focus timer.
   - **Display Over Other Apps**: Displays the instant Focus Sanctuary Shield over blocked apps.
   - **Accessibility Guard**: Prevents bypassing the timer via Settings, recent apps, or the notification shade.
   - **Call-Safe Do Not Disturb & Device Admin**: Silences app notification chimes (while keeping phone calls audible) and blocks uninstallation while a session is locked.
   > **Android 13+ Restricted Settings Tip**: If Android shows *"Restricted Setting"* when enabling Accessibility Guard, open **Settings → Apps → Focus**, tap the **⋮ (top-right menu)**, and tap **Allow restricted settings**, then return to Accessibility to turn on Focus Guard.
2. Complete the **Deep 3-Angle Owner Face Scan** (*Look Straight → Turn Left → Turn Right*). All biometric templates are stored locally on your device and never leave your phone.

### 2. Starting a Focus Session
1. On the **Focus** tab, set your desired **Hours** and **Minutes** using the `-` / `+` buttons or by tapping the numbers to type directly with your keyboard.
2. Optionally select an active study goal or toggle **Pomodoro Rhythm** (`25m Focus / 5m Rest`).
3. Tap **Plant Seed & Lock Focus**.
4. Your Focus Tree begins growing, and the live **Countdown Notification** displays your tree stage, percentage grown, remaining time, and blocked distraction counter.

### 3. Allowing Essential Study Apps
- Open the **Shield** tab before starting a session to toggle individual apps between **Blocked** and **Allowed**, filter by category (*Study, Social, Video, Games, Browser*), or tap **Block All Apps** in one tap.

### 4. Emergency Unlock (During Active Lock)
- Tap **Emergency Early Unlock** on the Active Focus screen:
  - **Peer Face Scan**: Hand your phone to another person (friend or family member). They look straight, blink, and turn their head to unlock the session. If the Owner's face is detected, unlock is blocked.
  - **60-Second Mindful Wait + 6-Digit Challenge**: Wait 60 seconds and enter the randomized 6-digit confirmation code (withering the current tree).

---

## 📦 How to Get the Final APK & Publish on GitHub

### Option 1: Export APK or Push to GitHub Directly from AI Studio
1. In the top-right corner of **Google AI Studio**, open the **Settings / Export** menu:
   - **Download APK / AAB**: Click **Generate APK** (or download `.build-outputs/app-debug.apk` from the file explorer) to install directly on your Android phone.
   - **Push to GitHub**: Click **Push to GitHub** (or **Export ZIP**) to create or update your public GitHub repository in one click.

### Option 2: Automated APK Builds via GitHub Actions (Included!)
This repository includes a pre-configured GitHub Actions workflow at `.github/workflows/build-apk.yml`.
1. Create a new **Public** repository on [GitHub](https://github.com/new) (for example, `focus-android`).
2. Push this project to your GitHub repository:
   ```bash
   git init
   git add .
   git commit -m "Initial release of Focus Android app"
   git branch -M main
   git remote add origin https://github.com/<your-username>/focus-android.git
   git push -u origin main
   ```
3. On GitHub, open the **Actions** tab in your repository:
   - The **Build Focus APK** workflow runs automatically on every push.
   - Once the workflow finishes (green checkmark), scroll down to **Artifacts** and click **`Focus-APK`** to download your ready-to-install `app-debug.apk`.

### Option 3: Publish a Public GitHub Release for Users to Download
To make your APK publicly downloadable on your repository's main page:
1. Go to your GitHub repository and click **Releases → Create a new release** (on the right sidebar).
2. Click **Choose a tag**, type `v1.0.0`, and click **Create new tag: v1.0.0 on publish**.
3. Set the Release Title to **`Focus v1.0.0 — Living Focus Tree & Biometric App Shield`**.
4. Drag and drop your built `app-debug.apk` (renamed to `Focus-v1.0.0.apk`) into the **Attach binaries** box.
5. Click **Publish release**. Anyone visiting your public GitHub repository can now download and install `Focus-v1.0.0.apk` directly on their Android device!

### Option 4: Local Command-Line Build
If you clone the repository to your computer with Android SDK & JDK 21 installed:
```bash
gradle :app:assembleDebug
```
The compiled APK will be generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```
