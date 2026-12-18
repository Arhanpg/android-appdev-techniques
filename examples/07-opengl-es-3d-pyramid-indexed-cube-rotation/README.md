# 07. OpenGL ES 2.0 — 3D Pyramids, Per-Vertex Color, Indexed Cubes and Rotation

This lesson continues the OpenGL ES 2D-shape module. The earlier module introduced the programmable pipeline, vertex and fragment shaders, direct NIO buffers, vertex attributes, and transformation matrices. This module applies those ideas to three-dimensional geometry:

1. Build a four-sided pyramid from triangular faces.
2. Assign colors to individual vertices and let the rasterizer interpolate the colors.
3. Represent a cube with a compact vertex array and an index buffer rather than repeating every triangle vertex.
4. Rotate a model by composing 4 × 4 rotation matrices.

The companion project uploaded with this lesson contains an additional **pentagonal prism** renderer. It is documented separately below: a prism is not the same geometry as the four-sided pyramid or cube used in the lecture.

> **Scope and source fidelity.** The code snippets in the lecture are Java/OpenGL ES 2.0. The uploaded Android project is Kotlin and includes a pentagonal-prism implementation. Both are covered, but the lecture's Java arrays are not presented as if they were the project's Kotlin implementation.

> **Visual study diagrams:** [Pyramid faces](assets/3d-geometry/pyramid-faces.svg) · [Per-vertex color interpolation](assets/3d-geometry/vertex-color-interpolation.svg) · [Indexed cube and rotation](assets/3d-geometry/indexed-cube-rotation.svg)

> **Uploaded implementation:** [Pentagonal prism renderer](android-source/OpenGLPentagonPrismRenderer.kt) · [Interactive GLSurfaceView](android-source/OpenGLPentagonPrismSurfaceView.kt) · [Source snapshot notes](android-source/README.md)

## Learning outcomes

After working through this module, you should be able to:
- explain why a 3D solid is assembled from 2D triangle primitives;
- count vertices and floats from a geometry definition;
- construct a direct `FloatBuffer` and reset its position;
- keep position and color attributes aligned by vertex index;
- explain interpolation from vertex shader varying to fragment shader;
- use `glDrawElements()` with an integer index buffer;
- distinguish a vertex index from a byte offset and from a vertex count;
- create and combine model rotation matrices;
- explain why depth testing and a suitable camera are required to see a 3D object correctly.

---

# 1. From 2D triangles to a 3D solid

A 2D triangle is one plane. A 3D object can be assembled from multiple planes (faces) joined along edges. OpenGL ES 2.0's basic filled primitive is still the triangle: a square or quadrilateral face is represented by two triangles, and a triangular face is one triangle.

A four-sided pyramid has one apex, four base corners, four triangular side faces, and one square base. The square base is represented by two triangles. The lecture's first pyramid example deliberately draws only the four triangular side faces; the base is omitted.

## Coordinate model

The lecture uses this apex and four base corners:

| Vertex | Coordinate |
|---|---|
| Apex A | (0, 1, 0) |
| Base B | (−1, −1, 1) |
| Base C | (1, −1, 1) |
| Base D | (1, −1, −1) |
| Base E | (−1, −1, −1) |

The base is the square at y = −1. The apex is above its centre at y = 1.

```text
                  A (0, 1, 0)
                    /|\
                   / | \
                  /  |  \
                 /   |   \
        B -------+---+---- C
         \                 /
          \               /
           E ------------ D

     Base corners lie in the plane y = -1.
     The base itself is omitted in the first lecture example.
```

The projected base is a diamond in this view. Each colored triangular side face joins the apex to one edge of that base; the base itself is omitted from the first draw call.

![Four triangular side faces of the pyramid and the four base corners](assets/3d-geometry/pyramid-faces.svg)

## 1.1 Triangle-list representation

The lecture stores each triangle as three consecutive XYZ positions. For the four side faces, the same apex is repeated once in every face record:

```java
static float pyramidVertex[] = {
    // Front face: A, B, C
     0.0f,  1.0f,  0.0f,
    -1.0f, -1.0f,  1.0f,
     1.0f, -1.0f,  1.0f,

    // Right face: A, C, D
     0.0f,  1.0f,  0.0f,
     1.0f, -1.0f,  1.0f,
     1.0f, -1.0f, -1.0f,

    // Back face: A, D, E
     0.0f,  1.0f,  0.0f,
     1.0f, -1.0f, -1.0f,
    -1.0f, -1.0f, -1.0f,

    // Left face: A, E, B
     0.0f,  1.0f,  0.0f,
    -1.0f, -1.0f, -1.0f,
    -1.0f, -1.0f,  1.0f
};
```

There are four triangles and three vertices per triangle:

$$
N_{\\text{vertex records}}=4\\times3=12
$$

Each position record has three floats:

$$
N_{\\text{position floats}}=12\\times3=36
$$

The pyramid has only five geometrically unique points, but this non-indexed triangle list contains twelve position records because shared corners are repeated. This representation makes each submitted triangle explicit.

### Why the repeated apex is intentional

`glDrawArrays(GL_TRIANGLES, 0, vertexCount)` consumes each consecutive group of three vertices as a separate triangle. OpenGL does not infer that two equal XYZ triplets refer to the same conceptual corner. Repeating the apex is a straightforward way to construct four independent triangle records.

A later indexed representation can refer to shared records through indices. However, if the same position needs a different normal, UV coordinate, or color at a face boundary, a mesh may still need duplicated vertex records. An index refers to the complete attribute record, not only its position.

## 1.2 Direct buffer construction

The lecture transfers the Java float array into a direct NIO buffer:

```java
ByteBuffer bb =
    ByteBuffer.allocateDirect(pyramidVertex.length * 4);

bb.order(ByteOrder.nativeOrder());

FloatBuffer vertexBuffer = bb.asFloatBuffer();
vertexBuffer.put(pyramidVertex);
vertexBuffer.position(0);

int vertexCount = pyramidVertex.length / 3;
```

Line by line:
- `pyramidVertex.length` is a count of float elements.
- A Java `float` occupies four bytes, so the allocation is `length * 4`.
- `allocateDirect()` creates direct memory suitable for native access.
- `nativeOrder()` selects the platform's native byte order.
- `asFloatBuffer()` creates a float view over those bytes.
- `put()` copies all coordinate values.
- `position(0)` rewinds the buffer cursor before it is consumed.
- Dividing the float count by three gives the number of XYZ vertex records.

For this array, `vertexCount = 36 / 3 = 12`. The buffer capacity is 36 floats, or 144 bytes.

> **Common error visible in the supplied IDE screenshot:** `ByteBuffer.allocateDirect()` requires an integer capacity. Calling it with empty parentheses is incomplete. Use `pyramidVertex.length * 4` (or another correctly calculated byte capacity).

## 1.3 Vertex shader and draw call

The pyramid can reuse the shader setup introduced by the triangle example. A position attribute is supplied by the application and transformed by the MVP matrix:

```glsl
attribute vec3 aVertexPosition;
uniform mat4 uMVPMatrix;

void main() {
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
}
```

The Java draw method binds the position buffer and submits all twelve records:

```java
GLES20.glVertexAttribPointer(
    mPositionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer
);
GLES20.glEnableVertexAttribArray(mPositionHandle);

GLES20.glUniformMatrix4fv(
    mMVPMatrixHandle, 1, false, mvpMatrix, 0
);

GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount);
```

`3` means three components per vertex; `GL_FLOAT` describes each component's type; `false` means values are not normalized; `0` means tightly packed records; `vertexBuffer` is the source data. The draw count is vertices, not floats and not bytes.

