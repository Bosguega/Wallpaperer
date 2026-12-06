# Wallpaperer

Android app for real-time generative animated wallpapers.

## First milestone: Neon Fluid

A minimal native Android live wallpaper that renders a continuously evolving neon-fluid shader locally on the device.

### Current scope

- Native Kotlin Android application.
- Android Live Wallpaper service.
- OpenGL ES 2.0 fragment shader; no video files, network access, or runtime AI.
- Rendering pauses while Android hides the wallpaper.
- Minimum Android version: Android 8.0 (API 26).

### Build

Open this repository in Android Studio, let Gradle sync, then run the `app` configuration on a device.

The app currently contains one wallpaper: **Neon Fluid**. The gallery and customization controls are intentionally postponed until the rendering is validated on a real device.

### Development priorities

1. Validate visual quality and stability on a mid-range phone.
2. Measure battery use and frame pacing; reduce rendering work when appropriate.
3. Add a lightweight wallpaper catalog/preview.
4. Add user-facing controls only after the first wallpaper is reliable.
