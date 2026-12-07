# Graphics and Camera Foundations — OpenGL ES from First Principles

> Companion guide for the 12 course screenshots shared on 6 December 2026. Start with the diagrams, trace one vertex through the pipeline, then connect each stage to the Kotlin implementation in this module.

> **Next lesson:** [2D Geometry and Ellipse Assignment](assignments/01-ellipse-fill-outline/README.md) builds on these foundations with line/fill primitive modes, polygon triangulation, vertex-buffer construction, and a complete OpenGL ES ellipse renderer.

This guide explains the slide concepts and the code shown in the screenshots. It maps the lecture examples to the repository's OpenGL ES 2.0 implementation. Some screenshots use GLES32; this repository requests a GLES20 context. The underlying concepts are related, but API level and shader-language feature sets are not interchangeable.

## One mental model to remember

![Graphics pipeline](assets/graphics-foundations/graphics-pipeline.svg)

A graphics application does not send a completed image to the GPU. It sends geometry and state. The GPU transforms vertices, groups them into points/lines/triangles, rasterizes those primitives into fragments, shades the fragments, and writes results to a framebuffer.

| Question | Concept |
|---|---|
| What is the shape? | Vertices, attributes, indices |
| Where is the object? | Model matrix |
| Where is the camera? | Camera pose and view matrix |
| What does the camera see? | View frustum and clipping |
| How does 3D map to the image? | Projection matrix |
| How is each vertex transformed? | Vertex shader |
| How is each fragment coloured? | Fragment shader |

## 1. Camera, field of view and view frustum

![Camera frustum](assets/graphics-foundations/camera-frustum.svg)

The first screenshot shows a camera looking at a 3D object through a bounded viewing volume. A virtual camera has a location, orientation, lens field of view and a representable depth interval.

- **Eye / camera position:** the point from which the scene is observed.
- **Look direction / target:** the direction the camera faces.
- **Up direction:** defines what appears vertical in the image and resolves camera roll.
- **Field of view (FOV):** an angle describing how much of the scene is visible. Narrow FOV feels zoomed in; wide FOV includes more of the scene and increases perspective distortion near image edges.
- **Near plane:** closest depth boundary.
- **Far plane:** farthest depth boundary.
- **Frustum:** volume bounded by camera rays and near/far planes. For perspective projection it is a truncated pyramid.

The near/far planes are mathematical clipping boundaries, not physical walls. Geometry outside the clip volume cannot contribute through the ordinary view-frustum path. Being inside the frustum still does not guarantee visibility: another object may occlude it, or later culling/depth tests may remove it.

### Perspective versus orthographic

- **Perspective:** farther objects appear smaller; projected size depends on distance.
- **Orthographic:** apparent size does not depend on distance. Useful for technical drawings, CAD, UI and 2D-like views.

The repository's OpenGL 2D renderer uses Matrix.orthoM(...). The lecture's first screenshot describes a perspective frustum matrix. They are both projection transforms, but they create different visual behaviour.

Depth precision is nonlinear in perspective projection and concentrated closer to the camera. A near plane set extremely close to zero together with a very distant far plane can waste depth-buffer precision and contribute to z-fighting. Choose near/far values deliberately.

## 2. Matrix.setLookAtM: constructing the view matrix

The second screenshot shows this call:

~~~java
Matrix.setLookAtM(
    mViewMatrix, 0,
    0.0f, 0.0f, 1.0f,  // eye: camera position
    0.0f, 0.0f, 0.0f,  // center: target
    0.0f, 1.0f, 0.0f   // up direction
);
~~~

The three groups of three values mean:

| Vector | Screenshot value | Meaning |
|---|---|---|
| Eye | (0,0,1) | Camera is one unit along +Z |
| Target | (0,0,0) | Camera looks at the origin |
| Up | (0,1,0) | Positive Y is intended as screen-up |

Matrix.setLookAtM creates a **view matrix**. It does not create a camera object, draw anything, or perform projection. It transforms world-space points into camera-relative coordinates.

Conceptually, a look-at routine derives three perpendicular camera axes: forward from eye to target, right/side from a cross product involving forward and up, and a corrected up perpendicular to both. The up vector must not be parallel to the view direction; otherwise a stable right vector cannot be derived.

**Moving camera versus moving world:** moving the camera right is mathematically equivalent to moving the world left relative to a fixed camera. A view matrix effectively undoes the camera's world-space pose.

The repository uses the same arrangement:

~~~kotlin
Matrix.setLookAtM(viewMatrix, 0,
    0f, 0f, 1f,
    0f, 0f, 0f,
    0f, 1f, 0f)