The lecture also shows the constructor and `draw(float[] mvpMatrix)` method copied from the earlier triangle object. The constructor creates the buffer and shader program, then retrieves the attribute and uniform locations. The draw method uploads the matrix, configures the pointer and calls `glDrawArrays`.

## 1.4 Important visibility limitation

The first run in the lecture shows only a red triangular face. That is expected for the particular initial view and color setup: only the front-facing side is apparent. A 3D mesh needs a suitable camera/model orientation to reveal multiple faces. It also needs depth testing when faces overlap in screen space. The later cube and rotation lesson addresses the viewing problem.

---

# 2. Per-vertex color: one color value for every vertex

A position tells the pipeline where a vertex is. A color attribute tells it what color to associate with that vertex.

The lecture uses an RGBA color record:

$$
C=(R,G,B,A)
$$

Each component is a floating-point value conventionally in [0,1]. Examples:

| RGBA | Meaning |
|---|---|
| (1, 0, 0, 1) | Opaque red |
| (0, 1, 0, 1) | Opaque green |
| (0, 0, 1, 1) | Opaque blue |
| (1, 1, 1, 1) | Opaque white |

The lecture assigns red to the apex and green/blue values to base vertices. A face's vertices can have distinct colors, and the rendered interior can show a smooth gradient.

![Per-vertex RGBA values passed through the vertex shader and interpolated for fragments](assets/3d-geometry/vertex-color-interpolation.svg)

## 2.1 Pyramid color array

The color buffer must follow the same vertex ordering as the position buffer. The first RGBA record belongs to the first XYZ record, the second RGBA record to the second XYZ record, and so on. Written in the same face order as the position array:

```java
static float pyramidColor[] = {
    // Front face: A, B, C
    1.0f, 0.0f, 0.0f, 1.0f, // A: red
    0.0f, 1.0f, 0.0f, 1.0f, // B: green
    0.0f, 0.0f, 1.0f, 1.0f, // C: blue

    // Right face: A, C, D
    1.0f, 0.0f, 0.0f, 1.0f,
    0.0f, 0.0f, 1.0f, 1.0f,
    0.0f, 1.0f, 0.0f, 1.0f,

    // Back face: A, D, E
    1.0f, 0.0f, 0.0f, 1.0f,
    0.0f, 1.0f, 0.0f, 1.0f,
    0.0f, 0.0f, 1.0f, 1.0f,

    // Left face: A, E, B
    1.0f, 0.0f, 0.0f, 1.0f,
    0.0f, 0.0f, 1.0f, 1.0f,
    0.0f, 1.0f, 0.0f, 1.0f
};
```

This makes 12 vertex-color records × 4 floats = 48 floats. The apex color is repeated four times, just like its position.

A key alignment rule is `position record i ↔ color record i`. If the arrays have different ordering, the shader associates colors with the wrong corners.

## 2.2 Build the color buffer

```java
ByteBuffer cb =
    ByteBuffer.allocateDirect(pyramidColor.length * 4);
cb.order(ByteOrder.nativeOrder());

FloatBuffer colorBuffer = cb.asFloatBuffer();
colorBuffer.put(pyramidColor);
colorBuffer.position(0);
```

Because there are four components per color, the number of vertex colors is `pyramidColor.length / 4`. For this array, 48 / 4 = 12 color records, matching the 12 position records.

## 2.3 Pass color through the vertex shader

The vertex shader declares a color attribute and a varying:

```glsl
attribute vec3 aVertexPosition;
attribute vec4 aVertexColor;
uniform mat4 uMVPMatrix;
varying vec4 vColor;

void main() {
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
    vColor = aVertexColor;
}
```

`aVertexColor` is an attribute: it receives a separate value for each vertex. `vColor` is a varying: it carries the value from the vertex shader toward the fragment shader. The assignment forwards the current vertex's RGBA value.

The fragment shader receives the interpolated varying:

