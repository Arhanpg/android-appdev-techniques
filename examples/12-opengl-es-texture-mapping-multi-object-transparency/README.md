# 12. Course 3 — Module 2: OpenGL ES Texture Mapping, Multiple Objects, Transparency and Interactive Zoom

This module continues after animation, touch and Phong lighting. It teaches how to cover 3D geometry with images, display differently textured objects in one scene, let the user choose an image from Android storage, and inspect the scene with multi-touch zoom.

The supplied lecture material demonstrates a textured globe, a second textured sphere, and a connecting surface with its own gradient texture. It shows the Java/GLES pipeline for texture coordinates, bitmap loading, texture objects, sampler uniforms and texture units. The closing section introduces multi-touch zoom and device/emulator sensor rotation.

> **Visual guides:** [UV coordinates to a globe](assets/texture-mapping/uv-to-globe.svg) · [Android texture-loading pipeline](assets/texture-mapping/texture-loading-pipeline.svg) · [Transparency and blending](assets/texture-mapping/transparency-blending.svg)

> **Source note:** The supplied material contains lecture slides and selected Java snippets, not a complete Android project ZIP. This module therefore separates what the lecture screenshots show from corrected implementation patterns and additional engineering guidance. The implementation files are teaching references, not a claim that an unseen complete course project has been reproduced byte-for-byte.

---

# 1. Learning outcomes

By the end, you should be able to:

- explain texture mapping and why a 2D image needs coordinates mapping it onto a 3D surface;
- understand normalised UV coordinates in the range [0,1];
- derive per-vertex UV values for a latitude/longitude sphere;
- understand equirectangular mapping for a virtual globe;
- explain the longitude seam and why the first and last columns need distinct U coordinates;
- allocate a FloatBuffer for UV data and bind it to a shader attribute;
- load an image from Android resources and upload it to an OpenGL ES texture;
- separate CPU bitmap decoding from GPU texture upload;
- explain MIN_FILTER, MAG_FILTER, LINEAR, NEAREST and CLAMP_TO_EDGE;
- bind multiple textures with texture units and sampler uniforms;
- assign different textures to spheres and a connector mesh;
- select an image through Android's Storage Access Framework;
- implement alpha blending with correct depth handling;
- implement pinch-to-zoom without unsafe cross-thread renderer updates;
- understand the sensor-driven rotation extension and lifecycle concerns.

## Prerequisites

You should already understand vertices, normals, triangle indices, vertex buffers, model/view/projection matrices, GLSurfaceView, GLSL shaders and the lighting techniques covered in [Module 11 — Animation, Touch and Phong Lighting](../11-opengl-es-animation-touch-and-phong-lighting/README.md).

---

# 2. What is a texture?

A texture is an image sampled by the GPU while rendering a geometric surface. Texture mapping is the process of defining which part of that image should appear at each point on the surface.

A sphere mesh already contains 3D positions, normals and triangle indices. None of those values tells the GPU which image pixel should be painted at a point. A texture coordinate supplies that missing information.

A mesh vertex may have several independent attributes:

| Attribute | Components | Purpose |
|---|---:|---|
| Position | x, y, z | Where the vertex is in 3D |
| Normal | nx, ny, nz | Which direction the surface faces |
| Colour | r, g, b, a | Per-vertex material tint |
| Texture coordinate | u, v | Which image location maps to this vertex |

A UV coordinate is not another 3D position. It is a 2D address into an image.

## 2.1 UV coordinates

The conventional names are u and v. Both are normalised:

\[
0\le u\le1,\qquad 0\le v\le1
\]

In the conventional lower-left-origin illustration:

| Corner | UV |
|---|---|
| Lower-left | (0, 0) |
| Lower-right | (1, 0) |
| Upper-left | (0, 1) |
| Upper-right | (1, 1) |

The range is independent of image resolution. A 256 × 128 image and a 4096 × 2048 image both use this normalised coordinate range.

A UV coordinate is not a pixel index. The sampler converts the normalised location into a texel lookup according to the texture dimensions and filtering mode.

## 2.2 Why each vertex needs UV coordinates

The GPU rasterises triangles. During rasterisation, vertex attributes are interpolated across each triangle. If each vertex has a UV pair, the fragment shader receives an interpolated UV pair for every fragment and can sample the corresponding image location.

For example, a triangle may have:

- A: UV (0,0)
- B: UV (1,0)
- C: UV (0,1)

