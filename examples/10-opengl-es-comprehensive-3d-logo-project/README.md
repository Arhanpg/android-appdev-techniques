# 10. OpenGL ES — Comprehensive 3D Logo Project

This module brings together the techniques from modules 06–09 in a larger design: a complete 3D logo assembled from custom extruded letters and an emblem, together with a second 3D wordmark spelling **IMPERIAL**.

The updated **Test2(4).zip** archive adds two OpenGL sections to the Android project:

1. **AGENTIC CLASSROOM** — a two-line custom wordmark with a 3D graduation-cap emblem, cyan/gold material styles, custom glyph meshes, surface normals, per-vertex colors, Blinn–Phong lighting and interactive rotation.
2. **IMPERIAL** — a 3D wordmark built from seven reusable letter meshes, a sampled quadratic Bézier curve for the rounded P/R bowls, white/blue material modes, diffuse lighting and touch/timer rotation.

The two sections are separate Android screens, each with its own renderer, GLSurfaceView, layout and UI controls. The source snapshots in this module are preserved from the uploaded archive; the review below distinguishes the original implementation from recommended corrections.

> **Module diagrams:** [Logo layout](assets/3d-logo/agentic-classroom-layout.svg) · [Extruded mesh anatomy](assets/3d-logo/extruded-mesh-anatomy.svg) · [Lighting model](assets/3d-logo/blinn-phong-lighting.svg) · [Imperial wordmark layout](assets/3d-logo/imperial-wordmark-layout.svg)
>
> **Project source:** [Uploaded source inventory](source-snapshots/README.md) · [AGENTIC CLASSROOM model](source-snapshots/agentic-classroom/AgenticClassroomLogo3D.kt) · [IMPERIAL model](source-snapshots/imperial/ImperialLogo3D.kt)

---

## 1. What changed in Test2(4).zip?

I compared the updated archive with the previous Test2(3).zip snapshot.

| Change | Added or modified project files |
|---|---|
| AGENTIC CLASSROOM logo model | AgenticClassroomLogo3D.kt |
| AGENTIC CLASSROOM renderer | OpenGLCustomLogoRenderer.kt |
| AGENTIC CLASSROOM surface / interaction | OpenGLCustomLogoSurfaceView.kt |
| AGENTIC CLASSROOM layout | fragment_opengl_custom_logo.xml |
| IMPERIAL logo model | ImperialLogo3D.kt |
| IMPERIAL renderer | OpenGLImperialLogoRenderer.kt |
| IMPERIAL surface / interaction | OpenGLImperialLogoSurfaceView.kt |
| IMPERIAL layout | fragment_opengl_imperial_logo.xml |
| Unit tests | CustomLogoMathTest.kt, ImperialLogoMathTest.kt |
| App integration | MainActivity.kt, activity_main.xml and nav_menu.xml modified |

The app now launches into the AGENTIC CLASSROOM logo screen, and the navigation drawer exposes the IMPERIAL wordmark as a separate section. Existing HalfCone, Character V, prism, ellipse, Canvas and matrix lessons remain in the app.

### What was deliberately excluded

The ZIP also contains .gradle, .idea, Kotlin sessions, generated build/intermediate folders, reports and a compiled APK. These are local environment/build artifacts, not source material for this module. The repository snapshot keeps the relevant Kotlin, XML and test source files, plus integration notes. It does not add the multi-megabyte APK or Gradle caches to version control.

---

# 2. Big-picture architecture

Both logo projects follow the same Android/OpenGL ownership model:

~~~text
MainActivity
  |
  |-- finds the screen container and its buttons / sliders / radio groups
  |-- installs user listeners
  |
  v
fragment_opengl_custom_logo.xml
or
fragment_opengl_imperial_logo.xml
  |
  v
OpenGL...SurfaceView : GLSurfaceView
  |
  |-- requests an OpenGL ES 2.0 context
  |-- owns the surface and GL rendering thread
  |-- registers one Renderer
  |-- receives touch events
  |
  v
OpenGL...Renderer : GLSurfaceView.Renderer
  |
  |-- compiles vertex and fragment shaders
  |-- links a shader program
  |-- creates projection and view matrices
  |-- builds the global model transform
  |-- sets lighting/material uniforms
  |-- asks the logo model to draw
  |
  v