~~~

## 3. Coordinate spaces: keep them separate

![Coordinate spaces](assets/graphics-foundations/coordinate-spaces.svg)

A vertex passes through several coordinate systems:

1. **Model/local space:** coordinates relative to the object's own origin.
2. **World space:** coordinates after placing the object in the scene.
3. **View/eye/camera space:** coordinates relative to the camera.
4. **Clip space:** homogeneous coordinates output by the vertex shader after projection.
5. **Normalized device coordinates (NDC):** clip X, Y and Z divided by clip W.
6. **Window/screen space:** NDC mapped through the viewport to framebuffer pixels.

For a column-vector convention:

\[
\mathbf p_{clip}=P\,V\,M\,\mathbf p_{model}
\]

M maps model to world, V maps world to camera, and P maps camera coordinates to clip coordinates. Read multiplication from right to left: the rightmost matrix acts first. Matrix multiplication is not commutative; AB is generally not BA.

### Why homogeneous coordinates use four values

A 3D point is commonly represented as (x,y,z,w). With w=1, translation can be represented by 4×4 matrix multiplication alongside rotation and scaling. A direction vector normally uses w=0, so translation does not affect it.

- Position: vec4(x,y,z,1)
- Direction: vec4(x,y,z,0)

Before projection, a point usually has w=1. After perspective projection, clip w can depend on depth. Dividing clip X/Y/Z by W is the perspective divide, the mathematical reason distant objects look smaller.

## 4. Perspective projection matrix in screenshot 01

The first screenshot shows the common OpenGL-style perspective matrix for a general frustum:

\[
P=\begin{bmatrix}
\frac{2n}{r-l} & 0 & \frac{r+l}{r-l} & 0\\
0 & \frac{2n}{t-b} & \frac{t+b}{t-b} & 0\\
0 & 0 & -\frac{f+n}{f-n} & -\frac{2fn}{f-n}\\
0 & 0 & -1 & 0
\end{bmatrix}
\]

Here l/r are left/right, b/t are bottom/top boundaries on the near plane, and n/f are positive distances to the near/far planes. This is the familiar OpenGL convention: the camera looks along negative eye-space Z and NDC depth is in [-1,+1].

- **Row 1:** maps X into horizontal clip coordinates and allows an off-centre frustum.
- **Row 2:** maps Y into vertical clip coordinates and allows an off-centre frustum.
- **Row 3:** maps depth using near and far distances.
- **Row 4:** creates clip W from eye-space Z. The -1 term is the key perspective term.

After projection:

\[
x_{ndc}=\frac{x_{clip}}{w_{clip}},\quad
y_{ndc}=\frac{y_{clip}}{w_{clip}},\quad
z_{ndc}=\frac{z_{clip}}{w_{clip}}
\]

The divide makes projected size depend on depth. Clipping and perspective division happen before viewport mapping.

### Connecting FOV to matrix terms

For a centred frustum, left/right and top/bottom are symmetric, so the offset terms are zero. If vertical FOV is theta:

\[
t=n\tan(\theta/2),\qquad b=-t
\]

Then:

\[
\frac{2n}{t-b}
=\frac{2n}{2n\tan(\theta/2)}
=\frac{1}{\tan(\theta/2)}
\]

Horizontal scale also depends on aspect ratio a=width/height. Wide and tall viewports need different horizontal scaling to preserve the chosen FOV.

**API caution:** APIs differ in clip-depth conventions and matrix layout. Do not copy this exact matrix blindly into an API with a different depth convention or helper-function convention.

## 5. Model–View–Projection: three different jobs

The lecture's key vertex-shader expression is:

~~~glsl
gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
~~~

aVertexPosition is model-space XYZ. vec4(...,1.0) turns it into a homogeneous point. uMVPMatrix is the combined 4×4 transform. gl_Position receives clip-space coordinates; it is **not yet a screen pixel**.

- **Model:** object position, orientation and scale in the world.
- **View:** camera position and orientation.
- **Projection:** mapping from camera coordinates to clip coordinates.

The repository composes these matrices:

~~~kotlin
Matrix.setIdentityM(modelMatrix, 0)
Matrix.translateM(modelMatrix, 0, translateX, translateY, 0f)
Matrix.rotateM(modelMatrix, 0, rotationAngle, 0f, 0f, 1f)
Matrix.scaleM(modelMatrix, 0, scaleScale, scaleScale, 1f)

Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, tempMatrix, 0)
~~~