The GPU interpolates between these coordinates across the triangle. The fragment shader samples the texture using those interpolated positions.

The mapping is attached to mesh vertices and interpolated across triangles; it is not an independent image pasted onto a rendered screenshot.

---

# 3. Mapping a 2D world map onto a sphere

The lecture uses a world map image to produce a virtual globe. This is an example of equirectangular mapping: longitude is mapped horizontally and latitude vertically.

A standard equirectangular image represents the complete 360-degree longitude range across the horizontal axis and the 180-degree latitude range from one pole to the other along the vertical axis.

A latitude/longitude sphere mesh already has a natural grid. This makes UV assignment convenient.

## 3.1 Geometry recap

For a sphere with radius r, polar angle theta and azimuth angle phi, the course uses:

\[
x=r\cos(\phi)\sin(\theta)
\]
\[
y=r\cos(\theta)
\]
\[
z=r\sin(\phi)\sin(\theta)
\]

The grid is sampled by:

\[
\theta=\frac{\text{row}\cdot\pi}{N_{lat}}
\]
\[
\phi=\frac{\text{column}\cdot2\pi}{N_{lon}}
\]

where N_lat is the number of latitude subdivisions and N_lon is the number of longitude subdivisions.

The position and UV coordinate are generated using the same row and column. That correspondence is the important part.

## 3.2 Deriving the UV coordinates

For every grid vertex:

\[
u=\frac{\text{column}}{N_{lon}}
\]
\[
v=\frac{\text{row}}{N_{lat}}
\]

This is the lecture's direct normalisation rule. If the image and mesh convention has the opposite vertical orientation, use:

\[
v=1-\frac{\text{row}}{N_{lat}}
\]

Do not blindly apply both conventions. Choose one based on how the image decoder populates the texture and on which end of the sphere is generated by row zero. Check the rendered globe with a known north-up map.

The source lecture shows the UV pair being appended in the same nested loop as vertex positions:

~~~java
textureCoordinateData[textureIndex++] =
        col / (float) noLongitude;

textureCoordinateData[textureIndex++] =
        row / (float) noLatitude;
~~~

The denominator is the number of subdivisions, not the number of vertices. Because the loops include both ends, the final coordinate reaches 1.0.

## 3.3 The longitude seam

The first and last longitude columns describe the same geometric meridian:

- column 0 has u = 0;
- column N_lon has u = 1.

Their 3D positions are equal (apart from floating-point error), but their UV coordinates must be different. One maps to the left edge of the image and one maps to the right edge.

This is why a sphere grid normally duplicates the seam vertices. If one vertex is reused for both sides, texture interpolation may try to interpolate from u near 1 back to u near 0 across a triangle, creating a visible smear.

The lecture's loop uses col <= noLongitude. This endpoint duplication is useful because it gives the mesh both seam UV values.

## 3.4 The poles and projection distortion

At the north and south poles, all longitude samples converge to the same 3D position. Their U coordinates can differ even though the positions coincide. This is valid for a conventional UV sphere, but can create tiny pinching artifacts around a pole.

Possible improvements include a separate pole vertex with carefully constructed triangles, a higher-quality pole topology, or a different projection for assets where polar distortion matters.

The rectangular equirectangular image also stretches near the poles. This is a property of the projection, not a bug in UV interpolation.

---

# 4. Generating and storing the UV buffer

The lecture defines a FloatBuffer for texture coordinates, an attribute handle, a static float array and two texture-coordinate components per vertex.

The two UV components are floats. A Java float occupies four bytes, so the explicit stride is:

\[
2\times4=8\text{ bytes}
\]

For tightly packed UV data, a stride of zero is also valid in glVertexAttribPointer because zero means tightly packed. The lecture stores the equivalent explicit byte count.

The expected number of float values is:

\[
2(N_{lat}+1)(N_{lon}+1)
\]

For 30 latitude segments and 30 longitude segments:

\[
2\times31\times31=1922\text{ floats}
\]

The storage is 7688 bytes.

The UV array is uploaded to a native-order direct buffer:

~~~java
ByteBuffer byteBuffer = ByteBuffer
        .allocateDirect(textureCoordinates.length * Float.BYTES)
        .order(ByteOrder.nativeOrder());

FloatBuffer textureBuffer = byteBuffer.asFloatBuffer();
textureBuffer.put(textureCoordinates);
textureBuffer.position(0);
~~~