AgenticClassroomLogo3D / ImperialLogo3D
  |
  |-- builds 2D glyph outlines
  |-- samples curves where needed
  |-- constructs 3D vertex/normal/color arrays
  |-- constructs triangle indices
  |-- creates direct NIO buffers
  |-- draws each glyph mesh
  |
  v
OpenGL ES vertex processing -> primitive assembly -> rasterization
  -> fragment shader -> depth test -> framebuffer
~~~

The Activity does not build triangles or call GLES functions. The model class owns geometry; the renderer owns frame-level GPU state and transforms; the SurfaceView owns the rendering surface and GL thread; the Activity owns the controls and navigation.

## 2.1 Why two renderer classes?

The two logos have different geometry, material systems and camera framing.

| Concern | AGENTIC CLASSROOM | IMPERIAL |
|---|---|---|
| Logo composition | Two text rows plus graduation cap | One horizontal wordmark |
| Mesh class | CustomMesh3D | LetterMesh |
| Attributes | Position, normal, color | Position, normal |
| Color system | Per-vertex cyan/slate plus uniform cyan/gold multiplier | One uniform white/blue color |
| Lighting | Ambient + diffuse + Blinn–Phong specular | Ambient floor + diffuse |
| Projection | Perspective | Orthographic |
| Curve helper | Cubic Bézier helper and ellipse-arc sampler | Quadratic Bézier sampler |
| UI controls | Play, pause, reset, color, X/Y rotation, speed | Play, pause, reset, color, X/Y rotation, speed |

The common Android pattern is reused, but the two logo renderers do not share one shader because their attributes and material calculations differ.

---

# 3. AGENTIC CLASSROOM: composing a custom logo

The first logo contains a graduation-cap emblem, the word **AGENTIC** on the upper row and **CLASSROOM** on the lower row.

The source creates a reusable mesh for each unique letter, then stores a list of mesh/offset pairs to place those letters.

## 3.1 Glyph inventory and instance layout

The model builds these twelve reusable glyph meshes:

\[
A,G,E,N,T,I,C,L,S,R,O,M
\]

It then places seven letters in the first row and nine in the second row. The repeated letters reuse the same mesh object rather than rebuilding their geometry.

| Row | Text | Y position | X offsets |
|---|---|---:|---|
| Upper | AGENTIC | +1.5 | −27, −18, −9, 0, +9, +18, +27 |
| Lower | CLASSROOM | −7.5 | −34, −25.5, −17, −8.5, 0, +8.5, +17, +25.5, +34 |
| Emblem | Graduation cap | +11.0 | 0 |

That is sixteen character placements plus one emblem placement. There are twelve reusable letter meshes, not sixteen separately generated copies.

![AGENTIC CLASSROOM logo layout, two text rows and graduation-cap emblem](assets/3d-logo/agentic-classroom-layout.svg)

The model coordinate system is deliberately larger than a single letter. The renderer applies a global scale factor of 0.18, then each glyph receives a local translation. This allows the wordmark to be composed in a comfortable design coordinate system before camera projection.

## 3.2 Reuse a glyph mesh instead of duplicating all its vertices

The source stores reusable meshes and ordered placement arrays. Conceptually:

~~~kotlin
private val meshA = buildLetterA()
private val meshG = buildLetterG()
private val meshE = buildLetterE()
// ...other unique letter meshes

private val line1Letters = arrayOf(
    Pair(meshA, -27.0f),
    Pair(meshG, -18.0f),
    // ...
)
~~~

This is an instance/placement pattern:

- the mesh contains local vertex coordinates;
- the pair contains the X offset for this occurrence;
- the row supplies the Y offset;
- the base model matrix applies common rotation and scale.

The same meshC, meshA, meshS, meshO and meshM can appear more than once. Geometry memory is therefore reused.

A more advanced renderer could move the per-letter transforms into an instance buffer and issue instanced drawing, but the course project uses one draw call per placed glyph because it is easier to follow.

---

# 4. From 2D outline to a 3D extruded glyph

Most logo letters start as a two-dimensional outline or a collection of 2D points.

A 2D point is:

\[
P_i=(x_i,y_i)
\]

The source turns it into a front and back position:

\[
P_i^{front}=(x_i,y_i,+d)
\]

\[
P_i^{back}=(x_i,y_i,-d)
\]

