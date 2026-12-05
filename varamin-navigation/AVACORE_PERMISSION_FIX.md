# AvaCore Persian TTS engine patch

The navigation build explicitly connects to package `com.github.opscalehub.avacore.debug`.
The accompanying workflow builds AvaCore's upstream source with its TTS service declared
exported and without the invalid `BIND_TEXT_TO_SPEECH_SERVICE` binding requirement.
The debug application ID uses AvaCore's existing `.debug` suffix, so it can be installed
beside the original AvaCore package. The Persian Piper model and Sherpa-ONNX assets are
bundled into that engine APK; synthesis is on-device and offline.

Upstream source: https://github.com/PlayFoundryHQ/AvaCore
AvaCore is GPL-3.0-or-later; its upstream source and license remain applicable.

CI follow-up: Android SDK installer uses only published SDK packages (platforms;android-34 and build-tools;34.0.0), not the removed legacy 'tools' package.
