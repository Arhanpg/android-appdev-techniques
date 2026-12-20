# Android App Development Techniques

A practical, learning-focused repository for Android development experiments, implementation notes, and reusable techniques.

## Repository Index

| # | Topic | Location | What you'll learn |
|---|---|---|---|
| 01 | Polygon Drawing & Colorizer | [examples/01-polygon-drawing-colorizer](examples/01-polygon-drawing-colorizer) | Touch events, vertices, paths, polygon closure, fill/stroke |
| 02 | Advanced Fill Styling & Affine Matrix Transformations | [examples/02-advanced-styling-and-affine-transformations](examples/02-advanced-styling-and-affine-transformations) | Gradients, bitmap textures, Canvas Paint, 2D affine transforms |
| 03 | 2D Canvas Graphs & 3D Homogeneous Cube | [examples/03-canvas-graphs-and-3d-cube](examples/03-canvas-graphs-and-3d-cube) | Custom graphs, cubic Bézier curves, 4×4 transforms, depth sorting |
| 04 | 3D Camera Projection: Perspective vs Orthographic | [examples/04-3d-camera-projections](examples/04-3d-camera-projections) | Projection matrices, FOV, aspect ratio, homogeneous division, near/far depth mapping, clipping diagnostics |
| 05 | 3D Dancing Robot & Quaternion Animation | [examples/05-3d-dancing-robot-quaternion-simulation](examples/05-3d-dancing-robot-quaternion-simulation) | Quaternion math, articulated cuboid geometry, animation timers, perspective-style projection, painter's sorting |
| 06 | OpenGL ES 2D Shape Rendering | [examples/06-opengl-es-2d-shapes](examples/06-opengl-es-2d-shapes) | GLSL shaders, GPU buffers, vertex attributes, indexed drawing, MVP matrices, GLES render thread. [Camera/projection guide](examples/06-opengl-es-2d-shapes/Graphics-and-Camera-Foundations.md) · [2D geometry and ellipse assignment guide](examples/06-opengl-es-2d-shapes/assignments/01-ellipse-fill-outline/README.md) |
| 07 | OpenGL ES 3D Pyramids, Per-Vertex Color, Indexed Cubes & Rotation | [examples/07-opengl-es-3d-pyramid-indexed-cube-rotation](examples/07-opengl-es-3d-pyramid-indexed-cube-rotation) | Triangle-based 3D faces, XYZ/RGBA buffers, shader interpolation, indexed mesh drawing, 4×4 model rotations, and a source-reviewed pentagonal-prism extension |
| 08 | Advanced 3D Characters & Bézier Surfaces | [examples/08-opengl-es-advanced-3d-characters-bezier-surfaces](examples/08-opengl-es-advanced-3d-characters-bezier-surfaces) | 22-vertex Character A, trigonometric inner contours, indexed letter meshes, cubic Bézier sampling, connected S-curves, surface triangulation, extrusion, Java/Kotlin source review and tests |
| 09 | Sphere Meshes & Arbitrary 3D Forms | [examples/09-opengl-es-sphere-meshes-arbitrary-3d-forms](examples/09-opengl-es-sphere-meshes-arbitrary-3d-forms) | Spherical coordinates, latitude/longitude grids, indexed sphere triangles, vertex-color gradients, translated sphere patches, ring extraction, polygonal connectors and Java/Kotlin HalfCone source audit |
| 10 | Comprehensive 3D Logo Project | [examples/10-opengl-es-comprehensive-3d-logo-project](examples/10-opengl-es-comprehensive-3d-logo-project) | AGENTIC CLASSROOM and IMPERIAL custom wordmarks, reusable glyph meshes, 3D extrusion, curve sampling, vertex normals, Blinn–Phong and diffuse lighting, Android UI integration and source-level mesh audit |
| 11 | Course 3, Module 1: Animation, Touch Interaction & Phong Lighting | [examples/11-opengl-es-animation-touch-and-phong-lighting](examples/11-opengl-es-animation-touch-and-phong-lighting) | Timer-driven X/Y rotation, touch-to-angle mapping, GL-thread ownership, point lights, Lambert diffuse, polynomial attenuation, normals, ambient and specular reflection, Phong shininess exponent, multi-light accumulation and corrected shader references |
| 12 | Course 3, Module 2: Texture Mapping, Multiple Objects, Transparency & Interactive Zoom | [examples/12-opengl-es-texture-mapping-multi-object-transparency](examples/12-opengl-es-texture-mapping-multi-object-transparency) | UV coordinates, equirectangular globe mapping, seam handling, Android bitmap/URI loading, GL-thread texture upload, texture units and samplers, per-object UV buffers, alpha blending, transparent draw ordering, pinch zoom and sensor-input guidance |
| 13 | Course 3, Module 3: Textured 3D Pyramid — Angkor Wat | [examples/13-opengl-es-textured-pyramid-angkor-wat](examples/13-opengl-es-textured-pyramid-angkor-wat) | Five-point square pyramid, four independent triangular faces, per-face UV mapping, vertex/fragment shaders, Android drawable texture upload, texture unit binding, 30° X/Y model rotations, MVP matrix order and reusable Java sample |
| 14 | Course 3, Module 4: Multiple 3D Objects, Face Culling & Alpha Blending | [examples/14-opengl-es-multi-object-culling-alpha-blending](examples/14-opengl-es-multi-object-culling-alpha-blending) | Per-object shader programs, independent model matrices, multi-object rendering, CCW/CW winding, GL_BACK face culling, PNG alpha cutouts, source/destination blend factors, blend equations, constant-alpha effects and depth-safe transparent passes |
| 15 | Course 3, Module 5: Interactive Virtual Globe — Touch, Pinch Zoom & Android Sensors | [examples/15-opengl-es-virtual-globe-touch-and-sensors](examples/15-opengl-es-virtual-globe-touch-and-sensors) | Touch-drag yaw/pitch, ScaleGestureDetector pinch zoom, sensor inventory, accelerometer/magnetometer/gyroscope concepts, rotation-vector matrix conversion, display-axis remapping, azimuth/pitch/roll, lifecycle-safe sensor listeners and GLES20 textured Phong globe |
| 16 | Course 3, Module 6: OpenGL ES Framebuffers, Mirrors & Fading Reflections | [examples/16-opengl-es-framebuffers-mirrors-fading-reflections](examples/16-opengl-es-framebuffers-mirrors-fading-reflections) | FBO creation, RGBA texture colour attachment, depth renderbuffer, completeness checks, off-screen viewport passes, display quad, orthographic projection, alpha/colour-key transparency, vertical UV reflection, brightness tint and exponential fade using gl_FragCoord |
| 17 | Course 3, Module 7: Binocular Vision & Off-axis Stereo Rendering | [examples/17-opengl-es-binocular-vision-off-axis-stereo](examples/17-opengl-es-binocular-vision-off-axis-stereo) | Human depth cues, IOD/IPD, binocular disparity, simple offset vs toe-in vs off-axis stereo, asymmetric per-eye frustums, parallel eye cameras, zero-parallax convergence plane, dual FBO rendering, side-by-side texture composition, source-code audit and tested Kotlin projection math |