The AGENTIC model uses \(d=1\) for the ordinary letter faces. The two copies create thickness of 2 model units.

The extrusion strategy has three surface categories:

1. **Front cap:** the front outline triangulated with a supplied front index list.
2. **Back cap:** a duplicated copy of the front outline at negative Z.
3. **Side walls:** one quad joining each consecutive outline edge from front to back.

## 4.1 Vertex record layout

The source uses separate parallel arrays:

~~~text
vertices: [x0,y0,z0, x1,y1,z1, ...]
normals:  [nx0,ny0,nz0, nx1,ny1,nz1, ...]
colors:   [r0,g0,b0,a0, r1,g1,b1,a1, ...]
indices:  [i0,i1,i2, i3,i4,i5, ...]
~~~

For each logical vertex i:

- position has 3 floats;
- normal has 3 floats;
- color has 4 floats.

The mesh record is therefore described by three aligned attribute arrays and one index array.

The class creates direct NIO buffers. The byte allocation is floatCount × 4, since one float occupies four bytes. The same process is used for normals and RGBA colors. The index buffer uses two bytes per Short index.

## 4.2 Why the source duplicates side vertices

A side wall has a different surface normal from the front and back caps. If the same front/back vertex records were shared by both surfaces, one vertex would need to carry two different normals.

The AGENTIC model therefore creates four extra side records for each boundary edge:

- front edge start;
- front edge end;
- back edge start;
- back edge end.

The four records get the side normal and side color. This is called *vertex splitting*: two records may have the same XYZ coordinate but differ in normal or material attribute.

This is the correct general idea for sharp hard-surface edges. Vertices are not just positions; they are complete attribute records.

![Front cap, back cap and duplicated side-wall vertices of an extruded mesh](assets/3d-logo/extruded-mesh-anatomy.svg)

## 4.3 Side-wall normal calculation

For an outline edge from P0=(x0,y0) to P1=(x1,y1):

\[
d_x=x_1-x_0
\]

\[
d_y=y_1-y_0
\]

The edge length is:

\[
\ell=\sqrt{d_x^2+d_y^2}
\]

The code calculates:

\[
N=\left(\frac{d_y}{\ell},-\frac{d_x}{\ell},0\right)
\]

This is a 90-degree rotation of the edge direction in the XY plane. For a consistently ordered counter-clockwise outline, this produces the outward-facing side normal. If the contour is clockwise, its direction is reversed. The contour winding and normal sign must therefore agree.

The implementation uses a small lower bound for the length to avoid division by zero:

~~~kotlin
val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-5f)
val nx = dy / len
val ny = -dx / len
~~~

A production mesh builder should additionally detect and reject repeated consecutive points. Replacing a zero length with epsilon prevents an arithmetic exception but does not make a degenerate edge geometrically valid.

## 4.4 Two triangles per side quad

Each outline edge forms a quad between its front and back copies. The source emits six indices, which are two triangles per edge.

If a closed outline has n edges, the generated side wall contributes:

\[
T_{side}=2n
\]

\[
I_{side}=6n
\]

The front/back cap index lists are supplied separately.

## 4.5 Front and back winding

A front triangle and the corresponding back triangle should use opposite winding when the two faces point outward in opposite directions.

For a front triangle:

\[
(A_f,B_f,C_f)
\]

a corresponding back triangle should reverse the order:

\[
(A_b,C_b,B_b)
\]

The uploaded createExtrudedMesh() copies the same front-triangle order and adds the back-vertex offset. This preserves the winding rather than reversing it. It may still render when back-face culling is disabled, but it is not a correct outward-winding pair for a closed, consistently oriented solid.

---

# 5. How the individual AGENTIC glyphs are built

The model uses a combination of hand-defined polygons and sampled curved outlines.

| Glyph | Construction in the uploaded source |
|---|---|
| A | Hand-defined eight-point 2D shape, triangulated into four front triangles |
| G | Sampled elliptical arc plus a short rectangular-like bar |
| C | Sampled partial elliptical arc |
| S | Two sampled arcs with different centres |
| R | Vertical spine, sampled curved bowl and sloping leg points |
| O | Full ellipse arc samples |
| E | Four rectangles representing spine and bars |
| N | Two vertical bars and a diagonal region |
| T | Vertical stem and top bar |
| I | Simple rectangle |
| L | Vertical spine and bottom bar |
| M | Manually indexed front/back 3D vertices |

