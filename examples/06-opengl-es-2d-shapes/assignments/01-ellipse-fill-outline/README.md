# 2D Geometry with OpenGL ES — Hollow Shapes, Triangulation, Vertex Buffers and an Ellipse

> A from-first-principles companion to the course transcript and screenshots uploaded on 7 December 2026. This guide follows the lecture's order, then audits the Kotlin implementation in Test2.zip and explains how to reason about it as an engineer.

## Start with the picture

A 2D shape in OpenGL ES is still made from 3D vertices. Each vertex has X, Y and Z. For a flat 2D drawing, X and Y vary while Z is held constant. OpenGL ES does not offer a built-in hexagon, rectangle, circle or ellipse primitive: the application supplies vertex data and tells OpenGL how to interpret it.

![Hollow and filled primitive modes](assets/primitives-hollow-vs-filled.svg)

The core pipeline is:

**shape mathematics → vertex array → direct buffer → vertex attribute → primitive assembly → shader → framebuffer**

The assignment adds one important idea: the same position buffer can be drawn twice with different primitive modes and different uniform colours to produce a filled ellipse with an outline.

![One ellipse buffer, two draw passes](assets/ellipse-render-pass-flow.svg)

---

## 1. Why draw a 2D object using a 3D graphics API?

The transcript starts by noting that OpenGL is normally associated with 3D graphics, but can also be used for 2D applications. The method is to place the shape on a plane in 3D space, usually the XY plane, and keep the depth coordinate fixed.

For example, these points are all on one plane:

~~~text
(x0, y0, z0)
(x1, y1, z0)
(x2, y2, z0)
...
~~~

The first two coordinates describe the drawing. The third coordinate gives the plane's depth in the chosen coordinate system.

### Important: Z = 1 in the lecture example, Z = 0 in the uploaded renderer

The lecture transcript and the triangle/square slide use Z = 1. The uploaded Kotlin ellipse renderer sets every generated Z to 0 and positions the camera at (0,0,1), looking towards (0,0,0). Both are possible coordinate choices, but the model coordinates, camera and projection must agree.

Do not memorize “2D objects always have Z = 1” or “2D objects always have Z = 0”. The rule is: **choose a plane and make the camera/view/projection setup consistent with it.**

The transcript also says OpenGL is optimized to produce photorealistic graphics. Treat that as motivation, not a technical guarantee. OpenGL ES is a low-level GPU graphics API; it can render photorealistic, stylized, flat-colour or wireframe images. Realism depends on geometry, textures, lighting, materials, shaders and rendering techniques. It is not automatically more performant than Android Canvas for every 2D task.

## 2. Hollow objects versus filled objects

![Hollow versus filled primitives](assets/primitives-hollow-vs-filled.svg)

A primitive mode defines how OpenGL assembles submitted vertices.

### Hollow / outline geometry

- **GL_LINE_STRIP** connects each vertex to the next. It does not automatically connect the final vertex back to the first.
- **GL_LINE_LOOP** connects adjacent vertices and automatically closes the final-to-first edge.

For a hollow diamond, pass its four corner vertices in order and use GL_LINE_LOOP. You do not need to repeat the first vertex at the end. If you use GL_LINE_STRIP instead, append the first point again to close the outline.

### Filled geometry

- **GL_TRIANGLES** consumes independent groups of three vertices. Every three vertices make one triangle.
- **GL_TRIANGLE_STRIP** reuses recent vertices as each new vertex extends a connected strip of triangles.
- **GL_TRIANGLE_FAN** uses the first vertex as a shared centre and makes one triangle for each adjacent pair along the perimeter.

A key distinction: line primitives describe edges. Triangle primitives describe filled regions. A line loop around a square is still only an outline; to fill it, the square must be represented by one or more triangles.

## 3. Why does a square use six vertices instead of four?

