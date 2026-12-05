# Varamin Offline Navigation (separate project)

This is an isolated Android application; it does not modify the existing SnapFloat or VoiceClock app modules.

## Target
- Android 9 / API 28 and newer.
- Varamin city only for the first map package.
- Offline map rendering, Persian place search, offline car routing, and Persian offline voice guidance.

## Current status
This commit is only the buildable application shell. It is not a usable navigator yet: no map data, map renderer, routing graph, geocoder, or Persian speech model is bundled. Do not install or use this alpha as a navigation app.

## Implementation sequence
1. Obtain and clip OpenStreetMap road/place data to Varamin's city boundary.
2. Select and integrate an Android-compatible offline routing engine; validate route calculation on Android 9 before packaging.
3. Add offline map rendering and Persian place-name search.
4. Integrate a licensed Persian offline TTS model and test latency/memory on Samsung A20s.
5. Build and test a standalone APK, then publish the APK and source archive.

No network permission is included in the initial shell.