## 5.1 Cubic Bézier sampler

The class contains a cubic Bézier sampling helper:

\[
B(t)=(1-t)^3P_0
+3(1-t)^2tP_1
+3(1-t)t^2P_2
+t^3P_3
\]

The implementation samples t from 0 to 1, inclusive, and appends one XY point per sample.

For s subdivisions, it produces s+1 points. The first sample is P0 and the final sample is P3.

The archive's test uses P0=(0,0), P1=(5,10), P2=(10,10), P3=(15,0), with ten subdivisions. It checks the endpoints and the midpoint (7.5,7.5).

**Important naming clarification:** the model's sampleArcBezier() function is not a Bézier evaluator. It calculates points on an axis-aligned ellipse:

\[
x=c_x+r_x\cos(\alpha)
\]

\[
y=c_y+r_y\sin(\alpha)
\]

The method name says “ArcBezier”, but its mathematics is an analytic ellipse-arc sampler. The cubic Bézier helper is separate and, in the uploaded logo builders, is not used to generate the letter outlines. The tests validate both mathematical helpers, not every glyph contour.

## 5.2 Graduation-cap emblem

The cap builder creates:

- a four-point diamond plate at positive Z;
- a corresponding four-point plate at negative Z;
- a sampled curved profile intended to suggest the cap's dome/tassel region;
- a gold RGBA material.

The plate has front/back triangles. The curved points are appended to the arrays, but the uploaded index list only references a small subset of the appended curve points. The remaining samples are unreferenced and do not contribute to the draw. This is a source-level geometry issue to fix when refining the emblem.

---

# 6. AGENTIC shading: ambient, diffuse and Blinn–Phong specular

The AGENTIC renderer uses three vertex attributes:

~~~glsl
attribute vec4 aPosition;
attribute vec3 aNormal;
attribute vec4 aColor;
~~~

And these matrix uniforms:

~~~glsl
uniform mat4 uMVPMatrix;
uniform mat4 uModelMatrix;
uniform mat3 uNormalMatrix;
~~~

The vertex shader transforms position into clip space with MVP, transforms position into model/world coordinates for lighting, transforms the normal with the supplied 3×3 normal matrix, and passes color through to the fragment shader.

The fragment shader combines the per-vertex color with a uniform material tint.

## 6.1 Material color

The uploaded vertex colors distinguish the front and side material:

- cyan front: approximately RGBA (0.0, 0.90, 1.0, 1.0);
- dark slate side: approximately RGBA (0.0, 0.30, 0.45, 1.0).

The color radio buttons select a white multiplier for the cyan theme or a gold-tinted multiplier for the gold theme. The base mesh still supplies the front/side distinction.

## 6.2 Ambient lighting

Ambient light provides a minimum illumination independent of the surface direction:

\[
I_a=k_aC
\]

The uploaded shader uses 0.40 as the ambient multiplier.

## 6.3 Diffuse lighting

The diffuse component is based on Lambert's cosine law:

\[
I_d=k_dC\max(N\cdot L,0)
\]

where N is the normalized surface normal, L is the normalized direction from the surface toward the light, C is the base material color, and kd is the diffuse strength.

The source uses a diffuse scale of 0.75.

## 6.4 Blinn–Phong specular highlight

The renderer calculates the halfway vector:

\[
H=\frac{L+V}{\|L+V\|}
\]

where V points from the fragment toward the camera/viewer.

The specular term is:

\[
I_s=k_s\max(N\cdot H,0)^p
\]

The uploaded shader uses shininess p=32 and a specular strength of 0.60.

The final fragment color is approximately:

\[
C_{final}=I_a+I_d+I_s
\]

The high specular contribution creates the bright, polished highlight that makes the cyan/gold material feel metallic. This is a stylized Blinn–Phong material, not a physically based metal/roughness workflow.

![Ambient, diffuse and Blinn–Phong specular lighting terms](assets/3d-logo/blinn-phong-lighting.svg)

---

# 7. IMPERIAL: a reusable 3D text wordmark

The second logo is a horizontal 3D wordmark:

\[
I\quad M\quad P\quad E\quad R\quad I\quad A\quad L
\]