A square has four unique geometric corners, but GL_TRIANGLES needs groups of three vertices. Split the square into two triangles. If drawing with a non-indexed vertex array, list all three vertices of the first triangle and all three vertices of the second triangle. The two corners on the shared diagonal appear twice, so the array contains six vertex records.

![Square split into two triangles](assets/square-triangulation-and-indices.svg)

The lecture screenshot's arrays are equivalent to:

~~~java
static float triangleVertex[] = {
     0.0f,  1.0f, 1.0f,
    -1.0f, -1.0f, 1.0f,
     1.0f, -1.0f, 1.0f
};

static float squareVertex[] = {
     1.0f,  1.0f, 1.0f,
    -1.0f,  1.0f, 1.0f,
     1.0f, -1.0f, 1.0f,

     1.0f, -1.0f, 1.0f,
    -1.0f,  1.0f, 1.0f,
    -1.0f, -1.0f, 1.0f
};
~~~

Read each group of three floats as one XYZ vertex. The triangle array has 9 floats, so it contains 9 / 3 = 3 vertices. The square array has 18 floats, so it contains 18 / 3 = 6 vertices. Six vertices produce two triangles.

### The repository's alternative: four vertices plus an index buffer

The existing OpenGL shape renderer in this repository stores four unique square corners and uses the index list:

~~~kotlin
val sqIndices = shortArrayOf(0, 1, 2, 0, 2, 3)

GLES20.glDrawElements(
    GLES20.GL_TRIANGLES,
    6,
    GLES20.GL_UNSIGNED_SHORT,
    squareIndexBuffer
)
~~~

The six index values say which of the four stored corners form the two triangles. This is an **indexed mesh**. It avoids duplicating the two shared diagonal vertices.

Both layouts describe the same square. The lecture shows non-indexed GL_TRIANGLES; the repository's existing renderer shows indexed GL_TRIANGLES. Learn both because real meshes commonly reuse vertices across neighbouring faces.

### Winding order matters

The order of vertices determines a triangle's winding (clockwise or counter-clockwise when viewed from the chosen side). If face culling is enabled, the GPU can discard front- or back-facing triangles based on that winding. The examples here are 2D and do not enable culling, but consistent winding becomes important when the mesh is extended to 3D.

## 4. How triangles represent polygons, pentagons and circles

A filled polygon is tessellated: divide its interior into triangles, then submit those triangles.

For a simple, non-self-intersecting polygon with N boundary vertices and no holes, a triangulation contains N − 2 triangles. That explains the transcript's pentagon example: 5 − 2 = 3 triangles.

The important engineering distinction is between **triangulation in general** and **a triangle fan in particular**:

- A convex polygon can be filled conveniently with a triangle fan.
- A star-shaped polygon may also work with a suitable fan centre.
- An arbitrary concave polygon is not guaranteed to work with a fan from one centre. Use a proper polygon triangulation/tessellation algorithm and submit the resulting triangles or indices.
- Polygons with holes need a tessellator that supports holes; a simple fan is not enough.

A circle is not a native GL primitive in OpenGL ES 2.0. Approximate it with a regular polygon or a fan with many small triangles. Increasing the segment count makes the outline smoother, at the cost of more vertices and more work.

The transcript mentions generating circle points by using symmetry across four quadrants. This is a valid optimisation/teaching approach, but the uploaded ellipse code uses a simpler full-angle loop from 0 to 2π. It does not explicitly mirror four quadrant arrays.

## 5. Centre the model around the origin

The transcript recommends defining the object around its own origin rather than placing every vertex in the positive X/Y quadrant.

For a square with width 2, for example, local coordinates can range from −1 to +1 on both axes. The centre is (0,0). This makes rotations easier because rotation naturally happens around the origin.

If the model is already centred and does not need to move, rotate or scale, the model transform can be the identity matrix. The lecture says that the model matrix is not needed in that special case. In a general graphics pipeline we still describe the combined transform as:

\[
p_{clip}=P\,V\,M\,p_{model}
\]

Here M is simply the identity when no model transform is required, so the result is effectively P × V × p. The model coordinate system still exists; the model transform just does no work.

