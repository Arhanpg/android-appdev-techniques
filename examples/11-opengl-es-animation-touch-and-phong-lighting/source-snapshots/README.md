# Source snapshots and archive provenance — Module 11

See the [file-by-file code walkthrough](Code-Walkthrough.md) for the lifecycle and method-by-method explanation of the preserved implementations.

This folder preserves the core source files that the animation, dual-axis rotation and Phong-lighting explanations discuss. The three Android projects are kept separate because their Java package names and implementation stages differ.

## 1. animation-baseline/

Source archive: Advanced-Android-MOOC-Animation-master.zip

Package: com.bennyplo.animation

- MainActivity.java — creates MyView, installs it as the Activity content and applies immersive full-screen flags.
- MyView.java — requests an ES 2.0 context, creates MyRenderer and selects RENDERMODE_WHEN_DIRTY.
- MyRenderer.java — initial static rotation, camera/projection matrices, depth test and selection of Character A as the default drawable.

The original archive also contains CharacterA, CharacterS, Sphere and ArbitaryShape geometry classes. Those are prerequisite models already explained in earlier geometry modules 08 and 09, so they are not duplicated here.

## 2. dual-axis-rotation/

Source archive: 7DtFU6PrEemzBAo_SoTbLA_433184967af24bf78f1308c3174f77d3_DesignGraphicswithOpenGLRotateObject.zip

Package: com.bennyplo.designgraphicswithopenglrotateobject

- MainActivity.java — creates the interactive GL view and hides system UI.
- MyView.java — uses Timer/TimerTask to increment X and Y angles and requests frames.
- MyRenderer.java — composes translation, Y rotation and X rotation before calculating MVP.
- ArbitaryShape.java — constructs two sphere-like sections and connector/ring geometry; contains normal arrays that motivate the lighting discussion.

**Important:** this uploaded project contains timer-driven dual-axis rotation. It does not contain the onTouchEvent method from the lecture screenshot. The added TouchRotationMyView.java is an explicitly labelled, GL-thread-safe extension based on the screenshot's touch-to-angle concept.

The RotateObject ArbitaryShape class declares and fills normal arrays, but its shader only outputs vColor. It does not bind aVertexNormal or apply the point-light weighting. It is an intermediate geometry example, not a completed Phong-lit arbitrary object.

## 3. phong-reflection/

Source archive: vbWA3qPzEemn4xL11vEQ3A_10a30d95118848d4902575326ea73460_DesignGraphicswithOpenGLPhongReflection.zip

Package: com.bennyplo.designgraphicswithopenglphongreflection

- MainActivity.java — creates the Phong sphere view and applies full-screen flags.
- MyView.java — creates a renderer and requests an ES 2.0 context.
- MyRenderer.java — sets viewport, perspective frustum, view and model-view-projection matrices.
- Sphere.java — creates a latitude/longitude sphere, builds direct vertex/normal/colour buffers, configures uniforms and implements ambient + diffuse + attenuation + Phong specular weighting.

The original Sphere.java is preserved unchanged. Its coordinate-space, normal-matrix, context-version, index-buffer and attribute-component issues are documented in the module guide and corrected in the shader-reference examples.

## 4. extensions/

- TouchRotationMyView.java — additional drag controller using pointer IDs, ACTION_DOWN/MOVE/UP/CANCEL handling and queueEvent() to update renderer angles on the GL thread. It requests an ES 3.0 context because the preserved dual-axis mesh uses GL_UNSIGNED_INT indices. For ES 2.0, convert to unsigned 16-bit indices and use the ES 2.0 API path.

This file is a recommended extension, not a verbatim archive file.

## 5. Related corrected references

- ../shader-reference/ — GLSL ES 1.00 example for distance-only point-light weighting and a per-fragment Phong shader using eye-space positions and the inverse-transpose normal matrix.
- ../code-examples/LightingMath.java — pure-Java equations for inverse-square weighting, polynomial attenuation, Lambert diffuse and Phong specular.
- ../code-examples/LightingMathTest.java — JUnit tests for the CPU-side formulas.

## Project configuration note

All three uploaded projects use compileSdkVersion 28, targetSdkVersion 28, minSdkVersion 14 and the legacy Android Support Library AppCompat 28.0.0 / ConstraintLayout 1.1.3. These versions are recorded for archive provenance; they are not a recommendation for a new Android application.

## What was not copied

Gradle caches, IDE metadata, generated build/intermediate folders and compiled APKs are not source and are intentionally excluded. The repository contains source, explanations, diagrams, shader references and a CPU-side math test rather than build-machine state.