The model defines seven unique glyph meshes and places eight instances. The two I characters share the same mesh.

| Glyph | Geometry approach |
|---|---|
| I | Rectangular prism with front, back and side triangles |
| M | Manually specified 28-vertex front/back mesh |
| P | Vertical spine plus a quadratic Bézier bowl |
| E | Spine and three horizontal bars |
| R | P-like bowl/spine plus a sloping leg |
| A | Two sloping legs and a crossbar |
| L | Vertical spine and bottom bar |

The word is arranged with these X offsets:

| Character | X offset |
|---|---:|
| I | −45 |
| M | −34 |
| P | −20 |
| E | −8 |
| R | +4 |
| I | +16 |
| A | +25 |
| L | +37 |

![IMPERIAL wordmark as reusable extruded glyph meshes](assets/3d-logo/imperial-wordmark-layout.svg)

## 7.1 Quadratic Bézier curve for the P bowl

The P/R bowl uses three control points:

- P0: curve start;
- P1: control handle;
- P2: curve end.

The quadratic Bézier equation is:

\[
Q(t)=(1-t)^2P_0+2(1-t)tP_1+t^2P_2
\]

The source samples the curve with s+1 points for s subdivisions. It then combines these sampled XY points with the front/back spine coordinates.

The R mesh reuses the P mesh and appends another set of front/back vertices for the diagonal leg. The leg index list is offset by the number of existing P vertices. This is a useful example of composing a larger mesh from reusable sub-mesh data.

## 7.2 LetterMesh data structure

Unlike AGENTIC's mesh, Imperial's LetterMesh has:

- XYZ position array;
- XYZ normal array;
- Short index array.

It does not have a per-vertex color array. The renderer supplies one uniform RGBA color for the entire wordmark.

The draw method binds the position and normal attributes, then calls GLES20.glDrawElements with GL_TRIANGLES and GL_UNSIGNED_SHORT.

This is a clear comparison of two material designs:

- AGENTIC: local per-vertex color + global color multiplier;
- IMPERIAL: one uniform color shared across the whole word.

## 7.3 White and blue material modes

The Imperial renderer switches between:

- near-white (0.96, 0.96, 0.96, 1.0);
- blue (0.20, 0.60, 1.0, 1.0).

The shader uses a diffuse term with a minimum illumination value of 0.30, then adds a constant 0.40 ambient contribution. This keeps the word visible even when a surface normal points away from the light.

This is a simpler diffuse-lighting model than AGENTIC's Blinn–Phong shader. It does not compute a specular highlight.

---

# 8. Model, view and projection matrices

Both renderers build a shared model matrix from three rotations and a uniform scale.

Conceptually:

\[
M=R_xR_yR_zS
\]

The exact multiplication order matters because 3D matrix multiplication is not commutative:

\[
R_xR_y\ne R_yR_x
\]

The Android Matrix.rotateM() and Matrix.scaleM() operations update the current matrix according to Android's matrix convention. To understand the visual order, inspect the order in which the operations are applied, not just the list of angles.

The final clip transform is:

\[
MVP=PVM
\]

For AGENTIC, every glyph receives an additional local translation. Its per-letter model matrix is combined with the global model transform before the MVP is calculated.

For IMPERIAL, each glyph receives an X translation based on its word offset, then the same base rotation/scale, view and projection.

## 8.1 Perspective vs orthographic framing

AGENTIC uses a perspective projection with a camera farther away (approximately Z=32) because the emblem and two text rows form a relatively large composition.

IMPERIAL uses an orthographic projection so the wordmark remains evenly scaled across depth. This is appropriate for a typographic/logo presentation where perspective distortion is not the visual focus.

The two choices are not inconsistent. They are different camera decisions for different compositions.

---

# 9. Android screen integration

The updated MainActivity.kt introduces two new section containers and two new setup methods:

- setupHomeCustomLogoSection()
- setupHomeImperialLogoSection()

The Activity:

1. finds the included layout containers;
2. binds the SurfaceView, buttons, radio group, seek bars and labels;
3. attaches Play/Pause/Reset listeners;
4. maps slider progress to model rotation or speed;
5. changes the renderer's color-style enum when a radio button changes;
6. switches visible sections through the navigation drawer.