```glsl
precision mediump float;
varying vec4 vColor;

void main() {
    gl_FragColor = vColor;
}
```

The rasterizer interpolates the varying across the triangle. Conceptually, a fragment inside a triangle with vertices A, B and C receives a weighted combination:

$$
C_f=\\lambda_A C_A+\\lambda_B C_B+\\lambda_C C_C
$$

where the barycentric weights satisfy `λA + λB + λC = 1`; for a point inside the triangle, each weight is non-negative. The graphics pipeline performs this interpolation; the application does not calculate a separate color for every pixel.

The red apex and green/blue base corners create a smoothly changing color field over each triangular face. It is still one triangle per face: the gradient does not add geometry.

> **Alpha note:** an alpha value of 1.0 produces an opaque color. Alpha values alone do not guarantee blending with the framebuffer; blending must be enabled and configured when transparency is required.

## 2.4 Bind the color attribute in the draw method

After obtaining the attribute handle from the linked program, enable the array and describe its records:

```java
mColorHandle = GLES20.glGetAttribLocation(mProgram, "aVertexColor");
GLES20.glEnableVertexAttribArray(mColorHandle);
GLES20.glVertexAttribPointer(
    mColorHandle, 4, GLES20.GL_FLOAT, false, 0, colorBuffer
);
```

The four-component size is important: each color contains red, green, blue and alpha. The draw call then uses the position and color arrays together.

| Buffer | Components per record | Records | Floats | Bytes |
|---|---:|---:|---:|---:|
| Pyramid position | 3 (XYZ) | 12 | 36 | 144 |
| Pyramid color | 4 (RGBA) | 12 | 48 | 192 |

This is a parallel attribute-array layout: position and color live in different buffers but share the same record order.

---

# 3. Why the cube should use an index buffer

A cube has six square faces. Each square is split into two triangles: `6 × 2 = 12` triangles. Each triangle has three submitted vertex references, so a fully expanded triangle list contains `12 × 3 = 36` vertex records.

But a cube has only eight unique geometric corners. An index buffer stores each vertex record once and uses integer indices to select the records for each triangle.

![Compact cube vertex records, triangle indices, and model rotation](assets/3d-geometry/indexed-cube-rotation.svg)

## 3.1 The eight cube corners

For a cube centred at the origin with half-extent 1, each coordinate component is either −1 or +1. One explicit vertex array (four front-face vertices followed by four back-face vertices) is:

```java
static float cubeVertices[] = {
    // Front face (z = +1)
    -1.0f, -1.0f,  1.0f, // 0
     1.0f, -1.0f,  1.0f, // 1
     1.0f,  1.0f,  1.0f, // 2
    -1.0f,  1.0f,  1.0f, // 3
    // Back face (z = -1)
    -1.0f, -1.0f, -1.0f, // 4
     1.0f, -1.0f, -1.0f, // 5
     1.0f,  1.0f, -1.0f, // 6
    -1.0f,  1.0f, -1.0f  // 7
};
```

This uses 8 × 3 = 24 position floats instead of 36 × 3 = 108 floats for a fully expanded triangle list.

## 3.2 Index array: reconcile the lecture diagram correctly

The lecture screenshot's `cubeVertexIndices` is:

```java
static short cubeVertexIndices[] = {
    0, 1, 2, 0, 2, 3,   // front
    4, 5, 6, 4, 6, 7,   // back
    8, 9, 10, 8, 10, 11, // top
    12, 13, 14, 12, 14, 15, // bottom
    16, 17, 18, 16, 18, 19, // right
    20, 21, 22, 20, 22, 23  // left
};
```

These indices are for a face-expanded vertex layout with 24 face-corner records (four records per face), not for an eight-record position array. The screenshot's color-coded face vertices label indices 0 through 23. Do not combine that 0–23 index array with an eight-vertex position array: indices 8–23 would be out of range.

For the compact eight-corner array above, one valid triangle index list is:

```java
static short cubeVertexIndices8[] = {
    0, 1, 2, 0, 2, 3, // front
    5, 4, 7, 5, 7, 6, // back
    3, 2, 6, 3, 6, 7, // top
    4, 5, 1, 4, 1, 0, // bottom
    1, 5, 6, 1, 6, 2, // right
    4, 0, 3, 4, 3, 7  // left
};
```

This has 36 index values referencing only indices 0–7. Winding order depends on the chosen vertex convention and determines face orientation for face culling. Use a consistent winding convention and validate it from the intended camera.

### A subtle but important mesh rule

The lecture says the cube has eight unique vertices, which is true for positions. The screenshot's colored-face layout contains 24 records because each face corner can carry a different face color. In an indexed mesh, an index selects the entire vertex record (position plus all other per-vertex attributes). If a shared geometric corner needs a different color on different faces, it cannot be represented by one shared record with both colors at once.

Two common choices are:
1. Keep eight shared positions and use a per-face color uniform or another face-based coloring strategy.
2. Expand to 24 face-corner records so each face has its own color attribute, then index those records (or draw face batches separately).

Therefore the screenshot's 0–23 indices should not be described as an eight-vertex index buffer.

## 3.3 Build the integer buffer

A Java `short[]` is used for compact 16-bit indices. Each short occupies two bytes:

```java
ByteBuffer ib = ByteBuffer.allocateDirect(cubeVertexIndices8.length * 2);
ib.order(ByteOrder.nativeOrder());
ShortBuffer indexBuffer = ib.asShortBuffer();
indexBuffer.put(cubeVertexIndices8);
indexBuffer.position(0);
```

The buffer contains 36 short elements, so its storage is `36 × 2 = 72` bytes.

| Buffer | Stores | Element type |
|---|---|---|
| Vertex buffer | Position / color attribute data | Float (4 bytes) |
| Index buffer | Vertex-record references | Unsigned short at draw time (2 bytes) |

The index value `0` means “use vertex record zero”. It does not mean byte offset zero in the vertex buffer.

## 3.4 Draw using `glDrawElements`

The non-indexed pyramid used `glDrawArrays`. The indexed cube uses:

```java
GLES20.glDrawElements(
    GLES20.GL_TRIANGLES,
    cubeVertexIndices8.length,
    GLES20.GL_UNSIGNED_SHORT,
    indexBuffer
);
```

The parameters mean: interpret each group of three indices as a triangle; consume 36 index elements; interpret each index as an unsigned 16-bit value; and read those values from `indexBuffer`. Position and color attribute pointers must already be configured.

### Storage comparison

| Representation | Position records | Position bytes | Index bytes | Total |
|---|---:|---:|---:|---:|
| Expanded 36-vertex triangle list | 36 | 432 | 0 | 432 |
| Compact 8-vertex mesh + 36 indices | 8 | 96 | 72 | 168 |

The compact representation uses about 61.1% fewer bytes for this position/index data example. This excludes colors, normals, UVs, alignment, upload overhead and cache effects. With per-face discontinuous attributes, additional records may be necessary.

---

# 4. Model rotation with 4 × 4 matrices

OpenGL uses homogeneous transformation matrices so rotation, translation, scaling and projection can be composed in a consistent 4 × 4 representation.

## 4.1 Rotation around the Z axis

For column-vector mathematics, the conventional rotation about Z by angle θ is:

$$
R_z(\\theta)=\\begin{bmatrix}\\cos\\theta&-\\sin\\theta&0&0\\\\\\sin\\theta&\\cos\\theta&0&0\\\\0&0&1&0\\\\0&0&0&1\\end{bmatrix}
$$

For the screenshot's −30° example, substitute θ = −30°. The lecture's code uses Android's Matrix helper:

```java
float[] mRotationMatrix = new float[16];
Matrix.setRotateM(mRotationMatrix, 0, 30, 0f, 0f, 1.0f);
```