The effective result is P × V × M. The model calls compose T × R × S; with column vectors, the input point is scaled, then rotated, then translated. The call order used to build the matrix and the right-to-left order in which it acts on the point are easy to confuse.

The renderer uploads it:

~~~kotlin
GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)
~~~

The arguments mean one matrix, no transpose, and start from array offset zero.

## 6. Primitive assembly: points, lines and triangles

![Primitive modes](assets/graphics-foundations/primitive-modes.svg)

Screenshot 03 lists four modes:

| Mode | Interpretation |
|---|---|
| GL_POINTS | Each vertex creates one point |
| GL_LINES | Vertices are consumed in pairs; each pair is an independent segment |
| GL_LINE_STRIP | Each adjacent pair connects into a continuous polyline |
| GL_LINE_LOOP | Like a strip, plus a final segment from last vertex back to first |

The later screenshots show filled triangle forms:

- **GL_TRIANGLES:** every group of three submitted vertices forms an independent triangle. Six vertices make two triangles.
- **GL_TRIANGLE_STRIP:** each new vertex after the first two extends the strip by one triangle. Winding alternates.
- **GL_TRIANGLE_FAN:** vertex 0 is the shared centre; each adjacent pair of perimeter vertices forms a triangle with the centre.

The repository uses GL_TRIANGLES for its standalone triangle and GL_TRIANGLE_FAN for regular polygons. The square is sent using an index buffer.

The screenshot's draw call is:

~~~java
GLES32.glDrawArrays(GLES32.GL_TRIANGLES, 0, vertexCount);
~~~

GL_TRIANGLES chooses the assembly rule, 0 is the first vertex, and vertexCount is how many sequential vertices to consume. A GL_TRIANGLES count should be divisible by three; incomplete trailing vertices do not form a triangle.

## 7. Vertex shader: inputs and gl_Position

Screenshots 04 and 08 show a shader embedded as a Java string:

~~~java
private final String vertexShaderCode =
    "attribute vec3 aVertexPosition;" +
    "uniform mat4 uMVPMatrix;" +
    "varying vec4 vColor;" +
    "void main() {" +
    "  gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);" +
    "  vColor = vec4(1.0, 0.0, 0.0, 1.0);" +
    "}";
~~~

The declarations have distinct roles:

- **attribute:** per-vertex input; here it is XYZ position.
- **uniform:** value shared by the draw's shader invocations; here it is the MVP matrix.
- **varying:** vertex-stage output passed to the fragment stage and interpolated over the primitive.
- **vec3:** three float components.
- **vec4:** four float components.
- **gl_Position:** built-in output where the vertex shader writes clip-space position.

The screenshot sets the same red colour at every vertex, so the triangle is flat red. In the repository's gradient mode, each vertex has a different colour, so the rasterizer interpolates them.

A shader is a GPU program. A vertex-shader invocation processes a vertex. A fragment-shader invocation processes a fragment produced by rasterization; it is not one invocation per submitted vertex.

## 8. Fragment shader and interpolation

![Shader stages](assets/graphics-foundations/shader-stages.svg)

Screenshot 08 includes:

~~~glsl
precision mediump float;
varying vec4 vColor;

void main() {
    gl_FragColor = vColor;
}
~~~

precision mediump float sets the default float precision in the fragment shader in GLSL ES 1.00. varying vec4 vColor receives the vertex-stage varying. gl_FragColor writes the fragment colour in GLSL ES 1.00 / GLES 2.0 style.

Imagine a triangle with red, green and blue vertices. The rasterizer finds the fragments covered by the triangle. At each covered location, it interpolates the three vertex colours using barycentric weights. A fragment closer to one vertex receives more influence from that vertex. This creates a smooth gradient without Kotlin calculating each pixel's colour.

Later fragment shaders can sample textures, compute lighting or procedural patterns, discard fragments, or write multiple outputs in newer APIs. The screenshot demonstrates the basic interpolated-colour path only.

## 9. Buffer allocation: ByteBuffer and FloatBuffer

Screenshot 12 shows:

~~~java
ByteBuffer bb = ByteBuffer.allocateDirect(triangleVertex.length * 4);
bb.order(ByteOrder.nativeOrder());
vertexBuffer = bb.asFloatBuffer();
vertexBuffer.put(triangleVertex);
vertexBuffer.position(0);
~~~

1. triangleVertex is an array of float components, for example x0,y0,z0,x1,y1,z1.
2. A Java float occupies 4 bytes, hence length multiplied by 4.
3. allocateDirect creates a direct NIO buffer suitable for native graphics access.
4. nativeOrder selects the device's native byte order.
5. asFloatBuffer creates a typed float view of the bytes.
6. put copies the values into that view.
7. position(0) rewinds the cursor so reading starts at the first float.

