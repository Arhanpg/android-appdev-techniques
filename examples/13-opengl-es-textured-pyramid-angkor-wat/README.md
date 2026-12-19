# 13. Course 3 — Module 3: Texture-Mapped 3D Pyramid (Angkor Wat)

This module applies the texture-mapping pipeline from Module 12 to a simple but important 3D model: a square-based pyramid. The pyramid uses the Angkor Wat photograph supplied inside the uploaded **DesignGraphics with OpenGL — Texture** course project.

The goal is to reproduce the exercise: create four triangular side faces, map the same image onto every face so that the top of the image meets the apex, then draw the object with a 30° rotation around both the X and Y axes.

> **Visual guides:** [Pyramid geometry and face order](assets/pyramid-geometry-and-uv.svg) · [How the image maps to all four faces](assets/pyramid-texture-layout.svg)

> **Sample source:** [Android sample folder](sample-app/) · [Extract the original texture](prepare_angkor_texture.py) · [Pyramid mesh](sample-app/app/src/main/java/com/bennyplo/designgraphicswithopengl/PyramidMesh.java) · [GLES pyramid renderer](sample-app/app/src/main/java/com/bennyplo/designgraphicswithopengl/Pyramid.java) · [Angkor image resource](sample-app/app/src/main/res/drawable/angkor.jpg)

---

# 1. What you are building

The target object is a square-based pyramid made from four triangular side faces. Each face uses the same complete Angkor Wat image.

The mapping rule is:

- the image's top-centre point maps to the pyramid apex;
- the image's lower-left corner maps to one base corner of a face;
- the image's lower-right corner maps to the other base corner;
- the same triangular UV layout is repeated on all four faces.

The image is therefore repeated once per side face, not cut into four quarters. The apex vertex is repeated in the vertex array because one 3D position can carry different texture coordinates on different faces. This is a normal GPU mesh technique: a vertex is reusable only when all of its per-vertex attributes are identical.

## Learning outcomes

After completing this module, you should be able to:

1. define a pyramid with explicit 3D vertices;
2. understand why its four triangular sides are represented as 12 triangle vertices;
3. assign a 2D UV coordinate to every 3D vertex;
4. explain why the apex uses \((u,v)=(0.5,0)\);
5. repeat the image mapping independently on all four faces;
6. build direct vertex and texture-coordinate buffers;
7. pass UV attributes from the application to a vertex shader;
8. sample the texture in a fragment shader;
9. load a JPEG from Android drawable resources into a GPU texture;
10. bind the texture to texture unit zero and connect it to a sampler uniform;
11. compose model, view and projection matrices;
12. reproduce the requested 30° X-axis and 30° Y-axis rotations;
13. diagnose flipped, mirrored, stretched or missing texture faces.

---

# 2. Inspect the supplied course project

The uploaded archive contains the original course example. The relevant files are:

| Original file | Responsibility |
|---|---|
| Pyramid.java | Defines pyramid vertices, UV coordinates, texture shaders, bitmap loading and drawing |
| MyRenderer.java | Creates the pyramid and applies model/view/projection transforms |
| MyView.java | Creates an OpenGL ES surface and installs the renderer |
| MainActivity.java | Hosts the GL view and applies full-screen mode |
| app/src/main/res/drawable/angkor.jpg | Angkor Wat texture image |

The original package is **com.bennyplo.designgraphicswithopengl**.

The new sample keeps the course's core vertex order and UV layout while correcting several implementation details:

- The view requests an OpenGL ES 2.0 context, so the cleaned-up sample consistently uses the GLES20 API and GLSL ES 1.00 syntax instead of mixing an ES 2.0 context with GLES32 class calls.
- The Activity context is passed as an application context rather than stored in a static Activity field.
- Shader compilation and program linking are checked and report the info log on failure.
- The bitmap is checked for decode failure and recycled in a finally block.
- Texture wrapping is explicitly set to GL_CLAMP_TO_EDGE.
- Matrix composition is made explicit so the transform order is understandable.
- The mesh data is isolated in a separate class and covered by unit tests.

The original 3024 × 3024 JPEG is preserved inside the uploaded course ZIP. To avoid silently substituting a low-resolution or re-encoded image, the repository includes `prepare_angkor_texture.py`, which extracts that exact asset into `sample-app/app/src/main/res/drawable/angkor.jpg` and verifies its SHA-256 checksum. Run the script before building the sample; the Android resource is then available as `R.drawable.angkor`.

---

# 3. Understand the pyramid geometry

A square-based pyramid has five unique geometric points: one apex and four base corners.