In the uploaded ellipse renderer:

~~~kotlin
Matrix.setIdentityM(modelMatrix, 0)

Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, tempMatrix, 0)
~~~

The ellipse is centred at the origin, so this identity model matrix is appropriate. The renderer uses an orthographic projection for the 2D shape. The lecture's earlier slides also discuss perspective projection; do not confuse the perspective camera lesson with this assignment's orthographic 2D view.

## 6. Convert the vertex array into a GPU-readable buffer

![From vertex array to GPU buffer](assets/vertex-array-to-gpu-buffer.svg)

The transcript shows:

~~~java
ByteBuffer bb = ByteBuffer.allocateDirect(triangleVertex.length * 4);
bb.order(ByteOrder.nativeOrder());
vertexBuffer = bb.asFloatBuffer();
vertexBuffer.put(triangleVertex);
vertexBuffer.position(0);

vertexCount = triangleVertex.length / COORDS_PER_VERTEX;
~~~

Understand every line and every unit:

| Code | What it means |
|---|---|
| triangleVertex.length | Number of float components, not number of vertices |
| × 4 | One Java float occupies 4 bytes |
| allocateDirect | Allocates direct native memory suitable for graphics/native access |
| nativeOrder | Uses the device's native byte order |
| asFloatBuffer | Creates a FloatBuffer view over the allocated bytes |
| put(array) | Copies the array values into the buffer |
| position(0) | Resets the buffer cursor to the first element |
| length / 3 | Converts XYZ component count into vertex-record count |

For one triangle:

\[
3\text{ vertices}\times3\text{ components}=9\text{ floats}
\]

\[
9\text{ floats}\times4\text{ bytes}=36\text{ bytes}
\]

For the lecture's six-vertex square, the positions occupy 18 floats = 72 bytes. In the indexed repository representation, four XYZ vertices occupy 12 floats = 48 bytes, plus six 16-bit indices = 12 bytes.

**Never confuse these counts:** components, vertices, bytes and index entries are different units.

## 7. Tell the shader where each vertex is stored

The transcript discusses the vertex attribute pointer. The important code pattern is:

~~~java
int positionHandle =
    GLES20.glGetAttribLocation(mProgram, "aVertexPosition");

GLES20.glEnableVertexAttribArray(positionHandle);

GLES20.glVertexAttribPointer(
    positionHandle,
    COORDS_PER_VERTEX,
    GLES20.GL_FLOAT,
    false,
    vertexStride,
    vertexBuffer
);
~~~

glGetAttribLocation finds the linked shader input by name. glEnableVertexAttribArray enables its array. glVertexAttribPointer tells OpenGL how to read each record.

For tightly packed XYZ floats:

\[
stride=3\times4=12\text{ bytes}
\]

The pointer's stride parameter is measured in **bytes**, not in floats or vertices.

### Why does the pointer appear in more than one draw function?

The transcript points out that the vertex attribute pointer is configured before drawing and can also be configured inside a draw function. For a single object, repeating identical setup may be redundant. For multiple objects, the same shader program can be reused: before each draw, point the attribute to the correct object's vertex buffer and issue its draw call.

A useful way to think about it:

~~~text
same shader program
  ├── set attribute pointer to triangle buffer → draw triangle
  ├── set attribute pointer to square buffer   → draw square
  └── set attribute pointer to ellipse buffer  → draw ellipse
~~~

The program describes **how to process inputs**. The buffer pointer describes **which data the next draw reads**.

## 8. Colour is shader data, not Android Paint

The lecture screenshot shows a vertex shader that assigns red:

~~~glsl
attribute vec3 aVertexPosition;
uniform mat4 uMVPMatrix;
varying vec4 vColor;

void main() {
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
    vColor = vec4(1.0, 0.0, 0.0, 1.0);
}
~~~

The four values in vec4 are Red, Green, Blue and Alpha (RGBA). A value of (1,0,0,1) means full red, no green, no blue, fully opaque. The fragment shader receives the varying and writes it:

~~~glsl
precision lowp float;
varying vec4 vColor;

void main() {
    gl_FragColor = vColor;
}
~~~

Because the vertex shader assigns the same red value to every vertex, all fragments produced by the triangle receive red.

### Important correction: RGBA means four channels, not automatically four bytes

The transcript calls these four bytes. RGBA itself describes four components/channels; it does not dictate the storage type. In the screenshot, vec4(1.0, 0.0, 0.0, 1.0) is four floating-point components. In the ellipse implementation, colours are also passed as FloatArray values to a vec4 uniform. An application could store colour attributes as normalized bytes, but that is a different buffer format.

Alpha 1.0 means opaque. Alpha below 1.0 does not make an object transparent by itself; blending must also be configured if fragment alpha is to combine with the framebuffer. This assignment uses alpha 1.0 and does not enable blending.

## 9. The assignment implementation: draw an ellipse and its border

The uploaded Test2.zip contains a new OpenGL ES ellipse feature. The exact component source is preserved beside this guide:

- [OpenGLEllipseRenderer.kt](source/OpenGLEllipseRenderer.kt)
- [OpenGLEllipseSurfaceView.kt](source/OpenGLEllipseSurfaceView.kt)
- [fragment_opengl_ellipse.xml](source/fragment_opengl_ellipse.xml)
- [OpenGLEllipseMathTest.kt](source/OpenGLEllipseMathTest.kt)
- [Activity and navigation integration notes](MainActivity-Integration.md)

The default renderer values are:

| Property | Default | Meaning |
|---|---:|---|
| semiAxisA | 0.45 | Horizontal semi-axis |
| semiAxisB | 0.70 | Vertical semi-axis |
| segmentsCount | 72 | Number of edge segments |
| fillColorRGBA | (0.55, 0.02, 0.02, 1) | Deep red / maroon |
| borderColorRGBA | (0, 0.85, 0, 1) | Bright green |
| borderWidthPx | 6 | Requested outline width in pixels |

The renderer clears to black. It uses one vertex shader, one fragment shader, one linked program and one position buffer. It changes the uColor uniform between two draw calls.

### 9.1 The ellipse equation

An ellipse centred at the origin is parameterised by:

\[
x(\theta)=a\cos\theta,\qquad
y(\theta)=b\sin\theta
\]

\[
z(\theta)=0,\qquad 0\leq\theta\leq2\pi
\]

- a is the horizontal semi-axis.
- b is the vertical semi-axis.
- If a = b = r, the ellipse becomes a circle of radius r.
- If a and b differ, the ellipse is wider or taller depending on which is larger.

The code samples the angle at evenly spaced intervals:

\[
\theta_i=\frac{2\pi i}{N},\quad i=0,1,\ldots,N
\]

Then it computes X and Y using cosine and sine. The last sample at 2π repeats the first point at 0°. That duplicate is intentional for closing the filled fan without a gap.

![Ellipse geometry, fan and border](assets/ellipse-fan-and-border.svg)

### 9.2 Why does the buffer contain N + 2 vertices?

For N segments:

- 1 centre vertex.
- N unique perimeter points.
- 1 repeated perimeter point to close the fan.

Therefore:

\[
V=1+(N+1)=N+2
\]

Every position has X, Y and Z, so:

\[
\text{floatCount}=3(N+2)
\]

For N = 72:

\[
V=74,\qquad\text{floatCount}=74\times3=222
\]

\[
\text{bytes}=222\times4=888
\]

The array in the renderer is exactly this size. The test checks the centre, the point at 0°, the point at 90°, and the total component count.

### 9.3 Pass 1 — fill the interior with GL_TRIANGLE_FAN

~~~kotlin
GLES20.glUniform4fv(colorHandle, 1, fillColorRGBA, 0)
GLES20.glDrawArrays(
    GLES20.GL_TRIANGLE_FAN,
    0,
    segmentsCount + 2
)
~~~