Important details:

- allocate enough bytes for every float;
- use native byte order;
- use a direct buffer for GLES attribute data;
- reset the buffer position before passing it to GLES;
- keep the buffer alive for as long as the renderer needs it.

## 4.1 Binding the UV attribute

The vertex shader declares:

~~~glsl
attribute vec2 aTextureCoordinate;
varying vec2 vTextureCoordinate;

void main() {
    vTextureCoordinate = aTextureCoordinate;
    // Calculate gl_Position with the model/view/projection matrices.
}
~~~

After the shader program is linked, obtain the attribute location:

~~~java
mTextureCoordHandle = GLES20.glGetAttribLocation(
        mProgram,
        "aTextureCoordinate"
);
~~~

Before drawing the mesh:

~~~java
GLES20.glEnableVertexAttribArray(mTextureCoordHandle);

GLES20.glVertexAttribPointer(
        mTextureCoordHandle,
        2,
        GLES20.GL_FLOAT,
        false,
        textureStride,
        textureBuffer
);
~~~

The UV attribute pointer must be configured for the mesh that is about to be drawn. A sphere, another sphere and a connector mesh may each use different UV buffers.

---

# 5. Loading a texture image from Android resources

The lecture demonstrates storing a world map image in the application's drawable resources and loading it with BitmapFactory.

A typical Android resource path is:

~~~text
app/src/main/res/drawable-nodpi/world.jpg
~~~

Use a valid lower-case resource filename. drawable-nodpi is useful for texture assets when you do not want Android density scaling to resize the bitmap.

The lecture's flow is:

1. generate a GLES texture name;
2. decode the Android image resource into a Bitmap;
3. bind the texture name to GL_TEXTURE_2D;
4. upload the bitmap with GLUtils.texImage2D;
5. configure filtering and wrapping;
6. release the CPU bitmap when it is no longer needed.

Example:

~~~java
int[] textureIds = new int[1];
GLES20.glGenTextures(1, textureIds, 0);

if (textureIds[0] == 0) {
    throw new IllegalStateException("Could not allocate OpenGL texture");
}

Bitmap bitmap = BitmapFactory.decodeResource(
        context.getResources(),
        R.drawable.world
);

if (bitmap == null) {
    GLES20.glDeleteTextures(1, textureIds, 0);
    throw new IllegalArgumentException("Texture resource could not be decoded");
}

GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0]);
GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
        GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
bitmap.recycle();
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
~~~

This is a compact teaching example. In a production application, use try/finally for bitmap cleanup, check GL errors at useful boundaries, handle context loss and keep bitmap decoding off the GL thread.

## 5.1 CPU bitmap decoding and GPU texture upload are different jobs

A Bitmap is CPU-side Android image data. A GLES texture is GPU-side state. Calls such as glGenTextures, glBindTexture, glTexParameteri and GLUtils.texImage2D require a current GL context, normally the GLSurfaceView renderer thread.

A robust pipeline is:

1. decode the image on a worker thread;
2. send the resulting Bitmap to the renderer;
3. call GLSurfaceView.queueEvent(...);
4. upload the bitmap inside the queued GL-thread task;
5. store the resulting texture ID in renderer-owned state;
6. call requestRender() when the new texture is ready;
7. recycle the bitmap after upload finishes.

Do not make GL calls from the Activity result callback. That callback runs on the UI thread, not the renderer thread.

## 5.2 Texture filtering

| Parameter | Used when | Meaning |
|---|---|---|
| GL_TEXTURE_MIN_FILTER | Texture is minified | How texels are combined when a texture covers fewer screen pixels than its source resolution |
| GL_TEXTURE_MAG_FILTER | Texture is magnified | How texels are selected/interpolated when a texture covers more screen pixels than its source resolution |

**GL_NEAREST** selects the nearest texel. It produces a crisp, sometimes blocky or pixelated appearance.

**GL_LINEAR** interpolates nearby texels (typically bilinear filtering in 2D). The result is smoother, particularly when a texture is magnified.

The lecture screenshot uses a linear minification filter and a nearest magnification filter in one example. That is legal, but the two filters can make the object look different depending on zoom. Linear filtering for both is a common smooth default.

## 5.3 Wrapping and OpenGL ES 2.0 NPOT restrictions

GL_TEXTURE_WRAP_S controls U wrapping; GL_TEXTURE_WRAP_T controls V wrapping.

