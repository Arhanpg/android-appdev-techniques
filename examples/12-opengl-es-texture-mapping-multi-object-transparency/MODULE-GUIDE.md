# 12. Course 3 — Module 2: Texture Mapping and Interactive Textured Objects

This module follows Module 11 and introduces texture coordinates, texture sampling, multiple texture units, Android image selection, alpha blending and multi-touch zoom.

## Start here

- [Complete detailed lesson](README.md)
- [UV mapping and sphere texture coordinates](assets/texture-mapping/uv-to-globe.svg)
- [Android image-to-GPU pipeline](assets/texture-mapping/texture-loading-pipeline.svg)
- [Transparency and render ordering](assets/texture-mapping/transparency-blending.svg)

## Implementation references

- [Texture and pinch-zoom code examples](code-examples/README.md)
- [Sphere and connector UV generator](code-examples/TextureCoordinates.java)
- [Sampled content URI decoder](code-examples/TextureBitmapDecoder.java)
- [GL-thread texture uploader](code-examples/TextureUploader.java)
- [Bounded pinch-zoom state](code-examples/PinchZoomState.java)
- [Textured Phong shaders](shader-reference/)

## Suggested learning sequence

1. Read the UV derivation and understand how a latitude/longitude grid relates to an equirectangular world map.
2. Generate the UV buffer in the same row/column order as the sphere vertices.
3. Upload a world-map texture from an Android resource.
4. Draw two spheres and a connector, binding the correct texture and UV buffer before each draw.
5. Add a system image picker and decode the selected content URI away from the GL thread.
6. Upload the selected bitmap on the GL thread and replace the prior texture safely.
7. Add an alpha texture and implement opaque and transparent render passes.
8. Add pinch zoom with bounds and verify one-finger rotation does not conflict with two-finger scaling.

## Scope and provenance

The screenshots supplied for this lesson show the course's Java examples and the world/sun/gradient texture-mapping sequence. They also introduce a user-selected image and multi-touch zoom. The supplied excerpt does not contain the full transparency/blending implementation, complete sensor implementation or complete runnable Android project archive. Those areas are clearly labelled in the lesson and supplemented with corrected teaching references.

## Verification status

The source examples and unit tests are added to the repository. The tests have not been executed in an Android Gradle build; texture uploads, GLSL compilation/linking, image-provider behaviour and visual output still require device/emulator validation.