The new screens are included in activity_main.xml, and the drawer entries are added to nav_menu.xml.

## 9.1 Rotation slider mapping

The UI maps slider progress to an angle by:

~~~kotlin
val angle = progress - 180f
renderer.rotY = angle
~~~

Therefore progress 195 produces +15 degrees; progress 170 produces −10 degrees; progress 205 produces +25 degrees; progress 165 produces −15 degrees.

## 9.2 Rotation speed

The speed slider converts progress into a multiplier:

~~~kotlin
val speed = progress.coerceAtLeast(10) / 100f
surfaceView.rotationSpeed = speed
~~~

A progress value of 100 means 1.00×. The lower bound prevents a zero speed.

## 9.3 Play, pause and reset

The Play button enables the renderer's auto-rotation flag and starts the timer. Pause disables the flag. Reset restores the initial rotations, scale, speed and material mode.

The SurfaceView's TimerTask updates the Y angle periodically and requests a frame. The touch handler also adjusts X/Y rotation from finger movement.

---

# 10. Source-level engineering audit

The uploaded source is a useful demonstration project, but it is not yet a robust reusable 3D text/mesh engine. The following findings are documented next to the original code so future modifications do not repeat the same problems.

## 10.1 AGENTIC mesh construction findings

| Finding | Consequence | Recommended correction |
|---|---|---|
| createExtrudedMesh() accepts sideIndices but never uses it | Dead parameter makes the API misleading | Remove the parameter or implement explicit side-index input |
| Back-cap triangles reuse front winding | Back faces have inconsistent outward orientation | Reverse each back triangle's index order |
| Several letter outlines combine multiple disconnected rectangles/regions into one flat point array | The automatic edge loop connects unrelated components | Store each contour/component separately and build side walls per contour |
| O is built from one outer ellipse only | No inner counter/hole exists, so it behaves like a filled oval rather than a typographic O | Add an inner contour and triangulate the polygon-with-hole correctly |
| G/C/S/R front triangle lists do not reference every sampled contour point | Some sampled outline vertices are unused; the surface can be incomplete | Build a contour-aware triangulation and validate every boundary segment |
| Graduation-cap builder appends thirteen arc samples but indices reference only a subset | Several appended vertices do not take part in any triangle | Complete the dome topology or remove unused samples |
| AGENTIC cubic sampler is tested but not used by the current glyph builders | Test coverage proves the helper, not the final glyph tessellation | Add a glyph that consumes the cubic samples and test its mesh |
| The current color mesh path uses 16-bit indices without validating the total vertex count | Large future logo meshes could overflow a Short index | Assert vertex count ≤ 65,536 and every decoded unsigned index is in range |

### Why disconnected contours must be separate

The side-wall loop assumes front2D is a single ordered, closed boundary. For an outline with multiple separate rectangles (for example, the spine and bars of E), treating every coordinate pair as one contour adds a side wall from the end of one rectangle to the start of the next.

A robust model should represent:

~~~text
Glyph
  |
  +-- Contour 1: closed polygon
  +-- Contour 2: closed polygon
  +-- Contour 3: closed polygon
  |
  +-- Front triangulation with holes/counters
  +-- Back triangulation
  +-- Side walls for each contour
~~~

This is the same distinction used in vector fonts and polygon tessellators: a glyph can have an outer boundary and one or more inner counters.

## 10.2 IMPERIAL mesh construction findings

| Finding | Consequence | Recommended correction |
|---|---|---|
| calculateNormals() sets every normal to (0,0,+1) or (0,0,−1) based only on vertex Z | Side-wall faces receive front/back normals and light incorrectly | Generate normals per face or split vertices and assign face normals |
| A/E/L contain front/back triangles but do not build all connecting side faces | These meshes are not fully closed extrusions | Add perimeter side quads for every front/back boundary edge |
| P back-loop triangle uses a front-side anchor index | Some triangles cross between front and back regions unexpectedly | Use the corresponding back anchor and validate each index/face |
| R appends a front/back leg but does not add every leg side wall | The sloping leg may remain an open shell | Add four boundary walls around the leg and merge/bridge its joint with the P |
| No index-array bounds assertion exists in LetterMesh | A wrong manually authored index can read outside the vertex records | Check index count, min/max and all unsigned index references before buffer creation |