For a simple OpenGL ES 2.0-compatible texture, set both to GL_CLAMP_TO_EDGE. This is especially important for non-power-of-two textures. In ES 2.0, NPOT textures have restrictions: they must use clamp-to-edge wrapping and a non-mipmapped minification filter (nearest or linear) unless the relevant extension is available.

If you use a mipmap minification filter, generate mipmaps with glGenerateMipmap and ensure the texture dimensions/context support that path. Do not select a mipmap filter and forget to create the mipmaps; the texture can become incomplete.

For the initial learning example, linear minification + linear magnification + clamp-to-edge is a safe uncomplicated setup.

---

# 6. Passing texture coordinates through the shaders

The vertex shader forwards the UV attribute:

~~~glsl
attribute vec2 aTextureCoordinate;
varying vec2 vTextureCoordinate;

void main() {
    vTextureCoordinate = aTextureCoordinate;
    // Other position, normal and colour calculations remain here.
}
~~~

The fragment shader receives the interpolated UV and declares:

~~~glsl
varying vec2 vTextureCoordinate;
uniform sampler2D uTextureSampler;
uniform bool uUseTexture;
~~~

When texturing is enabled, it samples the image:

~~~glsl
vec4 textureColor = texture2D(
        uTextureSampler,
        vTextureCoordinate
);
~~~

A sampler does not contain the bitmap. It is a shader-side reference to an image bound to a texture unit.

## 6.1 Textured material and Phong lighting

The lecture's screenshot shows the sampled image colour being combined with ambient, diffuse and specular contributions. A useful distinction is:

- ambient and diffuse light modulate the textured material colour;
- specular light is a separate highlight contribution.

A typical equation is:

\[
C_{out}=C_{texture}\odot(C_{ambient}+C_{diffuse})+C_{specular}
\]

Here, the symbol \(\odot\) means component-wise multiplication. This preserves the colour pattern while letting lighting darken or brighten it. Simply adding all values without controlling their ranges can wash out the image or clip it to white.

The companion textured Phong fragment shader demonstrates this separation.

## 6.2 Texture enable/disable flag

The lecture uses uUseTexture to allow one shader program to draw a textured object or an ordinary coloured object:

~~~glsl
uniform bool uUseTexture;

void main() {
    vec4 baseColor = uUseTexture
        ? texture2D(uTextureSampler, vTextureCoordinate)
        : uMaterialColor;

    // Use baseColor in the material/lighting calculation.
}
~~~

This is useful when drawing an untextured connector or a second object with a solid colour using the same shader program.

---

# 7. Texture units: world sphere, sun sphere and connector

The course example uses different images for different parts of one scene:

- first sphere: world map;
- second sphere: sun image;
- connector/ring surface: gradient image.

Each image is loaded into a separate texture object. OpenGL ES makes these objects available to shaders through texture units.

## 7.1 Texture object, texture unit and sampler

These concepts are related, but not interchangeable:

- **Texture object:** the GPU resource that stores the image and texture parameters.
- **Texture unit:** a numbered binding slot such as GL_TEXTURE0, GL_TEXTURE1 or GL_TEXTURE2.
- **Sampler uniform:** a shader uniform containing the integer index of the texture unit to read from.

The integer value 1 in uTextureSampler means read from texture unit 1. It is not the texture ID returned by glGenTextures.

## 7.2 The three-unit sequence shown in the lecture

The lecture's code flow is conceptually:

~~~java
// World map on texture unit 0.
GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, worldTextureId);
GLES20.glUniform1i(textureSamplerHandle, 0);
drawWorldSphere();

// Sun image on texture unit 1.
GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sunTextureId);
GLES20.glUniform1i(textureSamplerHandle, 1);
drawSunSphere();

// Gradient image on texture unit 2.
GLES20.glActiveTexture(GLES20.GL_TEXTURE2);
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, connectorTextureId);
GLES20.glUniform1i(textureSamplerHandle, 2);
drawConnector();
~~~

The order matters:

1. make the correct texture unit active;
2. bind the intended texture object to GL_TEXTURE_2D on that unit;
3. point the sampler uniform at that unit number;
4. bind the correct UV buffer/attribute;
5. issue the draw call.

glActiveTexture changes the active unit for subsequent texture-binding calls. It does not set the sampler uniform. glUniform1i sets the sampler's unit index.

