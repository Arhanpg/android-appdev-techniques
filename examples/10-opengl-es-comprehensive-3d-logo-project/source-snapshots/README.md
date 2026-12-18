# Uploaded 3D logo project source snapshots

These files are selected from the updated Test2(4).zip archive uploaded on 2026-12-18. They preserve the source implementation and UI integration needed to understand the new AGENTIC CLASSROOM and IMPERIAL projects.

## AGENTIC CLASSROOM

- `agentic-classroom/AgenticClassroomLogo3D.kt`: 12 reusable glyph meshes, cap emblem, glyph placement, extrusion builder, per-vertex positions/normals/colors/indices and cubic/ellipse sampling helpers.
- `agentic-classroom/OpenGLCustomLogoRenderer.kt`: GLES20 shaders, perspective projection, global model transform, cyan/gold material multiplier and Blinn–Phong lighting.
- `agentic-classroom/OpenGLCustomLogoSurfaceView.kt`: ES2 GLSurfaceView, touch rotation, TimerTask auto-rotation, play/pause/reset handoff.
- `agentic-classroom/CustomLogoMathTest.kt`: cubic Bézier, ellipse-arc sampling and model initialization checks.
- `agentic-classroom/fragment_opengl_custom_logo.xml`: GL surface, action buttons, color radio group, rotation sliders and speed slider.

## IMPERIAL

- `imperial/ImperialLogo3D.kt`: seven unique letter meshes and eight placements, manual M geometry, quadratic Bézier bowl, position/normal/index buffers and word draw logic.
- `imperial/OpenGLImperialLogoRenderer.kt`: GLES20 shader, orthographic projection, white/blue material modes and diffuse lighting.
- `imperial/OpenGLImperialLogoSurfaceView.kt`: touch rotation, TimerTask auto-rotation and play/pause/reset behavior.
- `imperial/ImperialLogoMathTest.kt`: M vertex array and quadratic Bézier sample checks.
- `imperial/fragment_opengl_imperial_logo.xml`: GL surface, action buttons, color radio group, rotation sliders and speed slider.

## Activity integration

`activity-integration/MainActivity-Logo-Integration.md` documents the two included layouts, navigation drawer entries, initial home selection, control bindings, slider mappings, reset values and threading observations. The full MainActivity is not copied because it contains the complete integration for all earlier lessons; only the relevant new setup is documented.

## Archive provenance and exclusions

The original archive also contains .gradle and .idea state, Kotlin session data, generated build/intermediate folders, test output reports and a compiled debug APK. These are not application source and are intentionally excluded from the repository module. The Kotlin/XML source and focused tests are preserved here.

The archive's Gradle XML reports (dated 2026-12-18 15:40 UTC) record 13 test suites and 32 tests with zero failures and zero errors, including three tests each for CustomLogoMathTest and ImperialLogoMathTest. This records the test result bundled in the uploaded archive; no new Android build or test run is claimed for this repository update.

## Audit status

The module README records source-level findings rather than changing the uploaded code. The most important include:

- side-wall generation assumes each glyph is a single ordered contour, but several letters are represented as disconnected components;
- the AGENTIC O mesh does not provide an inner counter;
- the AGENTIC cubic sampler is tested but not used by current glyph builders; the method named sampleArcBezier is an ellipse-arc sampler;
- the AGENTIC back-cap index order is not reversed;
- the graduation-cap builder appends curve samples that are not all referenced by triangles;
- IMPERIAL calculates normals only from the sign of Z, which gives side faces incorrect normals;
- several IMPERIAL glyphs lack complete side walls, and the P back-loop includes a suspicious front-side anchor index;
- shader compile/link status is not checked and handles are queried in every frame;
- Timer/UI callbacks update renderer state concurrently with the GL thread;
- continuous render mode is combined with timer requestRender calls.

These items are documented as engineering follow-ups; the preserved uploaded snapshots remain unchanged.