| Point | Name | 3D coordinate |
|---|---|---|
| Apex | A | \((0,1,0)\) |
| Front-left base | B | \((-1,-1,1)\) |
| Front-right base | C | \((1,-1,1)\) |
| Back-right base | D | \((1,-1,-1)\) |
| Back-left base | E | \((-1,-1,-1)\) |

The base is a square in the plane \(y=-1\). Its corners have \(x=\pm1\) and \(z=\pm1\). The apex is one unit above the origin along the Y axis.

The four side faces are:

1. front: A–B–C;
2. right: A–C–D;
3. back: A–D–E;
4. left: A–E–B.

Each face is a triangle. Four triangles therefore represent the four sloping sides. The task does not add a fifth face for the bottom square.

## 3.1 Why the mesh contains 12 vertices instead of 5

A GPU vertex is not just a position. It is a bundle of attributes: position, texture coordinate, normal, colour and so on.

The apex A is physically the same point for all four faces, but each face can assign a different UV coordinate to that position. The same is true for a base corner shared by two faces.

Therefore, the course uses a non-indexed triangle list with three complete vertices per face:

\[
4\text{ faces}\times3\text{ vertices}=12\text{ vertices}
\]

Each vertex has three position floats:

\[
12\times3=36\text{ position floats}
\]

This duplication makes per-face texture mapping simple and prevents unrelated faces from being forced to share a single UV coordinate.

## 3.2 Exact position order

The source uses this order:

~~~java
static final float[] PYRAMID_VERTICES = {
    // Front: A, B, C
     0f,  1f,  0f,
    -1f, -1f,  1f,
     1f, -1f,  1f,

    // Right: A, C, D
     0f,  1f,  0f,
     1f, -1f,  1f,
     1f, -1f, -1f,

    // Back: A, D, E
     0f,  1f,  0f,
     1f, -1f, -1f,
    -1f, -1f, -1f,

    // Left: A, E, B
     0f,  1f,  0f,
    -1f, -1f, -1f,
    -1f, -1f,  1f
};
~~~

The draw mode is GL_TRIANGLES. Every group of three entries creates one triangle.

---

# 4. Derive the UV coordinates

The Angkor image is a 2D rectangle. The UV mapping tells the GPU which image location corresponds to each vertex of the triangular face.

For this task:

| Image point | UV coordinate |
|---|---|
| Top-centre | \((0.5,0)\) |
| Bottom-left | \((0,1)\) |
| Bottom-right | \((1,1)\) |

The apex must receive the top-centre coordinate:

\[
A=(0,1,0)\quad\longrightarrow\quad UV_A=(0.5,0)
\]

U represents horizontal image position:

- U = 0 is the image's left edge;
- U = 0.5 is its horizontal centre;
- U = 1 is its right edge.

V represents vertical image position in the convention used by the course example:

- V = 0 is the image's top edge;
- V = 1 is the image's bottom edge.

Do not automatically reverse V because another graphics API may use another origin convention. This exercise uses the mapping shown by the uploaded course project. Verify it by rendering the known Angkor image and checking the apex.

## 4.1 Repeat the complete image on every side

Every triangular face receives the complete image:

| Face | 3D vertices | UV coordinates in matching order |
|---|---|---|
| Front | A, B, C | (0.5,0), (0,1), (1,1) |
| Right | A, C, D | (0.5,0), (0,1), (1,1) |
| Back | A, D, E | (0.5,0), (0,1), (1,1) |
| Left | A, E, B | (0.5,0), (1,1), (0,1) |

Notice the left face: its base vertices are ordered E then B, so its UV coordinates are (1,1) then (0,1). This preserves the intended orientation relative to that face's vertex order.

The packed array has 12 UV pairs:

~~~java
static final float[] PYRAMID_UVS = {
    // Front: A, B, C
    0.5f, 0f,
    0.0f, 1f,
    1.0f, 1f,

    // Right: A, C, D
    0.5f, 0f,
    0.0f, 1f,
    1.0f, 1f,

    // Back: A, D, E
    0.5f, 0f,
    0.0f, 1f,
    1.0f, 1f,

    // Left: A, E, B
    0.5f, 0f,
    1.0f, 1f,
    0.0f, 1f
};
~~~

Each vertex has two floats:

\[
12\times2=24\text{ UV floats}
\]

The position array and UV array must have the same number of vertices, and their ordering must correspond exactly. If the UV pairs are shifted by one vertex, the image maps to the wrong triangle corners.

---

# 5. Build the GPU buffers

The mesh data is stored in direct native-order buffers because OpenGL ES reads vertex attribute data from buffers.