When objects are drawn in a different order, rebind the correct texture and UV buffer before each object. Do not assume a previously active unit or bound texture is still the desired one.

| Draw call | Texture unit | Texture object | Sampler integer | UV buffer |
|---|---|---|---:|---|
| World sphere | GL_TEXTURE0 | World texture | 0 | World sphere UVs |
| Sun sphere | GL_TEXTURE1 | Sun texture | 1 | Sun sphere UVs |
| Connector | GL_TEXTURE2 | Gradient texture | 2 | Connector UVs |

You can also reuse one unit and bind a different texture before each draw call. Multiple units are useful when a draw needs more than one texture at once, or when they make the sample easier to reason about.

---

# 8. Texture coordinates for the connector/ring surface

The arbitrary shape from the previous module is built from two spheres connected by a mesh. The connector is not another ordinary sphere, so its UVs must be designed for its own topology.

The lecture divides the connector into longitudinal sections and assigns vertical texture coordinates at the section boundaries:

- first boundary: v = 0;
- second boundary: v = 0.33 (approximately 1/3);
- third boundary: v = 0.66 (approximately 2/3);
- fourth boundary: v = 1.

For every longitude column:

\[
u=\frac{\text{column}}{N_{lon}}
\]

For section index j across S sections:

\[
v=\frac{j}{S}
\]

With three bands, the four boundary values are 0, 1/3, 2/3 and 1. This maps the gradient image vertically along the connector while longitude runs around its circumference.

The lecture shows the UV buffer for each mesh section being constructed separately. Texture coordinates must follow the connector's own vertex order. Reusing the sphere's UV buffer without checking topology maps the wrong image region to the connector.

See the companion TextureCoordinates.java for sphere and connector UV generation.

---

# 9. Let the user choose a texture image

The lecture demonstrates a file picker so that a texture can be selected at runtime rather than embedded as an app resource.

The screenshots use the Android Storage Access Framework:

~~~java
Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
intent.addCategory(Intent.CATEGORY_OPENABLE);
intent.setType("image/*");
startActivityForResult(intent, READ_IMAGE_FILE_REQUEST_CODE);
~~~

The system document picker returns a content URI, not necessarily a normal filesystem path.

## 9.1 A content URI is not a filesystem path

A content:// URI identifies content exposed by a document provider. Avoid trying to turn it into a raw path such as /storage/emulated/0/...

Use ContentResolver to read it:

~~~java
try (InputStream input =
        context.getContentResolver().openInputStream(imageUri)) {
    Bitmap bitmap = BitmapFactory.decodeStream(input);
}
~~~

A provider may stream data and may not expose a directly addressable file. The URI is the correct abstraction.

## 9.2 Modern Activity Result API

For new Android code, use the Activity Result API rather than the older startActivityForResult/onActivityResult pair:

~~~java
private final ActivityResultLauncher<String[]> imagePicker =
        registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        handleSelectedImage(uri);
                    }
                }
        );

// Launch from a UI action:
imagePicker.launch(new String[] {"image/*"});
~~~

Register the launcher before the Activity or Fragment is started, following the Activity Result API lifecycle rules.

If the selected URI must remain usable after process recreation or a later app launch, take and persist the provider's read permission where supported. Handle SecurityException and provider-specific failure cases; not every URI provider supports every persistence operation.

## 9.3 Decode large images carefully

A user can choose a very large photograph. Decoding it at full resolution can consume substantial memory, and the GPU has a maximum supported texture size.

Recommended sequence:

1. decode only image bounds;
2. query GL_MAX_TEXTURE_SIZE on the GL thread;
3. choose a maximum decode dimension suitable for the device and scene;
4. use BitmapFactory.Options.inSampleSize to downsample;
5. decode the bitmap on a worker thread;
6. upload it on the GL thread;
7. recycle the bitmap after upload.

The companion TextureBitmapDecoder.java demonstrates bounds-first sampled decoding. The renderer should still query its actual GL limits.

## 9.4 Keep UI, decode and GL responsibilities separated

| Work | Correct place |
|---|---|
| Launch image picker | Android UI thread |
| Receive selected URI | Activity Result callback / UI thread |
| Decode/compress bitmap | Worker thread |
| Create/bind/upload GLES texture | GL thread |
| Update renderer-owned texture ID | GL thread |
| Request a new frame | GLSurfaceView.requestRender() after state is ready |

A common bug is uploading a texture directly in onActivityResult. That callback is not running with the renderer's EGL context current.