Do not mix units:
- array length = number of float components.
- position float count / 3 = number of XYZ vertices.
- array length × 4 = byte count.

One triangle has 3 vertices × 3 position components = 9 floats = 36 bytes.

## 10. Linking a buffer to a shader attribute

Screenshot 12 also shows:

~~~java
int positionHandle =
    GLES32.glGetAttribLocation(mProgram, "aVertexPosition");
GLES32.glEnableVertexAttribArray(positionHandle);
GLES32.glVertexAttribPointer(
    positionHandle, COORDS_PER_VERTEX, GLES32.GL_FLOAT,
    false, vertexStride, vertexBuffer
);
~~~

- glGetAttribLocation asks the linked program for the location of the named active attribute.
- glEnableVertexAttribArray enables the array at that location.
- glVertexAttribPointer describes how to interpret the sequence of values.

| Parameter | Meaning |
|---|---|
| positionHandle | Shader attribute location |
| COORDS_PER_VERTEX | Components per vertex (3 for XYZ) |
| GL_FLOAT | Component storage type |
| false | Do not normalize the values |
| vertexStride | Byte distance between successive vertex records |
| vertexBuffer | Source data buffer |

For tightly packed XYZ floats, stride is 3 × 4 = 12 bytes. For tightly packed RGBA floats, it is 4 × 4 = 16 bytes. **Stride is measured in bytes, not floats.**

Screenshot 05 highlights attribute pointer setup and then glDrawArrays. Attribute setup declares the memory layout; the draw call consumes it.

## 11. Compiling and linking the shader program

Screenshot 07 shows:

~~~java
int vertexShader = loadShader(GLES32.GL_VERTEX_SHADER, vertexShaderCode);
int fragmentShader = loadShader(GLES32.GL_FRAGMENT_SHADER, fragmentShaderCode);

mProgram = GLES32.glCreateProgram();
GLES32.glAttachShader(mProgram, vertexShader);
GLES32.glAttachShader(mProgram, fragmentShader);
GLES32.glLinkProgram(mProgram);
GLES32.glUseProgram(mProgram);
~~~

Think of the sequence:

**source → compile stages → create program → attach shaders → link → use program → draw**

A shader object holds one compiled stage. A program object combines compatible stages. Compilation checks one stage; linking checks the combined program and the interfaces between stages; use makes the linked program current for later draws.

### A professional implementation checks status

This is a teaching example, not a complete robust shader loader. After glCompileShader, inspect GL_COMPILE_STATUS and read the shader info log on failure. After glLinkProgram, inspect GL_LINK_STATUS and read the program info log. Validate returned locations and handle context recreation. Otherwise a shader typo may produce a blank screen without useful diagnostics.

The repository's current loadShader() compiles but does not inspect compile status; program setup links but does not inspect link status. This is a concrete improvement to implement later.

## 12. Map the 12 screenshots to the concepts

| Screenshot upload order | What it teaches | Guide section |
|---|---|---|
| 01 | Camera frustum and perspective projection matrix | 1, 4 |
| 02 | Camera position, target, up vector and setLookAtM | 2 |
| 03 | Points, lines, line strip and line loop | 6 |
| 04 | Vertex shader source and glDrawArrays | 6, 7 |
| 05 | Uniform matrix upload, attribute pointer and triangle draw | 5, 10 |
| 06 | Triangles, triangle strip and triangle fan | 6 |
| 07 | Shader compilation, attachment, linking and use | 11 |
| 08 | Vertex and fragment shader source and interface declarations | 7, 8 |
| 09 | Direct buffer allocation and shader attribute pointer setup | 9, 10 |
| 10 | Vertex shader position input and homogeneous vec4 conversion | 3, 7 |
| 11 | Camera/world/model coordinates and MVP transformation | 3, 5 |
| 12 | Matrix upload, vertex pointer configuration and triangle draw | 5, 10 |

### Corresponding repository source

- [OpenGL2DShapeRenderer.kt](complete-app/app/src/main/java/com/example/test/OpenGL2DShapeRenderer.kt) — shader source, geometry arrays, buffer construction, attributes, MVP and draw calls.
- [OpenGLSurfaceView.kt](complete-app/app/src/main/java/com/example/test/OpenGLSurfaceView.kt) — GLSurfaceView context version, render mode and touch handling.
- [Existing OpenGL module README](README.md) — Activity-to-renderer architecture, polygon generation, colour modes, thread ownership, lifecycle and production gaps.
- [Camera projection example](../04-3d-camera-projections/README.md) — perspective/orthographic comparison and clipping concepts.