The first vertex is the centre. The remaining vertices walk around the ellipse perimeter. A fan with N + 2 vertices generates N triangles. With 72 segments, it generates 72 filled triangles.

### 9.4 Pass 2 — draw the outline with GL_LINE_LOOP

~~~kotlin
GLES20.glLineWidth(borderWidthPx)
GLES20.glUniform4fv(colorHandle, 1, borderColorRGBA, 0)
GLES20.glDrawArrays(
    GLES20.GL_LINE_LOOP,
    1,
    segmentsCount
)
~~~

The first value, 1, skips the centre vertex. The count, segmentsCount, selects only the 72 unique perimeter points. GL_LINE_LOOP connects the final point back to the first automatically.

Why not use the fan buffer's repeated closing point too? Because GL_LINE_LOOP already closes itself. Omitting the duplicate means the border consists of exactly the N unique perimeter vertices.

### 9.5 Why the shader is reused

The fragment shader is:

~~~glsl
precision mediump float;
uniform vec4 uColor;

void main() {
    gl_FragColor = uColor;
}
~~~

There is no per-vertex colour or varying in this ellipse shader. The same uniform is changed before each draw:
1. Set uColor to the fill RGBA and draw the triangle fan.
2. Set uColor to the border RGBA and draw the line loop.

The position buffer, attribute pointer and linked program are reused. This is a useful graphics pattern: **same geometry, different primitive interpretation and render state**.

### 9.6 Aspect ratio and orthographic projection

The ellipse renderer sets:

~~~kotlin
val aspect = width.toFloat() / Math.max(1, height).toFloat()
Matrix.orthoM(
    projectionMatrix, 0,
    -aspect, aspect,
    -1.0f, 1.0f,
    -1.0f, 1.0f
)
~~~

The visible vertical world range is −1 to +1. The horizontal range expands or contracts according to width / height. This keeps one unit of world-space X the same pixel scale as one unit of world-space Y, so a circle with a = b remains circular on a non-square surface.

The view matrix places the eye at (0,0,1), looks towards (0,0,0), and uses +Y as up. The ellipse points lie on z=0. The model matrix is identity because the shape is already centred and is not being translated, rotated or scaled in this feature.

## 10. What the Android UI does

The assignment layout contains a GLSurfaceView-based drawing surface and a controls panel.

- Fill colour buttons change the fill uniform: Deep Red, Blue, Green, Gold and Purple.
- Border colour buttons change the outline uniform: Green, Yellow, Cyan and White.
- The horizontal semi-axis SeekBar maps progress to a value from 0.05 to 1.00.
- The vertical semi-axis SeekBar uses the same mapping.
- When a slider changes, the Activity updates the label and asks the renderer to rebuild its ellipse vertices.

The XML defaults are progress 45 and 70, corresponding to a=0.45 and b=0.70. The minimum progress is clamped to 5 in the Activity and the renderer clamps segment count to at least 12.

See [MainActivity-Integration.md](MainActivity-Integration.md) for the actual Activity fields, setup sequence, button callbacks, sliders, navigation item and layout include used in Test2.zip.

## 11. Screenshot-by-screenshot map

The seven files were uploaded in this order. Upload #2 is a 72×43 nearly blank crop and contains no readable technical content, so no concept has been inferred from it.

| Upload | Screenshot content | Where it is explained |
|---|---|---|
| 01 — 145513 | Hollow versus filled objects; line strip/loop and triangle primitives | Sections 1–2 |
| 02 — 145812 | Tiny blank/white crop | No technical content inferred |
| 03 — 145825 | Triangle and square XYZ arrays; square duplicates two corners | Sections 3 and 5 |
| 04 — 145921 | Model coordinates, world coordinates, view matrix and MVP expression | Section 5 |
| 05 — 150008 | ByteBuffer allocation, FloatBuffer, position reset and vertex count | Sections 6–7 |
| 06 — 150404 | Vertex and fragment shader; constant red RGBA varying | Section 8 |
| 07 — 150802 | Example triangle, square/rectangle, pentagon and triangulated polygon | Sections 3–4 |

