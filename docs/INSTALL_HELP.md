# In-App Update & Google Play Protect Guide

## Why Play Protect May Show "App scan recommended"

Updates installed directly from GitHub Releases are **sideloaded APKs** installed outside the Google Play Store. When Android encounters a build version it has not scanned via Play Store distribution, Google Play Protect may display:

> **"App scan recommended"**  
> Buttons: **Scan app** or **Install without scanning**

This system prompt comes from Google Play Services / Play Protect on Android and **cannot be suppressed or bypassed from application code**.

## What To Do During Update Installation

1. In the app, tap **Continue** on the **Before You Install** sheet to open the Android package installer.
2. When Google Play Protect appears:
   - Tap **Scan app** to let Google scan the APK and then proceed (recommended), **or**
   - Tap **Install without scanning** to continue installation immediately.
3. If Android asks for *"Install unknown apps"* permission on a first update, allow it for **Vishal Nursery Cashmemo**, then return to complete the install.

## Optional Device & Distribution Notes

- **Play Protect Cloud Detection (per device):**  
  Open **Play Store > Profile icon > Play Protect > Settings (gear)** and turn on **Improve harmful app detection**. Allowing automatic cloud scanning can allow known signed APKs to be recognized automatically after initial scans, though Play Protect may still prompt periodically on new releases (not guaranteed).
- **Google Play "Limited Distribution" Registration (developer option):**  
  Google offers a free **Limited Distribution** Android developer account tier (supporting up to 20 registered devices without a government ID check) that allows registering an app package name and signing key with Google. However, Limited Distribution is a separate developer verification program outside sideloaded GitHub APKs and may not remove the sideload Play Protect scan prompt on every device.