The helper takes an angle in degrees and an axis vector `(x, y, z)`. The axis `(0, 0, 1)` selects Z. The screenshot's displayed matrix uses −30°, while the shown code line uses +30°. These are opposite rotation directions under the same coordinate convention. Match the sign to the desired visible direction.

The helper writes a 4 × 4 matrix (16 floats) into the array, starting at offset 0.

## 4.2 Multiply the model matrix by the rotation

The lecture composes the existing model matrix with the rotation matrix:

```java
Matrix.multiplyMM(
    mModelMatrix, 0,
    mModelMatrix, 0,
    mRotationMatrix, 0
);
```

This computes `M_model,new = M_model,old × Rz`. Android's `Matrix.multiplyMM(result, ..., lhs, ..., rhs, ...)` computes `result = lhs × rhs`. With column vectors, the rightmost transform acts first on a vector. The visible order of rotations therefore depends on multiplication order and vector convention.

The uploaded prism renderer follows the familiar composition `MVP = P × V × M`: it first computes `view × model`, then `projection × (view × model)`.

## 4.3 Add a second axis to reveal depth

Rotating only around Z spins the image within the screen plane. A cube viewed directly along one of its principal axes can still appear as a square because the front face covers the same projected outline. The lecture adds a rotation around Y:

```java
float[] mRotationMatrix2 = new float[16];
Matrix.setRotateM(mRotationMatrix2, 0, 30, 0f, 1f, 0f);
Matrix.multiplyMM(
    mModelMatrix, 0,
    mModelMatrix, 0,
    mRotationMatrix2, 0
);
```

Now the model is tilted relative to the camera, allowing multiple faces to project to different regions of the screen. The cube reads as a 3D object rather than a flat square.

```text
       Before: view along a face       After: rotate around Y

             +------+                       +------+
             |      |                      /      /|
             |      |                     +------+ |
             |      |                     |      | +
             +------+                     |      |/
                                          +------+
```

The sketch is conceptual; the actual projection depends on the camera and matrices.

## 4.4 The renderer must draw with the updated matrix

Computing a rotation matrix alone does not change the rendered object. The renderer must upload the resulting MVP matrix to the shader before submitting geometry:

```java
GLES20.glUniformMatrix4fv(mMVPMatrixHandle, 1, false, mMVPMatrix, 0);
```

The vertex shader then transforms each model-space position: `p_clip = MVP × p_model`. This is why rotation belongs in the model transform rather than being applied manually to every vertex in the CPU-side array.

---

# 5. How this relates to the uploaded Android project

The uploaded `Test2` project contains a Kotlin implementation named `OpenGLPentagonPrismRenderer`, together with `OpenGLPentagonPrismSurfaceView`. It is a **pentagonal prism**: two pentagonal end faces and five rectangular side faces. It is not the four-sided pyramid or the cube from the lecture.

## 5.1 Shape construction

The renderer creates five front vertices and five back vertices. The regular pentagon vertices are generated with trigonometry:

$$
\\theta_i=\\frac{2\\pi i}{5}+\\frac{\\pi}{2},\\quad x_i=r\\cos\\theta_i,\\quad y_i=r\\sin\\theta_i
$$

The uploaded code uses circumradius `r = 0.8506508f`, and depth planes `zFront = 0.5f` and `zBack = -0.5f`.

It builds a triangle-fan buffer for the front pentagon (centre plus perimeter), a triangle-fan buffer for the back pentagon (with reversed perimeter order), and five side-face buffers, each containing four corners and drawn using `GL_TRIANGLE_STRIP`. The front and back caps each submit seven records: one centre plus six perimeter entries, where the sixth repeats the first to close the fan. Each side strip submits four records and forms two triangles.

The renderer enables depth testing, clears both color and depth buffers, and uses an orthographic projection:

```kotlin
GLES20.glEnable(GLES20.GL_DEPTH_TEST)
Matrix.orthoM(
    projectionMatrix, 0,
    -aspect * 1.5f, aspect * 1.5f,
    -1.5f, 1.5f,
    -10f, 10f
)
```

This is orthographic, despite the nearby source comment calling the projection “Perspective / Orthographic”. `Matrix.orthoM` is orthographic; a perspective projection uses a perspective/frustum matrix.

## 5.2 Per-face colors in the uploaded renderer

Unlike the lecture's interpolated multi-color pyramid, the prism assigns a uniform color buffer to each face: front cap blue, back cap red, and five side faces green, yellow, magenta, cyan and white.

`createUniformColorBuffer(count, colorRGBA)` repeats the same RGBA value once per vertex in a face. The shader uses `aColor` and `vColor`, but each face's vertices all carry the same color. The face is flat-colored rather than showing the lecture's red-to-green-to-blue vertex gradient.

| Lecture pyramid | Uploaded prism |
|---|---|
| Different color values at the vertices of a face | One repeated color for each face |
| Color interpolates across the triangle | Interpolation returns the same color because all face vertices match |
| Four side triangles are drawn | Two pentagonal caps and five rectangular sides are drawn |

## 5.3 Rotation and interaction

The prism renderer builds a model matrix and applies Z, Y and X rotations, followed by uniform scaling. It then calculates `view × model`, and finally `projection × (view × model)`. The surface view handles touch movement by updating `rotY` and `rotX`; when auto-rotation is enabled, each frame increments `rotY`. These values feed the model matrix during the next frame.

This is the same model-transform principle as the lecture's cube, extended to three independent axes and user interaction.

## 5.4 Engineering checks from the uploaded source

These are code-review observations from the uploaded source, not claims made by the lecture:

1. **Shader compilation and linking are unchecked.** `loadShader()` compiles but does not inspect `GL_COMPILE_STATUS`; program linking does not inspect `GL_LINK_STATUS`. Add status checks and info-log reporting so a shader error does not silently become a blank view.
2. **Attribute/uniform locations are looked up every frame.** They can be retrieved once after a successful link and retained for the current GL program.
3. **Projection comment is inaccurate.** The renderer calls `Matrix.orthoM`, so it is orthographic.
4. **GL surface lifecycle matters.** Buffers/programs belong to the current GL context. Rebuild context-owned resources in `onSurfaceCreated()` after context recreation.
5. **Depth state should be explicit.** The prism enables depth testing. Confirm the GLSurfaceView has an EGL config with a depth buffer; enabling the test alone does not create depth storage.
6. **Touch state crosses threads.** `GLSurfaceView` renders on its GL thread while touch events arrive on the UI thread. For robust synchronization, queue renderer updates with `queueEvent { ... }` or use a synchronized state handoff.
7. **Face winding and culling are separate concerns.** The current renderer does not enable face culling. If culling is later enabled, verify each face's winding direction and set the front-face convention consistently.

The uploaded source is useful as a prism extension and as an example of face-specific buffers, depth testing, touch-driven rotation and an MVP pipeline. It should not be used as a literal implementation of the pyramid or indexed-cube arrays in the lecture.

---

# 6. Common mistakes and debugging checklist

