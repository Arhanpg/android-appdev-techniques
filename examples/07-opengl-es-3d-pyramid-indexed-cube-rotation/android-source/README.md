# Uploaded Kotlin source snapshot — Pentagonal Prism

These files are copied from the uploaded `Test2` Android project for traceability alongside the lesson guide.

- `OpenGLPentagonPrismRenderer.kt`: GLSL program, prism vertex/color buffers, five side-face strips, depth testing, orthographic projection, model rotation and draw calls.
- `OpenGLPentagonPrismSurfaceView.kt`: OpenGL ES 2.0 surface setup, continuous rendering, drag-to-rotate handling, auto-rotate and reset forwarding.

This is the pentagonal-prism extension found in the uploaded project. It is not the four-sided pyramid or indexed cube described in the lecture. See the [lesson guide](../README.md) for the geometry comparison and source-level review.

The source snapshot intentionally preserves the implementation's behavior so that the review remains auditable. The guide identifies engineering improvements separately; the snapshot is not represented as a production-hardened rewrite.