## 5.1 Position buffer

There are 36 position floats. Each float occupies four bytes:

\[
36\times4=144\text{ bytes}
\]

The position attribute has three components per vertex, so its stride is:

\[
3\times4=12\text{ bytes}
\]

~~~java
ByteBuffer vertexBytes = ByteBuffer
        .allocateDirect(vertices.length * Float.BYTES)
        .order(ByteOrder.nativeOrder());

FloatBuffer vertexBuffer = vertexBytes.asFloatBuffer();
vertexBuffer.put(vertices);
vertexBuffer.position(0);
~~~

## 5.2 Texture-coordinate buffer

There are 24 UV floats:

\[
24\times4=96\text{ bytes}
\]

The UV attribute has two components per vertex, so its stride is:

\[
2\times4=8\text{ bytes}
\]

~~~java
ByteBuffer uvBytes = ByteBuffer
        .allocateDirect(uvs.length * Float.BYTES)
        .order(ByteOrder.nativeOrder());

FloatBuffer uvBuffer = uvBytes.asFloatBuffer();
uvBuffer.put(uvs);
uvBuffer.position(0);
~~~

The two buffers are separate because one stores 3D positions and the other stores 2D image addresses.

## 5.3 Why position(0) matters

A Java NIO buffer has a current position. Calls such as put() advance it. After populating a buffer, reset the position to zero so GLES reads the beginning of the array.

---

# 6. Vertex shader: transform position and forward UV

The vertex shader receives 3D position and UV as two independent attributes:

~~~glsl
attribute vec3 aVertexPosition;
attribute vec2 aTextureCoordinate;

uniform mat4 uMVPMatrix;
varying vec2 vTextureCoordinate;

void main() {
    gl_Position =
        uMVPMatrix * vec4(aVertexPosition, 1.0);

    vTextureCoordinate = aTextureCoordinate;
}
~~~

The shader does two jobs:

1. transforms the vertex position into clip space;
2. forwards the UV coordinate to the fragment shader.

The position is transformed by the model-view-projection matrix. UV is not multiplied by that matrix because it belongs to image space, not 3D world space.

The varying value is interpolated across the triangle by the rasteriser. Every fragment receives the appropriate interpolated UV location.

---

# 7. Fragment shader: sample the Angkor image

The fragment shader receives the interpolated UV coordinate and samples the image through a 2D sampler.

~~~glsl
precision mediump float;

varying vec2 vTextureCoordinate;
uniform sampler2D uTextureSampler;

void main() {
    gl_FragColor = texture2D(
        uTextureSampler,
        vTextureCoordinate
    );
}
~~~

The sampler uniform identifies the bound texture unit. The UV coordinate specifies the image location. The texture2D function samples the image at that position, and the sampled value becomes the fragment colour.

This exercise uses the texture colour directly; it does not add the Phong illumination calculation from Module 11.

---

# 8. Load angkor.jpg from Android resources

The uploaded archive includes the texture at:

~~~text
app/src/main/res/drawable/angkor.jpg
~~~

The repository sample includes the optimised image at that same resource location. Android generates the identifier R.drawable.angkor automatically.

Decode it with BitmapFactory:

~~~java
BitmapFactory.Options options = new BitmapFactory.Options();
options.inScaled = false;

Bitmap bitmap = BitmapFactory.decodeResource(
        context.getResources(),
        R.drawable.angkor,
        options
);
~~~

Setting inScaled to false prevents Android resource-density scaling from changing the texture dimensions during decoding. Always verify that the returned bitmap is non-null.

## 8.1 Generate and bind a GPU texture

~~~java
int[] textureIds = new int[1];
GLES20.glGenTextures(1, textureIds, 0);

GLES20.glBindTexture(
        GLES20.GL_TEXTURE_2D,
        textureIds[0]
);
~~~

The generated integer is a GPU texture object ID. It is not the Android resource ID.

## 8.2 Filtering and wrapping

The original course uses nearest-neighbour filtering. The sample retains that choice to stay close to the lecture output:

~~~java
GLES20.glTexParameteri(
        GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_MIN_FILTER,
        GLES20.GL_NEAREST
);
GLES20.glTexParameteri(
        GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_MAG_FILTER,
        GLES20.GL_NEAREST
);
~~~

GL_NEAREST selects the nearest texel. It can look pixelated under magnification, but it matches the source example.

The sample also sets both axes to clamp-to-edge:

~~~java
GLES20.glTexParameteri(
        GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_WRAP_S,
        GLES20.GL_CLAMP_TO_EDGE
);
GLES20.glTexParameteri(
        GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_WRAP_T,
        GLES20.GL_CLAMP_TO_EDGE
);
~~~

## 8.3 Upload the bitmap

~~~java
GLUtils.texImage2D(
        GLES20.GL_TEXTURE_2D,
        0,
        bitmap,
        0
);
~~~

The bitmap is CPU-side data. After upload, the GPU owns its copy of the image, so the sample recycles the bitmap.

Texture creation and upload must happen while the renderer's OpenGL context is current. The sample constructs the pyramid in MyRenderer.onSurfaceCreated(), which runs on the GL thread.

---

# 9. Connect shader attributes and the sampler

After the shader program is linked, retrieve the locations:

~~~java
positionHandle = GLES20.glGetAttribLocation(
        program,
        "aVertexPosition"
);
textureCoordinateHandle = GLES20.glGetAttribLocation(
        program,
        "aTextureCoordinate"
);
mvpMatrixHandle = GLES20.glGetUniformLocation(
        program,
        "uMVPMatrix"
);
textureSamplerHandle = GLES20.glGetUniformLocation(
        program,
        "uTextureSampler"
);
~~~

An attribute handle identifies a per-vertex input. A uniform handle identifies a value shared by the draw call.

Enable the attributes and provide their buffers:

~~~java
GLES20.glEnableVertexAttribArray(positionHandle);
GLES20.glVertexAttribPointer(
        positionHandle,
        3,
        GLES20.GL_FLOAT,
        false,
        3 * Float.BYTES,
        vertexBuffer
);

GLES20.glEnableVertexAttribArray(textureCoordinateHandle);
GLES20.glVertexAttribPointer(
        textureCoordinateHandle,
        2,
        GLES20.GL_FLOAT,
        false,
        2 * Float.BYTES,
        textureBuffer
);
~~~

Remember: position has three floats per vertex; UV has two; both buffers contain 12 vertices. Their entries must refer to the same logical vertex.

---

# 10. Activate the texture and draw

Bind the texture to unit zero:

~~~java
GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
GLES20.glUniform1i(textureSamplerHandle, 0);
~~~

The integer 0 passed to glUniform1i means that the sampler reads from texture unit zero. It is not the texture object ID.

Then provide the transform and draw:

~~~java
GLES20.glUniformMatrix4fv(
        mvpMatrixHandle, 1, false, mvpMatrix, 0
);

GLES20.glDrawArrays(
        GLES20.GL_TRIANGLES,
        0,
        12
);
~~~

The GPU processes four triangle groups. Each fragment samples the appropriate portion of the image.

Depth testing is enabled so that nearer fragments hide farther geometry when the faces overlap in screen space.

---

# 11. Rotate 30 degrees around both axes

The requested view uses 30° around X, 30° around Y, and translation along negative Z so the pyramid sits in front of the camera.

## 11.1 Build the rotation matrices

~~~java
Matrix.setRotateM(rotationX, 0, 30f, 1f, 0f, 0f);
Matrix.setRotateM(rotationY, 0, 30f, 0f, 1f, 0f);
~~~

The angle is in degrees, followed by the X, Y and Z components of the rotation axis.

## 11.2 Matrix multiplication order

The sample builds:

\[
M=T\cdot R_x\cdot R_y
\]

where T translates the pyramid away from the camera.

For column-vector transformations, the right-most operation is applied first:

\[
p_{world}=T(R_x(R_y p_{local}))
\]

The pyramid rotates around Y, then X, then translates. In general:

\[
R_xR_y\ne R_yR_x
\]

Rotations around different axes do not commute. Swapping their multiplication order changes the final view.

## 11.3 Camera and projection

The view matrix defines the camera:

~~~java
Matrix.setLookAtM(
        viewMatrix, 0,
        0f, 0f, 1f,  // camera
        0f, 0f, 0f,  // target
        0f, 1f, 0f   // up direction
);
~~~

The perspective projection is adjusted when the surface size changes:

~~~java
float aspectRatio = width / (float) height;

Matrix.frustumM(
        projectionMatrix, 0,
        -aspectRatio, aspectRatio,
        -1f, 1f,
        1f, 8f
);
~~~

The final transform is:

\[
MVP=P\cdot V\cdot M
\]

P is projection, V is view and M is model. The vertex shader multiplies each local-space position by this matrix to produce clip-space coordinates.

---

# 12. Sample project structure

