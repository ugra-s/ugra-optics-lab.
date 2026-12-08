# Ugra Optics Lab V1
Standalone Android 13+ test app. Application ID `com.ugra.optics` is independent of GIF2Sticker and Ugra Audio Lab.

## Build via GitHub
Create a new empty repository named `ugra-optics-lab`. Extract this ZIP and upload the contents at the repository root (not the outer folder). If GitHub skips `.github`, create `.github/workflows/build.yml` manually and paste the bundled workflow text. The workflow uses JDK 17, Gradle 8.13 and Android SDK 36; no FFmpeg or Compose dependencies. Download the APK from the successful Actions run's artifacts. Do not upload to an existing Ugra repository.

## Test
- Drag the lens across the grid and lettering. Check that actual background detail bends at its edges.
- Tap the lens to morph between circular and capsule shapes. Pull horizontally with two fingers to stretch; drag quickly to see elastic deformation.
- Adjust refraction, bevel thickness and chromatic dispersion. Choose a photo for an alternate background.
- Press Mic test and grant permission to drive the capsule's color response using microphone RMS amplitude. Stop mic or leave the activity to stop capture. No audio is stored or exported, and the app has no internet permission.
- Reset scene returns to the sample background and circular lens; the optical sliders retain their settings.

The shader samples a bitmap of the test scene, not other Android applications or the entire UI hierarchy. The inner stop lens adds an extra local optical displacement, not a second offscreen render. If shader compilation fails, the app shows a simple translucent fallback with a Shader unavailable label. Native build, AGSL compilation and device performance have not been verified in this environment. This is a lab, not a production integration.
