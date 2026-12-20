# Gallery capstone sample and source map

This folder accompanies Module 19 and explains how the app's gallery capstones are organized in the supplied Test2(8) Android project.

## Project source map

~~~text
Test2/app/src/main/java/com/example/test/
├── MainActivity.kt
├── Quaternion.kt
├── VirtualArtGalleryView.kt
├── GLGalleryGeometry.kt
├── OpenGLGalleryRenderer.kt
├── OpenGLGallerySurfaceView.kt
├── BezierVase3D.kt
├── TexturedGalleryGeometry.kt
├── OpenGLTexturedGalleryRenderer.kt
├── OpenGLTexturedGallerySurfaceView.kt
├── FinalMuseumGeometry.kt
├── OpenGLFinalMuseumRenderer.kt
├── OpenGLFinalMuseumSurfaceView.kt
└── OpenGLVRCampusRenderer.kt

Test2/app/src/main/res/
├── layout/
│   ├── activity_main.xml
│   ├── fragment_art_gallery.xml
│   ├── fragment_opengl_gallery.xml
│   ├── fragment_textured_gallery.xml
│   └── fragment_final_museum.xml
├── layout-land/
│   ├── fragment_art_gallery.xml
│   ├── fragment_opengl_gallery.xml
│   ├── fragment_textured_gallery.xml
│   └── fragment_final_museum.xml
├── menu/nav_menu.xml
└── drawable/
    ├── cap3_tex_floor.jpg
    ├── cap3_tex_interior.jpg
    ├── cap3_tex_exterior.jpg
    ├── cap3_tex_wood.jpg
    ├── cap3_painting_geometric.jpg
    ├── cap3_painting_stars.jpg
    ├── cap3_painting_moon.jpg
    ├── cap3_painting_wave.jpg
    └── cap4_painting_dots.jpg

Test2/app/src/test/java/com/example/test/
├── VirtualArtGalleryMathTest.kt
├── OpenGLGalleryMathTest.kt
├── TexturedGalleryMathTest.kt
├── FinalMuseumMathTest.kt
└── QuaternionMathTest.kt
~~~

The VR Campus files and resources from Module 18 remain in the same application and are still reachable through the side drawer. The supplied Test2(8) archive is the full Android Studio project; this module only republishes selected reusable source files and detailed integration notes, rather than duplicating every earlier course screen.

## Focused source files included with this module

The following two Kotlin files are included in this repository module under `sample-code/app/src/main/java/com/example/test/`:

- `Quaternion.kt` — unit-axis angle construction, Hamilton product and efficient vector rotation.
- `BezierVase3D.kt` — five cubic Bezier profile segments, 21 vertical rings, sine-wave radial modulation, RGBA gradient buffer and indexed triangle surface.

They are selected source snapshots from the supplied application, not a replacement for the full `Test2/app/src/main/java/com/example/test/` source tree. The integration guide describes how the existing MainActivity, root layout and navigation menu are organized in Test2(8).

## Gradle configuration snapshot

The supplied app uses:
- Android Gradle Plugin 9.2.1;
- Kotlin 2.0.21;
- Gradle 9.4.1;
- compileSdk 35;
- minSdk 24;
- targetSdk 35;
- Java/Kotlin target 11;
- AppCompat, Core KTX and Material Components;
- JUnit 4.13.2 and AndroidX test dependencies.

The Gradle configuration is in the original Test2(8) archive. This sample map is not a complete standalone Android Studio project: the archive also contains older course modules, manifest, theme resources, Gradle wrapper and the app module configuration.

## Run the supplied project

1. Extract Test2(8).zip.
2. Open the Test2 folder in Android Studio.
3. Allow Gradle sync with the versions declared by the supplied project.
4. Run the app on an Android device or emulator with OpenGL ES 2.0 support.
5. The initial screen should be Grand Art Museum.
6. Open the navigation drawer to switch to the Canvas gallery, OpenGL ES gallery, Textured VR Gallery or VR Golden Gorilla Campus.

## Build and test notes

The archive includes an existing Gradle report for testDebugUnitTest with 58 tests, 0 failures and 0 skipped. The report is supplied evidence from the archive; it was not rerun as part of this documentation update.

The capstone test files focus on geometry data, index bounds, texture tiling ranges, quaternion invariants and final museum object counts. EGL rendering, real device sensors, visual texture orientation, frame pacing, mirror FBO completeness and VR headset comfort still require manual device-level tests.

## Related integration guide

See [Home navigation and screen lifecycle](integration/HomeNavigationAndLifecycle.md) for the Test2(7) to Test2(8) home-screen change, drawer entries, panel visibility, sensor routing and per-screen timers.