## 12. Engineering review of the submitted implementation

The following are review findings from the actual Kotlin/XML in Test2.zip. They are learning opportunities, not a claim that the archived assignment failed.

### A. Renderer state is updated from the UI thread

The SeekBar and colour callbacks run on the Android UI thread. GLSurfaceView invokes onDrawFrame on its GL rendering thread. The wrapper currently writes semiAxisA, semiAxisB, segmentsCount, isBufferDirty, colour arrays and border width directly from the UI thread while the renderer reads them on the GL thread.

That is shared mutable state without a clear thread hand-off. The Activity also reads renderer.semiAxisA or renderer.semiAxisB directly to preserve the other dimension; those are UI-to-GL cross-thread reads too. Keep the current a, b and segment count in UI-owned state, then enqueue the complete parameter snapshot. Use GLSurfaceView.queueEvent { ... } for renderer mutations so updates execute on the GL thread. Group related parameter changes into one queued operation. Android's official GLSurfaceView reference describes queueEvent as a mechanism for communicating with the renderer thread.

### B. Activity lifecycle forwarding is missing in the uploaded MainActivity

The uploaded MainActivity has no Activity onPause/onResume overrides forwarding lifecycle events to the GLSurfaceView instances. Android's GLSurfaceView reference says clients should notify their views on pause and resume, typically from Activity lifecycle callbacks. Add forwarding for both OpenGL surface views. This helps stop the rendering thread when the Activity is stopped and allows it to resume/recreate the EGL context correctly.

### C. The requested 6-pixel line width is not guaranteed

The code calls glLineWidth(6.0f). OpenGL ES implementations are required to support width 1, but wider line support depends on the implementation. Query GL_ALIASED_LINE_WIDTH_RANGE and clamp the requested value to the device-supported range. For a reliably thick outline across devices, consider constructing the border as a narrow triangle strip instead of relying on wide GL lines.

### D. Shader compilation and linking are not validated

The loadShader helper compiles the shader but does not inspect GL_COMPILE_STATUS or report the shader info log. Program linking is also unchecked. A robust renderer should:
1. Check the returned shader/program handles.
2. Check compile status and print the shader info log when it fails.
3. Check link status and print the program info log when it fails.
4. Avoid drawing with a failed program.
5. Rebuild context-specific resources if the EGL context is recreated.

### E. Attribute and uniform locations are queried every frame

The renderer calls glGetAttribLocation and glGetUniformLocation inside onDrawFrame. These locations are stable for a particular linked program. Resolve and cache them after a successful link, then refresh them when the program/context is recreated.

The frame also allocates a new tempMatrix FloatArray each time. Reuse a renderer field to avoid repeated allocations.

### F. Continuous rendering is unnecessary for a static ellipse

The SurfaceView uses RENDERMODE_CONTINUOUSLY. This is simple and works, but keeps requesting frames even when the ellipse is unchanged. For a mostly static assignment screen, consider RENDERMODE_WHEN_DIRTY and call requestRender after a queued state update. Keep continuous mode if animation is later added.

### G. Alpha does not automatically blend

The default fill and border alpha values are 1.0, so the result is opaque. If a future UI exposes alpha below 1.0, explicitly configure blending (for example, source-alpha blending) and think about render order. Just writing alpha to uColor is not enough.

### H. The assignment is a flat-colour 2D mesh, not a lit 3D object

The ellipse uses no normals, texture coordinates, textures, material model, lighting calculation or depth-tested 3D scene. It is an excellent exercise in mesh construction and draw state, but these techniques are not yet physically based rendering.

## 13. What the ZIP's test report proves

The Test2.zip archive contains a Gradle test report for the task :app:testDebugUnitTest.

**19 tests passed.**