**GLES32 versus GLES20:** course snippets call GLES32 in several places. This app requests a GLES 2.0 context using setEGLContextClientVersion(2) and calls GLES20. Primitive ideas are similar, but a GLES 3.2 example must not be assumed to run unchanged in a GLES 2.0 context. API features and shader-language versions must match the context. The screenshot calls its input aVertexPosition; this repo calls it aPosition. Attribute names are program-defined identifiers, not magic OpenGL keywords.

## 13. What the screenshots do not cover

The screenshots cover camera/view/projection, primitive assembly, basic shader stages and buffer-to-attribute setup. They do not by themselves teach imported 3D meshes, texture mapping, lighting, normals, physically based materials, depth-tested 3D scene management, shadow mapping or post-processing. Those are useful next chapters, but the vertex-colour shader shown here is not yet material shading or lighting.

## 14. Debugging checklist

When a shape is blank, distorted or unexpectedly coloured, check in this order:

1. Did Android create the GLES context version requested by the app?
2. Did onSurfaceCreated and onSurfaceChanged execute? Are dimensions non-zero?
3. Did each shader compile? Read the compile log.
4. Did the program link? Read the link log.
5. Are attribute/uniform locations valid (not -1)?
6. Is the direct buffer large enough and positioned at zero?
7. Does attribute component count match the layout?
8. Is stride in bytes and correct for the vertex record?
9. Does primitive mode match vertex order and count?
10. Does the MVP-transformed position land inside the clip volume?
11. Is the right program active and the needed attribute enabled?
12. Are GL calls on the GL thread and UI updates safely handed to it?
13. Are context-specific resources rebuilt after context recreation?

## 15. Self-test

Try before reading the answer key.

1. What is the difference between eye, target and up?
2. Why must up not be parallel to the viewing direction?
3. What does the view matrix do? Does it perform projection?
4. Why does perspective projection divide clip X/Y/Z by W?
5. Why does orthographic projection not shrink distant objects?
6. In GL_LINES, what happens to an unmatched final vertex?
7. How many triangles do nine vertices make with GL_TRIANGLES?
8. What is the centre doing in GL_TRIANGLE_FAN?
9. Why does one triangle require nine XYZ floats but only three vertices?
10. Is attribute stride measured in bytes or components?
11. How does a uniform differ from an attribute?
12. Which stage interpolates varying values?
13. Why is gl_Position not a screen coordinate?
14. Why check shader compile and program link status separately?
15. Why might GLES32 code fail in an app requesting GLES20?

### Answer key

1. Eye is camera position; target is what it faces; up establishes image vertical/roll.
2. A stable perpendicular right vector cannot be computed.
3. It transforms world coordinates to camera-relative coordinates; it does not project.
4. The divide creates depth-dependent perspective scaling.
5. Orthographic scale is independent of depth.
6. An incomplete pair does not form a complete line.
7. Three triangles.
8. It is shared by each fan triangle with consecutive perimeter edges.
9. Three vertices × three components = nine floats.
10. Bytes.
11. Attributes vary per vertex; uniforms are shared draw parameters.
12. Rasterization interpolates vertex-stage varying outputs.
13. It is clip space before clipping, perspective division and viewport mapping.
14. Compilation validates each stage; linking validates their combination and interfaces.
15. The requested context may not support the newer API/shader features.

## Glossary

| Term | Meaning |
|---|---|
| Vertex | Geometry record containing position and possibly colour/normal/UV |
| Primitive | Point, line or triangle assembled from vertices |
| Attribute | Per-vertex shader input |
| Uniform | Shader parameter shared for a draw |
| Varying | Vertex output interpolated for the fragment stage |
| Buffer | Memory containing packed vertex or index data |
| Stride | Byte distance between successive attribute records |
| Model matrix | Object-local to world transform |
| View matrix | World to camera transform |
| Projection matrix | Camera to clip transform |
| Clip space | Homogeneous coordinates before perspective division |
| NDC | Normalized coordinates after division by W |
| Viewport | Mapping from NDC to framebuffer rectangle |
| Frustum | Camera's finite viewing volume |
| Rasterization | Conversion of primitive coverage into fragments |
| Framebuffer | Render target for colour/depth/stencil samples |

**Recommended next exercise:** render one 3D cube with perspective projection and again with orthographic projection. Keeping the model unchanged while changing only the projection is one of the fastest ways to internalize the difference.