The 28-record M shape is explicitly hand-indexed and is a useful study example. It is not a substitute for a general glyph tessellator.

## 10.3 Normal-matrix correctness

The AGENTIC renderer builds the normal matrix by copying the upper-left 3×3 section of the model matrix. The Imperial vertex shader uses mat3(uModelMatrix) multiplied by aNormal.

For pure rotations and uniform scale, this keeps normal directions aligned after normalization. If the renderer later applies non-uniform scale or shear, this is not mathematically correct.

The general normal matrix is:

\[
N=(M^{-1})^T
\]

where M is the linear 3×3 part of the model transform. Calculate the inverse-transpose and upload it as a mat3. Keep the normal and position transforms in the same coordinate space as the light and view vectors.

## 10.4 Shader/program validation

Both uploaded renderers compile and link shaders but do not check:

- GL_COMPILE_STATUS;
- GL_LINK_STATUS;
- shader/program info logs;
- attribute/uniform handles for −1.

A blank logo can therefore be difficult to diagnose. Add compile/link status checks and log the info log before drawing.

The renderers also query attribute and uniform locations in every frame. These locations are fixed for a successfully linked program, so retrieve and cache them once in onSurfaceCreated().

## 10.5 Timer and GL-thread ownership

The uploaded SurfaceViews use java.util.Timer / TimerTask to update renderer rotation values. These callbacks run on a timer thread, while rendering uses GLSurfaceView's GL thread and touch callbacks normally run on the UI thread.

Direct unsynchronized writes create a data race. The renderer's frame loop may observe a stale or partially updated state.

Recommended options:

- send rotation/state changes with queueEvent { ... };
- keep animation state entirely on the GL thread;
- use elapsed frame time (delta time) rather than adding a fixed angle per TimerTask;
- stop/pause animation in Activity lifecycle callbacks;
- use RENDERMODE_WHEN_DIRTY when animation is stopped, and switch to continuous mode only while animating.

The uploaded code uses RENDERMODE_CONTINUOUSLY and also calls requestRender() from the timer. In continuous mode the timer's request is redundant because frames are already being requested. Either rendering strategy can work, but the two should not be mixed without a reason.

---

# 11. Libraries, classes and data structures

| API / structure | Purpose in this project |
|---|---|
| GLSurfaceView | Embeds an EGL/OpenGL surface in the Android view hierarchy |
| GLSurfaceView.Renderer | Defines surface creation, resize and frame callbacks |
| GLES20 | ES 2.0 shader, attribute, uniform and indexed draw API |
| Matrix | Builds model, view, projection and per-glyph transforms |
| FloatArray | Compact contiguous XYZ, normal and RGBA data |
| ShortArray | 16-bit index data for GLES20 GL_UNSIGNED_SHORT |
| ByteBuffer.allocateDirect | Allocates direct native-facing memory |
| FloatBuffer | Typed view over direct bytes for float attributes |
| ShortBuffer | Typed view over direct bytes for mesh indices |
| Pair<Mesh, Float> | Associates a reusable glyph mesh with an X placement |
| Array<...> | Stores the ordered glyph layout for each word row |
| MutableList<Float> | Allows dynamic vertex/normal/color/index construction before converting to primitive arrays |
| Pair<Float,Float> | Represents a 2D curve sample |
| Timer/TimerTask | Uploaded animation tick source; see threading/lifecycle audit |
| MotionEvent | Converts finger movement into rotation deltas |
| SeekBar | Controls angle and animation speed |
| RadioGroup | Selects material/color style |
| JUnit 4 | Runs JVM-side math and source-structure tests |

No external 3D engine is used. The implementation explicitly constructs geometry and drives the OpenGL ES pipeline.

---

# 12. Uploaded test report and what it does (and does not) prove

The updated ZIP contains Gradle XML test reports timestamped 2026-12-18 15:40 UTC. The archive reports:

| Recorded test report | Suites | Tests | Failures | Errors |
|---|---:|---:|---:|---:|
| All testDebugUnitTest XML reports in the archive | 13 | 32 | 0 | 0 |
| CustomLogoMathTest | 1 | 3 | 0 | 0 |
| ImperialLogoMathTest | 1 | 3 | 0 | 0 |

The custom-logo tests check cubic Bézier sampling, ellipse-arc sampling and object initialization. The Imperial tests check the 28-vertex M array, quadratic Bézier endpoints/midpoint and model initialization.