## How to use the repository

Each numbered example is kept separate. Start with its local `README.md` for a guided explanation, then inspect the source file paths and snippets named there. The OpenGL ES modules build on one another: module 06 introduces the pipeline and 2D geometry; module 07 extends it to regular 3D meshes and rotation; module 08 applies the pipeline to irregular letter meshes and Bézier surfaces; module 09 generates parametric sphere meshes and joins sphere sections into more complex forms; module 10 combines these techniques into complete custom 3D logos with lighting and interactive controls; module 11 explores animation, touch interaction, point-light shading, Lambert diffuse reflection, Phong specular highlights, shininess and multi-light illumination; module 12 extends those 3D objects with UV mapping, Android texture loading, multiple texture units, alpha blending and interactive zoom; module 13 applies texture mapping to a four-face pyramid using the Angkor Wat photograph, explicit per-face UVs and 30-degree X/Y rotation; module 14 builds multi-object scenes with independent shader programs and transforms, face culling, alpha cutouts, blending equations and transparent draw ordering; module 15 makes the textured globe interactive with touch gestures and Android rotation-vector sensors; module 16 uses framebuffer objects for off-screen rendering, render-to-texture displays, mirror effects and exponential fading reflections; module 17 extends the same FBO pipeline into binocular stereo with asymmetric off-axis projections, per-eye cameras and side-by-side VR output.

Every module aims to document:
- exact code worth studying and why it matters
- Android APIs and app-development patterns
- mathematics and coordinate conventions
- data structures, algorithms, limitations, and tests

**The root README is only a navigation tracker.** Keep detailed explanations in each feature's dedicated folder.

## Stack

Kotlin · Android Studio · Android SDK · Android Views / Canvas · OpenGL ES 2.0 / 3.x · GLSL · AndroidX · Material Components · Linear algebra and graphics mathematics

---

**Learning in public. Building in public.**