| Test suite | Tests | Failures |
|---|---:|---:|
| AffineMatrixTest | 3 | 0 |
| CameraProjectionMatrixTest | 3 | 0 |
| ExampleUnitTest | 1 | 0 |
| Homogeneous3DMatrixTest | 2 | 0 |
| OpenGLEllipseMathTest | 2 | 0 |
| OpenGLMathTest | 2 | 0 |
| PolygonLogicTest | 2 | 0 |
| QuaternionMathTest | 4 | 0 |
| **Total** | **19** | **0** |

The archived report lists 0 errors and 0 skipped tests as well. The ZIP also contains a debug APK. This is evidence of a build/test run represented in the supplied archive; it is not a fresh build performed while preparing this guide.

The two OpenGLEllipseMathTest cases validate trigonometric vertex coordinates, total float count, triangle-fan count and line-loop count. They do **not** create a live EGL/GLES context, prove that the shaders compile on a device, validate glLineWidth support, or compare the actual rendered pixels. A device/emulator graphics smoke test is still a different layer of testing.

## 14. Practice exercises

Try these without looking at the code first:

1. Write a four-vertex diamond and draw it with GL_LINE_LOOP. Change to GL_LINE_STRIP and explain the missing edge.
2. Use GL_TRIANGLES to draw a square. Count the float values and calculate the byte allocation.
3. Re-express the square as four unique vertices plus six indices. Explain why the image is unchanged.
4. Calculate the number of triangles required for a simple convex pentagon.
5. Explain why a fan from the centre is not a universal solution for every concave polygon.
6. Derive x=a cos θ and y=b sin θ at θ = 0°, 90°, 180° and 270°.
7. For N=36, calculate vertex records, position floats, bytes and fan triangles.
8. Explain why the fill draw starts at vertex 0 but the border draw starts at vertex 1.
9. Change a and b independently. Predict when the shape is a circle, wide ellipse or tall ellipse.
10. Explain why glUniform4fv is called twice but the fragment shader source remains unchanged.
11. Replace direct UI-thread writes with queueEvent and explain what thread now owns renderer state.
12. Query the actual line-width range and design a fallback when width 6 is unsupported.

### Answer key (short)

1. A line loop closes automatically; a line strip does not.
2. Four vertices × 3 floats = 12 floats = 48 bytes if stored once; six non-indexed triangle vertices = 18 floats = 72 bytes.
3. The index list references the same four corners for two triangles.
4. 5 − 2 = 3.
5. A concave polygon may not be star-shaped with respect to one centre; use tessellation.
6. (a,0), (0,b), (−a,0), (0,−b).
7. 38 vertices, 114 floats, 456 bytes, 36 fan triangles.
8. Index 0 is the fan centre; the outline should traverse perimeter vertices only.
9. a=b is a circle; a>b is wider; b>a is taller.
10. The same uniform is set to one colour for fill, then another for outline.
11. The queued mutation runs on the GL rendering thread.
12. Only width 1 is guaranteed; clamp or replace thick lines with triangle geometry.

## References

- [Android GLSurfaceView API reference](https://developer.android.com/reference/android/opengl/GLSurfaceView) — renderer thread, queueEvent, render modes and Activity lifecycle.
- [Android GLSurfaceView.Renderer reference](https://developer.android.com/reference/android/opengl/GLSurfaceView.Renderer) — renderer callbacks and thread ownership.
- [Khronos OpenGL ES 3.2 specification](https://registry.khronos.org/OpenGL/specs/es/3.2/es_spec_3.2.pdf) — supported line-width range and line rasterization.
- [OpenGL ES 2 glLineWidth reference](https://docs.gl/es2/glLineWidth) — width query and implementation support.

**The engineering idea to retain:** OpenGL does not know that your vertices are intended to be a square, circle or ellipse. You supply a mesh, define its memory layout, choose a primitive assembly rule and set the shader state. Once that model is clear, more complex 2D and 3D rendering becomes a sequence of understandable steps rather than a collection of mysterious API calls.