These are useful checks, but they do not prove that every glyph is a closed manifold, that every triangle index describes the intended shape, that side normals are correct or that the GPU output is visually perfect. The source audit records those remaining issues.

The archive also contains a debug APK built after the source additions. It is not copied into this repository module because build outputs should be reproduced rather than version-controlled.

---

# 13. Recommended engineering workflow for extending the project

## Phase A — Verify the existing screen

1. Open the AGENTIC CLASSROOM section from the drawer.
2. Verify the cap and both text rows are visible.
3. Rotate around X and Y to inspect the sides and back.
4. Switch cyan/gold styles.
5. Pause and resume animation.
6. Repeat for the IMPERIAL wordmark with white/blue styles.

## Phase B — Validate every mesh before drawing

For every mesh, assert:

- vertices.size % 3 == 0;
- normals.size == vertices.size;
- colors.size == (vertices.size / 3) * 4 when a color array is present;
- indices.size % 3 == 0;
- every index decoded as unsigned Short is between zero and vertexCount−1;
- every vertex referenced by an intended face is used;
- there are no zero-area triangles unless deliberately used at a collapsed feature;
- the front/back cap winding is opposite;
- side-wall winding points out of the solid.

## Phase C — Repair the AGENTIC tessellation

1. Replace the single flat outline array with explicit contours.
2. Represent holes/counters separately (especially O and any closed bowls).
3. Use a proper polygon tessellator or ear-clipping algorithm for each filled contour.
4. Generate side walls per contour.
5. Reverse back-cap winding.
6. Use the cubic Bézier sampler for at least one curved glyph and test the resulting mesh.
7. Build the graduation cap dome with indices that cover the entire sampled profile.

## Phase D — Repair the Imperial extrusion

1. Keep separate front, back and side vertex records.
2. Calculate normals from triangle geometry or explicit face orientation.
3. Add missing side walls to A/E/L and close all open boundaries.
4. Correct the P back-loop anchor.
5. Rebuild R as one topologically connected mesh rather than two merely overlapping shells.
6. Run index validation before allocating GPU buffers.

## Phase E — Harden the renderers

1. Check shader compilation and program linking.
2. Cache all attribute/uniform locations.
3. Use a correct inverse-transpose normal matrix for general transforms.
4. Keep light, view and vertex positions in one coordinate space.
5. Move mutable animation state onto the GL thread.
6. Drive animation using elapsed time rather than a fixed increment per timer callback.
7. Pause the GL surface and timer when the Activity is stopped.
8. Test on an emulator/device with OpenGL ES 2.0 support.

---

# 14. Key concepts to remember

- A 3D logo is a composition of reusable meshes, not a text string passed directly to OpenGL.
- Each glyph begins as 2D contour geometry, then gains thickness through front/back copies and side walls.
- A vertex is a complete attribute record: position, normal and optionally color.
- Separate vertex records are necessary at hard edges when a shared coordinate needs different normals or colors.
- Indexed triangle lists let multiple faces reuse the same vertex records.
- Curved glyphs can be sampled from cubic/quadratic Bézier equations or from analytic ellipse arcs; these are different mathematical constructions.
- Blinn–Phong shading adds ambient, diffuse and specular terms for a stylized metallic surface.
- Normals must be transformed with an inverse-transpose matrix under general non-uniform transforms.
- Glyph outlines with holes or disconnected components need contour-aware tessellation, not one automatic loop over all points.
- The GL thread owns GPU operations; UI and timer threads must hand off renderer state safely.
- Unit tests for a curve helper do not prove that the final mesh is topologically correct or visually correct.

## Related modules

- [07 — 3D Pyramids, Per-Vertex Color, Indexed Cubes and Rotation](../07-opengl-es-3d-pyramid-indexed-cube-rotation/README.md)
- [08 — Advanced 3D Characters and Bézier Surfaces](../08-opengl-es-advanced-3d-characters-bezier-surfaces/README.md)
- [09 — Sphere Meshes and Arbitrary 3D Forms](../09-opengl-es-sphere-meshes-arbitrary-3d-forms/README.md)
- [06 — OpenGL ES 2D Shape Rendering](../06-opengl-es-2d-shapes/README.md)
