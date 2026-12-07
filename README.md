# Wallpaperer

Android app for real-time generative animated wallpapers.

## Current wallpaper

**Neon Fluid** — a continuously evolving abstract neon shader, rendered locally on the device.

### Current scope

- Native Kotlin Android application.
- Android Live Wallpaper service.
- OpenGL ES 2.0 fragment shader; no video files, network access, or runtime AI.
- Launcher-page parallax support.
- Rendering pauses while Android hides the wallpaper.
- Palette, speed, and intensity customization.
- Minimum Android version: Android 8.0 (API 26).

### Build

Open this repository in Android Studio, let Gradle sync, then run the `app` configuration on a device.

The app intentionally keeps a single polished wallpaper. New animations will be designed and evaluated independently before being added to the collection.