~~~text
sample-app/
└── app/
    └── src/
        └── main/
            ├── AndroidManifest.xml
            ├── java/com/bennyplo/designgraphicswithopengl/
            │   ├── MainActivity.java
            │   ├── MyView.java
            │   ├── MyRenderer.java
            │   ├── Pyramid.java
            │   └── PyramidMesh.java
            └── res/drawable/
                └── angkor.jpg
~~~

PyramidMesh owns the fixed vertex and UV arrays. Pyramid owns the GLES buffers, shaders, texture object and draw call. MyRenderer owns transforms and renderer lifecycle. MyView creates the ES 2.0 surface. MainActivity hosts the view and forwards pause/resume lifecycle events.

See [sample-app/README.md](sample-app/README.md) for Android Studio integration steps.

---

# 13. Common errors and diagnosis

| Symptom | Likely cause | What to check |
|---|---|---|
| Pyramid is a single flat colour | Texture was not sampled | Sampler, active unit and bound texture |
| No texture appears | Upload failed or resource ID is wrong | Bitmap decode, GL errors and R.drawable.angkor |
| Only one face is textured | Wrong draw count or malformed arrays | 12 vertices and 24 UV floats |
| Image appears upside down | V convention differs | Confirm (0.5,0) at apex before changing V |
| Image is stretched | UVs do not match position order | Face-by-face mapping table and arrays |
| One face is mirrored | Wrong UV order on that face | Check left face's (1,1) then (0,1) entries |
| Triangle shows wrong image section | UV array is offset | Every face needs three matching position/UV entries |
| Faces disappear | Missing depth test or winding/culling issue | Keep depth testing; don't enable culling without checking winding |
| Pyramid is cut off | Camera distance/near/far planes unsuitable | Model translation and frustum |
| Shape changes on screen rotation | Aspect ratio not updated | Recompute projection in onSurfaceChanged |
| Shader errors | Context/API mismatch or failed program | GLES20 with ES2 context; inspect compile/link logs |
| App fails after device rotation | GPU resources not recreated | Recreate in onSurfaceCreated |

---

# 14. Experiments

1. Change the apex UV from (0.5,0) to (0,0). Observe how the image's top moves to one side of every triangle.
2. Change the base-left UV from (0,1) to (0.5,1). Observe horizontal compression.
3. Change only the right face's UV order. Explain why one face becomes mirrored or differently oriented.
4. Replace Angkor with a test image containing an obvious arrow to identify UV orientation errors.
5. Rotate only around X, then only around Y. Compare each view with the combined 30°/30° rotation.
6. Reverse the matrix multiplication order and explain why the final view changes.
7. Change GL_NEAREST to GL_LINEAR. Compare texture magnification.
8. Increase the base width while keeping the apex fixed. Describe how the same UV triangle stretches over a wider face.
9. Add the square base as two more triangles. Decide whether it should use this texture or a separate UV layout.
10. Add per-face normals and directional lighting in a later exercise, keeping UVs unchanged.

---

# 15. The complete mental model

\[
\text{3D vertices}
\xrightarrow{\text{UV correspondence}}
\text{image coordinates}
\xrightarrow{\text{fragment sampling}}
\text{face colours}
\xrightarrow{\text{MVP transform}}
\text{screen image}
\]

- Geometry says where each corner exists in 3D.
- UVs say which part of the photograph belongs at that corner.
- The vertex shader transforms position and forwards UV.
- The fragment shader samples the image.
- The renderer rotates, positions and projects the pyramid.
- The depth buffer ensures visible nearer faces hide geometry behind them.

Once the vertex order and UV order are correct, texture mapping is simple. Most errors in this task come from assigning the wrong UV pair to a vertex, not from the sampler itself.

---

# 16. Source and validation notes

The uploaded ZIP was inspected directly. Its original Pyramid.java uses the same five geometric points, repeats the four triangle faces as 12 vertices, uses the top-centre/bottom-left/bottom-right UV rule, loads R.drawable.angkor, binds texture unit zero and draws with GL_TRIANGLES.

The cleaned sample preserves that layout and the requested 30° rotations. It improves context ownership, shader error reporting, texture wrapping and matrix readability.

The mesh unit tests verify the 36 position floats, 24 UV floats, 12 triangle vertices, repeated apex UV and face-by-face mapping. They do not replace an Android build or visual emulator check.

**Not yet verified:** complete Android Studio Gradle build, shader execution on a physical device, and pixel-by-pixel comparison with the Coursera reference screenshot. Those require running the sample in Android Studio/emulator with an installed Android SDK.

## Next module

- [14 — Multiple 3D Objects, Face Culling & Alpha Blending](../14-opengl-es-multi-object-culling-alpha-blending/README.md)
