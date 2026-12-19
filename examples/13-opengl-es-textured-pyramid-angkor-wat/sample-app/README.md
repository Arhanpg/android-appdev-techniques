# Android sample — Angkor Wat textured pyramid

This folder contains the Java source and Android resource layout for the pyramid exercise.

## Files

- **MainActivity.java** — hosts the GL view and forwards pause/resume.
- **MyView.java** — requests an OpenGL ES 2.0 context and installs the renderer.
- **MyRenderer.java** — creates the projection/view/model transforms and draws at 30° around X and Y.
- **Pyramid.java** — compiles texture shaders, creates the GPU texture, binds buffers and draws triangles.
- **PyramidMesh.java** — fixed vertex and UV arrays, isolated for inspection and unit testing.
- **res/drawable/angkor.jpg** — the Angkor Wat photo used for the four side faces.

## Build with Android Studio

This folder is a minimal Android Gradle project. Open `sample-app/` directly in Android Studio. Use JDK 17, Gradle 8.7-compatible tooling and Android SDK Platform 35; the application requests an OpenGL ES 2.0 context.

Before syncing/building, go to the Module 13 folder and run `python prepare_angkor_texture.py --course-zip COURSE_ZIP_PATH`. This extracts the original `angkor.jpg` into `sample-app/app/src/main/res/drawable/`. Keep the resource name lower-case. Then allow Gradle sync and run the `app` configuration on an Android emulator/device that supports OpenGL ES 2.0.

The source archive used a 2019 Android Gradle Plugin and support-library setup. Those old build files and generated build outputs are intentionally not copied as a new project template. Use the Gradle and Android Gradle Plugin versions supported by your installed Android Studio.

## Important execution details

- Pyramid is constructed in **MyRenderer.onSurfaceCreated()**, where a current GL context exists.
- Do not construct it in **MainActivity.onCreate()** or upload the texture from the UI thread.
- MyRenderer receives an application context, not a static Activity reference.
- The shader syntax (attribute, varying, texture2D and gl_FragColor) is GLSL ES 1.00, matching the ES 2.0 context.
- The texture is bound to **GL_TEXTURE0**, and the sampler uniform receives integer **0**.
- A draw call submits exactly 12 vertices with **GL_TRIANGLES**.

## Run the unit tests

Copy **PyramidMeshTest.java** to the matching **app/src/test/java/** package and ensure JUnit 4 is available in the app module's test dependencies. These tests inspect CPU-side arrays and do not require a GL context.

## Texture asset provenance

The original uploaded course ZIP includes a 3024 × 3024 angkor.jpg resource. The binary photo is not duplicated as a re-encoded copy in the repository. The extraction script places the exact 3024 × 3024 resource from the course ZIP into the Android drawable folder and verifies its original SHA-256 checksum.