## 9.5 Replacing a texture safely

When a user selects a new image for a sphere:

1. decode the new bitmap;
2. queue an upload task on the GL thread;
3. create and upload a new texture object;
4. replace the renderer's old texture ID only after the new upload succeeds;
5. call glDeleteTextures on the old texture from the GL thread;
6. request a frame.

Do not delete a texture ID while another draw still expects it. Do not retain every decoded bitmap after GPU upload if the CPU copy is no longer needed.

---

# 10. Transparency and blending

The opening course description mentions transparency and blending. The supplied excerpt does not show the dedicated blending shader/state code, so this section supplies the necessary graphics foundation rather than attributing exact calls to an unseen slide.

A texture can contain an alpha channel in addition to RGB. Alpha indicates how opaque a source pixel is:

- alpha = 1: fully opaque;
- alpha = 0: fully transparent;
- values between 0 and 1: partially transparent.

A transparent texture does not automatically become transparent on screen. The renderer must enable blending and configure the blend factors.

## 10.1 Standard alpha blending equation

For conventional (straight-alpha) source colours:

\[
C_{out}=\alpha_s C_s+(1-\alpha_s)C_d
\]

where Cs is the source fragment colour, alpha_s is its alpha, Cd is the colour already in the framebuffer and Cout is the blended output.

At alpha 1, the source covers the destination. At alpha 0, the destination remains visible. At alpha 0.5, source and destination contribute equally.

## 10.2 Enabling conventional blending

For a straight-alpha texture:

~~~java
GLES20.glEnable(GLES20.GL_BLEND);
GLES20.glBlendFunc(
        GLES20.GL_SRC_ALPHA,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);
~~~

The fragment shader must output the sampled alpha:

~~~glsl
vec4 texel = texture2D(uTextureSampler, vTextureCoordinate);
gl_FragColor = vec4(litRgb, texel.a);
~~~

Do not force output alpha to 1.0 if you expect transparent texels to reveal objects behind them.

## 10.3 Opaque and transparent objects need different draw handling

A robust simple renderer generally draws opaque objects first, then transparent objects approximately back-to-front.

Depth testing should normally remain enabled for transparent objects so hidden surfaces do not incorrectly appear through nearer opaque geometry. However, transparent objects usually should not write to the depth buffer while being drawn:

~~~java
// Opaque pass
GLES20.glDisable(GLES20.GL_BLEND);
GLES20.glDepthMask(true);
drawOpaqueObjects();

// Transparent pass
GLES20.glEnable(GLES20.GL_BLEND);
GLES20.glBlendFunc(
        GLES20.GL_SRC_ALPHA,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);
GLES20.glDepthMask(false);
drawTransparentObjectsBackToFront();

// Restore state for the next frame/pass.
GLES20.glDepthMask(true);
GLES20.glDisable(GLES20.GL_BLEND);
~~~

Disabling depth writes for the transparent pass prevents an early transparent surface from blocking later transparent surfaces. It does not disable depth testing.

This simple ordering is not a perfect solution for intersecting transparent objects or transparent meshes that cannot be sorted as a whole.

## 10.4 Premultiplied alpha

Some image pipelines store RGB already multiplied by alpha. This is called premultiplied alpha. Such textures need matching blend factors, commonly:

~~~java
GLES20.glBlendFunc(
        GLES20.GL_ONE,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);
~~~

Do not combine premultiplied texture values with the straight-alpha blend function without understanding the result. The wrong combination can produce dark or bright fringes around transparent edges.

## 10.5 Common blending mistakes

- forgetting glEnable(GL_BLEND);
- forgetting to output sampled alpha;
- using the wrong blend factors for the texture's alpha convention;
- drawing transparent objects before opaque objects;
- disabling depth testing instead of only disabling depth writes;
- leaving glDepthMask(false) enabled for the next frame;
- assuming transparency is handled simply because the image file is PNG;
- expecting sorting to solve intersecting or cyclic transparent surfaces.

---

# 11. Interactive pinch-to-zoom

The lecture's final segment introduces multi-touch zoom so the user can inspect the globe more closely.

A pinch gesture uses two touch pointers. As the distance between the pointers changes, the renderer changes the view scale or camera distance.

A ScaleGestureDetector is preferable to manually calculating every pointer distance for a conventional Android pinch gesture.

Example integration:

~~~java
private final ScaleGestureDetector scaleDetector =
        new ScaleGestureDetector(
                context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        float scaleFactor = detector.getScaleFactor();

                        glView.queueEvent(() -> {
                            renderer.applyZoomFactor(scaleFactor);
                        });

                        glView.requestRender();
                        return true;
                    }
                }
        );

@Override
public boolean onTouchEvent(MotionEvent event) {
    scaleDetector.onTouchEvent(event);
    return true;
}
~~~

The exact owner may be MyView, the Activity or a gesture-aware wrapper. Ensure the same event is not also interpreted as one-finger rotation unless intentional.

## 11.1 Apply zoom as a bounded scale

Repeated multiplication can grow without bound, so constrain the zoom:

~~~java
public void applyZoomFactor(float factor) {
    if (!Float.isFinite(factor) || factor <= 0f) {
        return;
    }

    zoomScale *= factor;
    zoomScale = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoomScale));
}
~~~

PinchZoomState.java implements this bounded update and can be tested without Android.

## 11.2 Scale the object or move the camera?

There are two common approaches.

**Model scaling:** multiply the object's model transform by a uniform scale. This enlarges geometry in the scene. It is simple but can interact with lighting and clipping if the scene is not designed for it.

**Camera zoom:** decrease the camera's distance from the object or modify the projection field of view. This is often a more natural way to inspect a globe. Keep near and far planes appropriate so the object is not clipped.

Avoid applying unbounded scale directly to raw vertex coordinates. Maintain zoom as renderer state and apply it in the matrix calculation.

## 11.3 One-finger rotation versus two-finger zoom

The application can support both:

- one pointer moving: rotate the object;
- two pointers moving apart or together: zoom;
- gesture ending: reset the pointer baseline so the next gesture does not jump.

A ScaleGestureDetector identifies a scaling gesture. If the same view also implements rotation, use pointer count and gesture state to prevent scaling events from also causing accidental rotation.

Because GLSurfaceView often uses RENDERMODE_WHEN_DIRTY, every meaningful interaction should request a new frame after renderer state has been updated.

---

# 12. Sensor-driven rotation (optional input path)

The lecture mentions using the emulator's virtual sensor to rotate a textured object. This is a separate input path from pinch-to-zoom.

Android sensors can provide orientation-related measurements, but the correct sensor and coordinate conversion depend on the desired effect:

- rotation vector: convenient fused orientation representation when available;
- gyroscope: angular velocity, which must be integrated over time and can drift;
- accelerometer: gravity and motion information, not a complete yaw measurement on its own.

Register sensors only while the relevant screen is active, unregister in the appropriate lifecycle callback, and move renderer state changes to the GL thread. Map device coordinates to the scene's coordinate system deliberately; device axes and world axes are not automatically identical.

The supplied excerpt demonstrates emulator sensor rotation but does not contain the complete sensor implementation. Treat this as the next implementation extension rather than a claim that a full sensor controller is included in the screenshots.

---

# 13. End-to-end render pipeline

1. Generate sphere or connector geometry.
2. Generate one UV pair for each corresponding vertex.
3. Copy UV values into a direct native-order FloatBuffer.
4. Decode the image into a Bitmap off the GL thread.
5. Queue GPU texture creation and bitmap upload on the GL thread.
6. Configure texture filtering and wrapping.
7. Bind the texture to a texture unit.
8. Set the sampler uniform to the matching unit number.
9. Bind the mesh's own UV buffer to aTextureCoordinate.
10. Draw the mesh.
11. In the fragment shader, sample the texture and combine it with material/lighting.
12. If alpha is present, draw through the blending pass with appropriate depth and ordering.
13. On user input, update renderer-owned rotation/zoom state and request another frame.

The most important separation is between geometry mapping, image resource handling, shader sampling and render state. When these are kept distinct, bugs are easier to isolate.

---

# 14. Debugging checklist