| Symptom | Likely cause | Check |
|---|---|---|
| `allocateDirect()` compile error | Missing byte-capacity argument | Allocate `floatCount * 4` for floats or `indexCount * 2` for shorts |
| Nothing appears | Shader compile/link failed or invalid attribute setup | Check compile/link status and GL info logs |
| Only one face is visible | Camera orientation or model rotation exposes only one side | Rotate around X/Y and inspect camera direction |
| Faces draw over each other incorrectly | Depth test or depth buffer is missing/disabled | Request a depth buffer, enable `GL_DEPTH_TEST`, clear depth each frame |
| Colors appear on the wrong corners | Position and color arrays use different order | Verify one RGBA record per corresponding XYZ record |
| Cube draw accesses invalid vertices | Index values exceed vertex-record count | For 8 records, every index must be in [0,7] |
| Cube has unexpected face colors | One shared record is asked to have different per-face colors | Use 24 face-corner records or per-face color state |
| Cube looks like a square | Camera is aligned to a face and no 3D rotation reveals depth | Add a Y and/or X rotation |
| Object rotates in the wrong direction | Rotation sign or multiplication order differs | Check axis, sign, vector convention and `lhs × rhs` order |
| Frame state seems inconsistent | GL state or UI/GL thread handoff is not controlled | Keep GL calls on the GL thread; queue state changes |

---

# 7. Practical exercises

Complete these in order. Keep the original lecture example intact and create a separate experiment for each extension.

## Exercise 1 — Close the pyramid base

The lecture omits the base. Add two triangles for the square base. Make sure the base triangle winding is consistent with the chosen coordinate convention.

**Check:** the closed pyramid has six triangles and 18 submitted vertex references in the non-indexed representation.

## Exercise 2 — Change the vertex colors

Give the apex a different color and choose four different base-corner colors. Keep color records aligned with the expanded position records.

**Check:** the vertex color array has exactly four floats for every position record.

## Exercise 3 — Build both cube representations

Implement an eight-position cube and the 36-index list above. Then build a face-expanded variant with 24 face-corner records.

**Check:** no index is outside the relevant vertex-buffer record range. Explain why 24 records can be needed for hard face-color boundaries.

## Exercise 4 — Rotate in stages

Start with identity, apply a 30° Z rotation, then add a 30° Y rotation. Change one sign at a time.

**Check:** explain the difference between rotating in the screen plane and changing the model's orientation relative to the camera.

## Exercise 5 — Compare pyramid and prism

Inspect the uploaded `OpenGLPentagonPrismRenderer.kt`. Identify the two cap buffers and five side buffers. Compare its face topology and color strategy with the lecture's pyramid.

**Check:** state clearly why a pentagonal prism is not a four-sided pyramid.

---

# 8. Key ideas to retain

- 3D solids are built from 2D primitives; this lesson uses triangles.
- The pyramid lesson expands four triangular faces into 12 position records.
- A vertex position has three components (XYZ); the lecture color attribute has four (RGBA).
- A color buffer must use the same vertex ordering as the position buffer.
- A varying carries a per-vertex value through the pipeline, where it is interpolated for fragments.
- An index buffer stores references to vertex records; `glDrawElements` consumes indices, not position floats.
- Eight unique cube positions and 24 face-corner records are two different mesh representations with different attribute-sharing choices.
- A 4 × 4 matrix expresses a rotation; matrix multiplication composes it with the model transform.
- A Z rotation alone may leave a face-on cube looking like a square; a second-axis rotation reveals its depth.
- The submitted Kotlin project adds a pentagonal prism and interactive rotation; it is a related implementation, not the same object as the lecture's pyramid or cube.

## Source lesson sequence

1. Pyramid: four triangular faces, positions, direct vertex buffer, `glDrawArrays`.
2. Per-vertex color: RGBA buffer, vertex attribute, varying interpolation, fragment output.
3. Cube: indexed geometry, integer buffer, `glDrawElements`.
4. Rotation: 4 × 4 axis rotation matrices, matrix multiplication, Z plus Y rotation.

## Related repository modules

- [06 — OpenGL ES 2D Shapes](../06-opengl-es-2d-shapes/README.md)
- [06 — Graphics and Camera Foundations](../06-opengl-es-2d-shapes/Graphics-and-Camera-Foundations.md)
- [04 — 3D Camera Projections](../04-3d-camera-projections/README.md)
- [05 — 3D Dancing Robot and Quaternion Animation](../05-3d-dancing-robot-quaternion-simulation/README.md)