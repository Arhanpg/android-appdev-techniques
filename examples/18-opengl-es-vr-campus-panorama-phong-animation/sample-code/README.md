# VR Golden Gorilla Campus sample code

This folder contains the source files introduced by the uploaded Test2(7).zip Android project for Course 3, Module 8. The source files use the original Kotlin package com.example.test.

## Directory map

~~~text
sample-code/
├── README.md
├── build-config/
│   ├── settings.gradle.kts
│   ├── build.gradle.kts
│   ├── gradle.properties
│   ├── app/build.gradle.kts
│   └── gradle/
│       ├── libs.versions.toml
│       └── wrapper/gradle-wrapper.properties
├── integration/
│   └── MainActivityVRCampusIntegration.md
└── app/src/
    ├── main/
    │   ├── java/com/example/test/
    │   │   ├── OpenGLVRCampusRenderer.kt
    │   │   ├── OpenGLVRCampusSurfaceView.kt
    │   │   ├── SphericalVRBackground.kt
    │   │   ├── GoldenGorillaPlane.kt
    │   │   ├── RedPhongSphere.kt
    │   │   └── WanderingAvatarPlane.kt
    │   └── res/
    │       ├── drawable/
    │       │   ├── world.webp
    │       │   ├── gorilla.webp
    │       │   └── avatar.webp
    │       ├── layout/fragment_opengl_vr_campus.xml
    │       └── layout-land/fragment_opengl_vr_campus.xml
    └── test/java/com/example/test/
        └── VRCampusMathTest.kt
~~~

## Android setup

The uploaded project uses an Android application module with Kotlin, AndroidX AppCompat, Material Components and OpenGL ES 2.0. The surface calls setEGLContextClientVersion(2) before setting its renderer.

Uploaded project configuration:
- compileSdk = 35
- minSdk = 24
- targetSdk = 35
- Java source/target compatibility 11
- Kotlin/JVM target 11

The exact uploaded build configuration snapshot is included under build-config/. It records Android Gradle Plugin 9.2.1, Kotlin 2.0.21, Gradle 9.4.1, compileSdk 35, minSdk 24 and targetSdk 35, plus AppCompat, Core KTX, Material Components, JUnit and Espresso dependencies. The wrapper properties file is included, but wrapper scripts/JAR and the rest of the full multi-example app are not copied into this focused module. Treat the versions as the uploaded project's snapshot and check compatibility before upgrading an existing project.

## Add the resource images

Copy the three files from this module's app/src/main/res/drawable directory into your target application's res/drawable directory.

Android resource names remain:
- R.drawable.world
- R.drawable.gorilla
- R.drawable.avatar

The original archive contained world.jpg (2048 × 1024 RGB), gorilla.png (1024 × 1024 RGBA) and avatar.png (512 × 512 RGBA). This repository stores optimised WebP versions:
- world.webp (1024 × 512);
- gorilla.webp (384 × 384, transparency retained);
- avatar.webp (512 × 512, transparency retained).

The extension changes, but the Android resource identifiers are unchanged.

## Copy the Kotlin files

Copy all six Kotlin classes into the same package:
- OpenGLVRCampusRenderer
- OpenGLVRCampusSurfaceView
- SphericalVRBackground
- GoldenGorillaPlane
- RedPhongSphere
- WanderingAvatarPlane

The classes use Android GLES20, GLSurfaceView, bitmap resources and Kotlin math functions.

## Add the layouts

Add both resource files:
- res/layout/fragment_opengl_vr_campus.xml
- res/layout-land/fragment_opengl_vr_campus.xml

They intentionally use matching view IDs so Activity view binding remains the same in portrait and landscape.

The integration note explains the additional container, navigation item, sensor listener, baseline, lifecycle and SeekBar wiring. The exact unified patch from Test2(6) to Test2(7) is available at [Test2-6-to-Test2-7.patch](integration/Test2-6-to-Test2-7.patch); it captures the MainActivity, root layout and navigation-menu changes.

## Unit tests

Add VRCampusMathTest.kt to the app's local JVM test source set. It validates:
- the 36 × 36 panorama sphere vertex, UV and index buffer lengths;
- gorilla and avatar quad vertex buffer sizes and depth coordinates;
- the red Phong sphere light location and material;
- the 32 × 32 red sphere position/normal/index counts;
- the default binocular frustum shift calculation.

The uploaded Test2(7).zip also contains a saved Gradle HTML report for testDebugUnitTest: **44 tests, 0 failures and 0 skipped**. This is a pre-existing report generated in the source archive; the full Android Gradle suite was not rerun as part of this repository update.

## Render lifecycle

OpenGLVRCampusSurfaceView owns the EGL/GLES surface and a Timer. The Timer updates the renderer's sphere rotation and avatar phase at roughly 30 Hz while the animation flag is enabled. The view cancels the Timer on detach/pause and restarts it on attach/resume.

All GLES resource creation and drawing must happen while the correct EGL context is current, on the GLSurfaceView render thread. If the EGL context is lost, recreate textures, shader programs, buffers and framebuffer resources in onSurfaceCreated.

## Important source-review findings

The Kotlin source is based on the submitted implementation, with focused excerpts and teaching comments. The MainActivity integration is supplied separately as a unified patch. The Module 18 guide discusses the important limitations found during inspection:
- the current eye cameras target the same screen-centre point, so the renderer combines a toe-in component with shifted off-axis frustums;
- the Phong view vector assumes the viewer is at the world origin;
- incomplete FBO status is logged instead of aborting the pass;
- shader link status is not checked;
- sensor coordinates are not remapped for display rotation;
- the right-eye aspect ratio should be calculated from its actual viewport width when the surface width is odd;
- explicit GL resource release and transparent-object depth ordering can be improved.

These points are documented rather than claiming the sample is a production-certified VR renderer.