| Symptom | Likely cause | What to inspect |
|---|---|---|
| Sphere is solid-coloured | Texture disabled or sampler not set | uUseTexture, sampler uniform and texture binding |
| Entire sphere shows one pixel/colour | UV attribute pointer or buffer position wrong | glVertexAttribPointer, stride and buffer position |
| World map appears upside down | V-axis/image row convention mismatch | Toggle V inversion and verify north/south landmarks |
| Texture is stretched or skewed | UVs generated with wrong denominator/order | Same row/column order as vertex array |
| Visible vertical seam | Longitude seam vertices not duplicated | u=0 and u=1 endpoint vertices |
| Texture missing after image picker | Using file path instead of content URI | ContentResolver.openInputStream |
| GLUtils.texImage2D fails | No current GL context or invalid bitmap | Upload only on GL thread; validate bitmap |
| Black/white texture | Incomplete texture, wrong sampler unit or format issue | Min filter, wrap mode, bound unit and GL errors |
| Texture appears pixelated | Nearest filter or insufficient source resolution | Linear filtering or higher-resolution texture |
| NPOT image is incomplete on ES 2.0 | Illegal wrap or mipmap configuration | Clamp-to-edge and non-mipmap min filter |
| Wrong image appears on an object | Texture unit/sampler not updated | Bind correct ID and set sampler for each draw |
| Transparent sprite has a dark halo | Alpha convention mismatch | Straight versus premultiplied alpha |
| Transparent object hides another transparent object | Wrong draw order or depth writes | Sort back-to-front and disable depth writes during transparent pass |
| Pinch zoom jumps | Gesture baseline/pointer handling issue | ScaleGestureDetector and pointer transitions |
| Renderer state changes randomly | UI thread writes shared GL state | queueEvent and renderer-owned state |

---

# 15. Exercises

1. Map the world image onto the sphere and locate a recognisable continent.
2. Reverse only the V coordinate. Explain the visible change.
3. Set longitude subdivisions to 12, 24, 48 and 96. Compare geometry smoothness and seam quality.
4. Deliberately remove the duplicated longitude endpoint. Observe the seam/interpolation problem.
5. Load a second image and bind it to the second sphere using texture unit 1.
6. Generate UVs for the connector with vertical bands at 0, 1/3, 2/3 and 1. Map a gradient texture.
7. Replace the resource-based texture with a user-selected image from the system document picker.
8. Pick a very large image and implement bounds-first sampled decoding.
9. Compare GL_NEAREST and GL_LINEAR during magnification.
10. Add a transparent PNG and implement the opaque/transparent render passes.
11. Draw two partially transparent objects that overlap. Change their draw order and explain why the result changes.
12. Add pinch zoom with minimum and maximum values. Verify repeated pinches cannot produce infinite or negative scale.
13. Combine one-finger rotation with two-finger zoom without interpreting one gesture as both.
14. Add sensor-driven rotation as an optional extension and test Activity pause/resume behaviour.

---

# 16. What comes next?

This module establishes the image-mapping and interaction pipeline. Natural follow-on topics include texture atlases and sprite sheets, mipmapping and anisotropic filtering, cube maps and environment mapping, normal maps and bump mapping, order-independent transparency, physically based materials and image-based lighting.

The immediate next step is to implement and run the textured globe on an Android device/emulator, then validate texture orientation, multiple texture binding, selected-image upload and pinch zoom separately.

---

# 17. Key takeaways

- A texture is an image resource; UV coordinates tell the GPU where to sample it.
- Every textured vertex needs a UV pair that follows the mesh's vertex order.
- A UV sphere uses longitude for U and latitude for V.
- The first and last longitude samples share 3D positions but use u=0 and u=1 to preserve the texture seam.
- Android bitmap decoding is CPU work; OpenGL texture creation/upload belongs on the GL thread.
- A sampler uniform stores a texture-unit index, not a texture object ID.
- Each draw must use the right texture, sampler and UV buffer.
- Alpha values require a blending configuration; alpha in an image alone is not enough.
- Transparent surfaces require deliberate render ordering and depth-write handling.
- Pinch zoom should update bounded renderer state, then request a new frame.

**Mental model:**

\[
\text{Image}\xrightarrow{\text{UV mapping}}\text{Mesh surface}
\xrightarrow{\text{sampler}}\text{Fragment colour}
\xrightarrow{\text{lighting/blending}}\text{Framebuffer}
\]

Once this data flow is clear, a textured globe is no longer a mysterious graphics effect. It is a mesh with an extra per-vertex attribute, an uploaded GPU image, a sampler binding and a fragment-shader lookup.

## Next module

- [15 — Interactive Virtual Globe: Touch, Pinch Zoom and Android Sensors](../15-opengl-es-virtual-globe-touch-and-sensors/README.md)


- [13 — Textured 3D Pyramid: Angkor Wat](../13-opengl-es-textured-pyramid-angkor-wat/README.md)
