# 16. OpenGL ES Framebuffers: Off-screen Rendering, Mirrors and Fading Reflections

This module extends the interactive 3D scene from Module 15. Instead of drawing every object directly into the window's default framebuffer, the renderer first draws a scene into an application-created **off-screen framebuffer object (FBO)**. The FBO's colour attachment is a texture, so that image can be sampled later and displayed on a plane, applied to another 3D object, or processed by a shader.

The lecture develops three outcomes from the same technique:

1. **Off-screen rendering:** render a 3D scene to a texture rather than directly to the screen.
2. **Mirror/reflection effect:** flip the captured texture vertically, dim it, and draw it on a plane under the original object.
3. **Fading reflection:** calculate a vertical fade using \`gl_FragCoord.y\`, the framebuffer height, and an exponential attenuation function.

The uploaded \`dummy.zip\` contains 24 lecture screenshots. They show the rendering-pipeline diagram, colour/depth attachments, framebuffer creation code, a textured display quad, the mirror UV-coordinate flip, the renderer pass order, and the final fading equation. The ZIP contains screenshots rather than the original Android Studio source project; the Kotlin sample in this module is therefore a clean, GLES20-compatible implementation of the demonstrated concepts, not a byte-for-byte transcription of unseen Java files.

> **Visual guides:** [FBO attachment layout](assets/framebuffer-attachments.svg) · [Off-screen render pipeline](assets/offscreen-render-pipeline.svg) · [Mirror UV flip](assets/mirror-uv-flip.svg) · [Exponential reflection fade](assets/reflection-fade.svg)

> **Sample implementation:** [Kotlin sample README](sample-code/README.md) · [Framebuffer target](sample-code/FramebufferTarget.kt) · [Texture display quad](sample-code/FramebufferTextureQuad.kt) · [Pass controller](sample-code/FramebufferEffectsPipeline.kt) · [Fade math and tests](sample-code/ReflectionFadeMath.kt)

---

# 1. Learning outcomes

By the end of this module, you should be able to:

- explain the colour and depth information required to render a 3D scene correctly;
- distinguish the window's default framebuffer from an application-created framebuffer object;
- explain the difference between a framebuffer object, texture object and renderbuffer object;
- create a framebuffer with a texture colour attachment and a renderbuffer depth attachment;
- allocate and initialise an empty RGBA texture for GPU rendering;
- attach colour and depth storage to the correct attachment points;
- check framebuffer completeness and identify common failure causes;
- bind an off-screen framebuffer, set its viewport, clear it and draw a scene;
- restore the default framebuffer and window viewport before rendering to the screen;
- display an FBO colour texture on a 2D plane using a sampler shader;
- choose texture coordinates and an orthographic projection for a screen-aligned display plane;
- explain why discarding near-black texels is a simple chroma-key approximation rather than general transparency;
- flip a captured image vertically for a mirror-like reflection;
- dim the reflected image with a brightness multiplier;
- derive and implement the lecture's exponential fade function;
- order multiple render passes without sampling from a texture that is still attached to the active draw framebuffer;
- recreate framebuffer resources when the surface size or EGL context changes;
- distinguish the lecture's GLES32 / 24-bit depth path from the GLES20-compatible sample.

---

# 2. Recap: where the framebuffer sits in the graphics pipeline

The GPU rendering pipeline transforms application geometry into pixels:

1. The application prepares vertex positions, normals, colours and other attributes.
2. The vertex shader transforms vertices into clip space.
3. Primitive assembly joins vertices into triangles, lines or points.
4. Clipping and rasterisation determine which fragments are covered by the primitives.
5. The fragment shader computes a colour for each generated fragment.
6. Per-fragment operations such as depth testing, stencil testing and blending determine which values are written.
7. Surviving values update the framebuffer's attachments.
8. The window system presents the default framebuffer to the display.

A simplified model is:

\[
\text{Vertices}
\rightarrow
\text{Vertex shader}
\rightarrow
\text{Rasterisation}
\rightarrow
\text{Fragment shader}
\rightarrow
\text{Depth / blending}
\rightarrow
\text{Framebuffer}
\]

A framebuffer is not just a flat image. A normal 3D render target needs colour storage and usually depth storage:

- **Colour** stores the visible red, green, blue and alpha components.
- **Depth** stores the depth value used to decide which fragment is in front of another.

Without depth information, a 3D object made of many overlapping triangles can be drawn in the wrong order. For example, the front surface of a 3D letter A should hide the parts of the letter S behind it.

## 2.1 The default framebuffer

The default framebuffer is the render target supplied by the window system. In OpenGL ES it is selected by binding framebuffer name zero:

~~~java
GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
~~~

When you draw to this target, the result is intended to become the visible contents of the GLSurfaceView surface.

The application does not allocate or delete the default framebuffer. The Android/EGL window system owns it.

## 2.2 An application-created framebuffer

An application-created framebuffer object lets the GPU render into storage owned by the application. Its colour attachment can be a texture. Its depth attachment can be a renderbuffer or, when later sampling is required, a depth texture on supported configurations.

The key difference is:

| Default framebuffer | Application FBO |
|---|---|
| Supplied by EGL/window system | Created by the application |
| Usually represents the visible surface | Usually represents an off-screen target |
| Bound with framebuffer name 0 | Bound with the generated FBO ID |
| Presented by the window system | Must be sampled, copied or otherwise consumed by the app |
| Size follows the surface | Size is chosen by the application |

**Important:** an FBO object is a collection of attachment references and render state. The FBO does not itself store the pixels. The texture and renderbuffer objects store the image/depth data.

---

# 3. The three objects: framebuffer, texture and renderbuffer

It is useful to separate these concepts before writing the setup code.

## 3.1 Framebuffer object (FBO)

A framebuffer object describes which images are used for a particular rendering target. It contains attachment points such as:

- \`GL_COLOR_ATTACHMENT0\`;
- \`GL_DEPTH_ATTACHMENT\`;
- \`GL_STENCIL_ATTACHMENT\`, when a stencil attachment is provided.

In the lecture's example, one FBO is created and the scene is rendered into its colour and depth attachments.

## 3.2 Texture attachment: the colour image

A texture can be attached to the framebuffer's colour attachment:

~~~java
GLES20.glFramebufferTexture2D(
    GLES20.GL_FRAMEBUFFER,
    GLES20.GL_COLOR_ATTACHMENT0,
    GLES20.GL_TEXTURE_2D,
    frameBufferTextureId,
    0
);
~~~

This makes the rendered colour available as a normal 2D texture after the FBO is no longer bound for drawing.

That is the central trick behind the mirror effect:

\[
\text{Scene}
\rightarrow
\text{FBO colour texture}
\rightarrow
\text{Texture sampler}
\rightarrow
\text{Mirror plane}
\]

## 3.3 Renderbuffer attachment: the depth image

The lecture uses a renderbuffer for depth. A renderbuffer is a GPU image-storage object intended for rendering attachments. Unlike a texture, it is not directly sampled by an ordinary GLSL sampler.

For the GLES20-compatible sample:

~~~java
GLES20.glGenRenderbuffers(1, renderbufferIds, 0);
GLES20.glBindRenderbuffer(
    GLES20.GL_RENDERBUFFER,
    renderbufferIds[0]
);
GLES20.glRenderbufferStorage(
    GLES20.GL_RENDERBUFFER,
    GLES20.GL_DEPTH_COMPONENT16,
    width,
    height
);
GLES20.glFramebufferRenderbuffer(
    GLES20.GL_FRAMEBUFFER,
    GLES20.GL_DEPTH_ATTACHMENT,
    GLES20.GL_RENDERBUFFER,
    renderbufferIds[0]
);
~~~

The lecture screenshots use \`GLES32\` and \`GL_DEPTH_COMPONENT24\`. That is a higher-version path. The GLES20 sample uses \`GL_DEPTH_COMPONENT16\`, which is a portable core depth renderbuffer format for ES 2.0.

## 3.4 Why colour uses a texture but depth uses a renderbuffer

The colour result must be sampled by a later shader pass, so it needs to be a texture. The depth result only needs to help the GPU test which object is in front during the off-screen scene pass, so a renderbuffer is sufficient.

A depth texture is useful for effects such as shadow mapping, depth-of-field or custom depth comparisons, but it is not required for the basic mirror/reflection example.

---

# 4. Creating the framebuffer step by step

The creation sequence is:

1. Generate a framebuffer ID.
2. Generate a 2D texture ID for the colour image.
3. Allocate empty RGBA texture storage with the desired width and height.
4. Set texture filtering and wrapping parameters.
5. Bind the generated framebuffer.
6. Attach the colour texture to \`GL_COLOR_ATTACHMENT0\`.
7. Generate a renderbuffer ID for depth.
8. Allocate depth storage.
9. Attach the renderbuffer to \`GL_DEPTH_ATTACHMENT\`.
10. Check framebuffer completeness.
11. Unbind the framebuffer and restore the texture/renderbuffer bindings.

The attachment layout is illustrated in [FBO attachment layout](assets/framebuffer-attachments.svg).

## 4.1 Generate the framebuffer

~~~java
int[] framebufferIds = new int[1];
GLES20.glGenFramebuffers(1, framebufferIds, 0);
int framebufferId = framebufferIds[0];
~~~

The returned integer is a GPU object name. It is not a Java object reference and it does not contain the pixel data.

## 4.2 Allocate the colour texture

The colour texture is an empty allocation at first. The final pixels are written when objects are drawn into the framebuffer.

~~~java
int[] textureIds = new int[1];
GLES20.glGenTextures(1, textureIds, 0);

GLES20.glBindTexture(
    GLES20.GL_TEXTURE_2D,
    textureIds[0]
);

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

GLES20.glTexImage2D(
    GLES20.GL_TEXTURE_2D,
    0,
    GLES20.GL_RGBA,
    width,
    height,
    0,
    GLES20.GL_RGBA,
    GLES20.GL_UNSIGNED_BYTE,
    null
);
~~~

The final \`null\` means the application is allocating storage without uploading an initial CPU-side pixel array.

The lecture uses \`GL_NEAREST\`. This returns the nearest texel and can make the result appear crisp or pixelated when enlarged. \`GL_LINEAR\` interpolates neighbouring texels and can produce smoother scaling. Both are useful; choose according to the effect.

The wrapping mode is \`GL_CLAMP_TO_EDGE\` so texture lookups at the boundary do not repeat pixels from the opposite side. This is also the safe choice for non-power-of-two render-target dimensions in the GLES20 path when mipmaps are not used.

## 4.3 Attach the texture to the framebuffer

~~~java
GLES20.glBindFramebuffer(
    GLES20.GL_FRAMEBUFFER,
    framebufferId
);

GLES20.glFramebufferTexture2D(
    GLES20.GL_FRAMEBUFFER,
    GLES20.GL_COLOR_ATTACHMENT0,
    GLES20.GL_TEXTURE_2D,
    textureIds[0],
    0
);
~~~

The texture is now the framebuffer's colour attachment zero.

## 4.4 Allocate and attach depth storage

~~~java
int[] renderbufferIds = new int[1];
GLES20.glGenRenderbuffers(1, renderbufferIds, 0);

GLES20.glBindRenderbuffer(
    GLES20.GL_RENDERBUFFER,
    renderbufferIds[0]
);

GLES20.glRenderbufferStorage(
    GLES20.GL_RENDERBUFFER,
    GLES20.GL_DEPTH_COMPONENT16,
    width,
    height
);

GLES20.glFramebufferRenderbuffer(
    GLES20.GL_FRAMEBUFFER,
    GLES20.GL_DEPTH_ATTACHMENT,
    GLES20.GL_RENDERBUFFER,
    renderbufferIds[0]
);
~~~

The colour and depth attachments should have matching dimensions for the intended render target.

## 4.5 Check framebuffer completeness

Never assume that creating IDs and attaching images means the framebuffer is usable.

~~~java
int status = GLES20.glCheckFramebufferStatus(
    GLES20.GL_FRAMEBUFFER
);

if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
    throw new IllegalStateException(
        "Framebuffer is incomplete. Status = 0x" +
        Integer.toHexString(status)
    );
}
~~~

The lecture logs an error when the result is not \`GL_FRAMEBUFFER_COMPLETE\`. The sample goes a step further and reports the status in hexadecimal so it can be diagnosed.

Common causes include:

- no colour attachment;
- an attachment with zero width or height;
- unsupported attachment format;
- colour and depth attachments with incompatible dimensions;
- an attachment object that was deleted or never allocated;
- using an API/format not supported by the selected OpenGL ES context.

See [glCheckFramebufferStatus](https://docs.gl/es2/glCheckFramebufferStatus) for the completeness rules.

## 4.6 Unbind after setup

~~~java
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0);
GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
~~~

Unbinding does not destroy the attachments. It only changes which objects are currently bound.

---

# 5. Initialising a render-target texture

The lecture describes an \`initializeTexture\` function. A reusable implementation accepts:

- the texture unit to activate;
- the generated texture ID;
- width and height;
- the pixel format and pixel type.

For a colour framebuffer texture, a helper can look like:

~~~java
private static void initializeColorTexture(
        int textureId,
        int width,
        int height
) {
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);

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

    GLES20.glTexImage2D(
        GLES20.GL_TEXTURE_2D,
        0,
        GLES20.GL_RGBA,
        width,
        height,
        0,
        GLES20.GL_RGBA,
        GLES20.GL_UNSIGNED_BYTE,
        null
    );

    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
}
~~~

For an off-screen colour texture, the format describes the storage format. It is not a request to read an image file. No Bitmap is needed because the GPU will fill this texture while rendering.

---

# 6. Rendering into the off-screen framebuffer

Creating an FBO does not automatically render anything into it. The renderer has to bind it for the pass, set the viewport to its dimensions, clear its attachments and issue normal draw calls.

The sequence is:

~~~java
// 1. Bind the off-screen target.
GLES20.glBindFramebuffer(
    GLES20.GL_FRAMEBUFFER,
    framebufferId
);

// 2. Use the FBO's dimensions, not the window dimensions.
GLES20.glViewport(0, 0, framebufferWidth, framebufferHeight);

// 3. Clear the previous colour and depth values.
GLES20.glClearColor(0f, 0f, 0f, 0f);
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);

// 4. Draw the normal 3D scene.
sphere.draw(sceneMvpMatrix, sceneModelViewMatrix);

// 5. Return to the window's default framebuffer.
GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);

// 6. Restore the screen viewport.
GLES20.glViewport(0, 0, screenWidth, screenHeight);
~~~

## 6.1 Why the viewport must be changed

Binding an FBO does not automatically change the OpenGL viewport. The viewport is separate global render state.

For example, if the screen is 1080 × 2400 but the FBO is 512 × 512, you must set the viewport to 512 × 512 during the off-screen pass. Otherwise the scene may be clipped or scaled incorrectly.

After unbinding, set the viewport back to the screen size before drawing to the default framebuffer.

## 6.2 Why the target must be cleared

If the FBO is reused across frames without clearing it, pixels that are not overwritten by the current scene can retain colour/depth data from the previous frame.

For a mirror/reflection texture, clearing the colour to transparent black is useful:

~~~java
GLES20.glClearColor(0f, 0f, 0f, 0f);
~~~

The alpha channel remains zero in untouched regions, while ordinary opaque fragments drawn by the scene can write alpha one.

The depth attachment must also be cleared before rendering the scene:

~~~java
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);
~~~

## 6.3 The framebuffer is not visible yet

The FBO pass only creates an image in its texture attachment. It does not present anything to the user.

To display the result, the renderer must bind the default framebuffer and draw geometry whose fragment shader samples the FBO colour texture.

---

# 7. Displaying the framebuffer texture on a 2D plane

The lecture creates a class named \`FrameBufferDisplay\`. It draws a rectangular plane and maps the FBO colour texture onto that plane.

A four-vertex quad is sufficient:

~~~java
float[] displayVertices = {
    -1f, -1f, 1f,
     1f, -1f, 1f,
     1f,  1f, 1f,
    -1f,  1f, 1f
};

short[] displayIndices = {
    0, 1, 2,
    0, 2, 3
};

float[] displayTextureCoordinates = {
    0f, 0f,
    1f, 0f,
    1f, 1f,
    0f, 1f
};
~~~

Each vertex has a position and a corresponding UV coordinate. The indices create two triangles.

## 7.1 Vertex shader

The vertex shader transforms the plane using the model-view-projection matrix and forwards UV coordinates:

~~~glsl
attribute vec3 aVertexPosition;
attribute vec2 aTextureCoordinate;

uniform mat4 uMvpMatrix;

varying vec2 vTextureCoordinate;

void main() {
    gl_Position =
        uMvpMatrix * vec4(aVertexPosition, 1.0);

    vTextureCoordinate = aTextureCoordinate;
}
~~~

## 7.2 Fragment shader

The fragment shader samples the framebuffer texture:

~~~glsl
precision mediump float;

uniform sampler2D uTextureSampler;
varying vec2 vTextureCoordinate;

void main() {
    vec4 fragmentColor = texture2D(
        uTextureSampler,
        vTextureCoordinate
    );

    gl_FragColor = fragmentColor;
}
~~~

In an ES 2.0 shader, \`texture2D\` and \`gl_FragColor\` are the expected GLSL ES 1.00 syntax used by this sample.

## 7.3 Bind the framebuffer texture for sampling

The lecture activates texture unit one, binds the colour texture and sets the sampler uniform to one:

~~~java
GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
GLES20.glBindTexture(
    GLES20.GL_TEXTURE_2D,
    frameBufferTextureId
);
GLES20.glUniform1i(textureSamplerHandle, 1);
~~~

The sampler uniform stores a **texture-unit index**, not the texture object ID. The texture object ID is supplied to \`glBindTexture\`.

The sample uses texture unit zero to keep the helper self-contained. Both are correct as long as the active texture unit and sampler uniform agree.

## 7.4 Why a quad can show an entire 3D scene

The FBO texture is a raster image of the scene. When it is mapped onto a quad, the GPU is no longer drawing the original 3D geometry; it is drawing a textured rectangle containing the image of that geometry.

This is useful for:

- picture-in-picture views;
- minimaps;
- portal surfaces;
- security-camera views;
- screen-space post-processing;
- mirror-like surfaces;
- applying a rendered image to another mesh.

---

# 8. Orthographic projection and display-plane aspect ratio

A display plane used as a screen overlay or mirror surface often does not need perspective distortion. The lecture uses an orthographic projection for the plane.

Let the screen width be \(W\), height be \(H\), and aspect ratio be:

\[
a=\frac{W}{H}
\]

For a landscape viewport (\(W>H\)):

\[
P=\operatorname{ortho}(-a,\;a,\;-1,\;1,\;n,\;f)
\]

For a portrait viewport (\(H\geq W\)):

\[
P=\operatorname{ortho}(-1,\;1,\;-\frac{1}{a},\;\frac{1}{a},\;n,\;f)
\]

Android's Matrix helper can construct this projection:

~~~java
float aspect = width / (float) height;

if (width > height) {
    Matrix.orthoM(
        projectionMatrix, 0,
        -aspect, aspect,
        -1f, 1f,
        -10f, 200f
    );
} else {
    Matrix.orthoM(
        projectionMatrix, 0,
        -1f, 1f,
        -1f / aspect, 1f / aspect,
        -10f, 200f
    );
}
~~~

This keeps the display plane's proportions consistent when the device rotates.

The model matrix can then scale the plane to the framebuffer image's own aspect ratio:

\[
a_\text{target}=\frac{W_\text{FBO}}{H_\text{FBO}}
\]

The lecture uses this ratio when scaling the display object before drawing it.

---

# 9. Removing a black background: alpha versus colour-key discard

The lecture's display shader contains a condition similar to:

~~~glsl
if (
    fragmentColor.r < 0.01 &&
    fragmentColor.g < 0.01 &&
    fragmentColor.b < 0.01
) {
    discard;
}
~~~

This removes fragments whose sampled RGB values are nearly black. It can be useful for a demonstration where the off-screen image has a black background and the goal is to display only bright pixels.

However, it has an important limitation: **real black pixels in the rendered scene are also discarded**. A black object, dark shadow or dark texture region can disappear.

## 9.1 Prefer alpha for general transparency

The sample clears the FBO to transparent black:

~~~java
GLES20.glClearColor(0f, 0f, 0f, 0f);
~~~

It then draws the scene with opaque fragments writing alpha one. The display shader preserves the sampled alpha:

~~~glsl
gl_FragColor = vec4(
    fragmentColor.rgb,
    fragmentColor.a
);
~~~

When compositing that texture, use:

~~~java
GLES20.glEnable(GLES20.GL_BLEND);
GLES20.glBlendFunc(
    GLES20.GL_SRC_ALPHA,
    GLES20.GL_ONE_MINUS_SRC_ALPHA
);
~~~

This way, an actual black object remains visible if its alpha is one, while untouched FBO pixels stay transparent because their alpha is zero.

## 9.2 When to use colour-key discard

Colour-key discard is suitable when reproducing the lecture's black-background example or when the input is deliberately designed around a specific key colour. It is not a general replacement for alpha compositing.

---

# 10. Mirror effect: flip the framebuffer texture vertically

To create a reflection underneath an object, the lecture reuses the same framebuffer display shader and changes the texture coordinates.

Normal texture coordinates:

~~~java
float[] normalUv = {
    0f, 0f,
    1f, 0f,
    1f, 1f,
    0f, 1f
};
~~~

Vertically flipped texture coordinates:

~~~java
float[] flippedUv = {
    0f, 1f,
    1f, 1f,
    1f, 0f,
    0f, 0f
};
~~~

The top and bottom V values are swapped. The output image is therefore shown upside down.

The four UV pairs still correspond to the same four plane vertices. The change is only the sampled row in the texture.

## 10.1 Render the scene into the reflection framebuffer

The lecture uses the same object geometry and applies a scale/rotation transform before drawing it to the FBO. This creates the image that will later be displayed as the reflection.

A clean pass order is:

1. bind the reflection FBO;
2. set its viewport;
3. clear colour and depth;
4. draw the scene using the chosen reflection camera/model transform;
5. unbind the FBO;
6. restore the window viewport;
7. draw the original scene to the screen;
8. draw the vertically flipped FBO texture on the mirror plane.

The captured texture is sampled only after the FBO is no longer bound for drawing. Do not sample a texture while it is simultaneously attached to the active draw framebuffer; that creates a framebuffer feedback loop and the result is undefined.

## 10.2 Place the reflection plane

The lecture positions the display plane underneath the original object. Its example rotates the plane around the X axis by approximately 65 degrees and offsets it slightly along Y. In the later reflection example, it translates the plane down by one unit.

Those exact values depend on the scale and coordinate system of the scene. Treat them as starting points, not universal constants.

The plane's transform is:

\[
M_\text{plane}=T_\text{offset}R_x(\alpha)S
\]

where the order must match the matrix convention used in your renderer. In Android's Matrix helpers, the sequence of operations affects the final transform.

## 10.3 Dim the reflection

The lecture adds a brightness parameter to the display shader. The reflected colour is scaled by a factor such as:

\[
C_\text{reflection}=0.8C_\text{captured}
\]

A brightness factor below one makes the reflection less intense than the original.

A production shader can expose RGB tint/brightness independently rather than using one scalar, allowing the reflection to be slightly tinted.

## 10.4 What this mirror approximation does and does not simulate

Flipping a rendered texture creates a convincing screen-space reflection for a simple scene. It does not calculate physically correct reflection rays.

The method does not automatically reproduce:

- view-dependent parallax;
- Fresnel reflectance;
- roughness or blurred reflections;
- correct clipping against an arbitrary mirror plane;
- reflections of objects that were not included in the off-screen pass.

For a more realistic planar mirror, reflect the camera/view transform across the mirror plane and clip the reflected scene to the correct side of the plane. The lecture's texture-flip technique is an accessible introduction to the render-to-texture workflow.

---

# 11. Fading reflection with an exponential function

The final lecture segment makes the reflection fade away gradually. Instead of applying one constant brightness to the whole captured image, the fragment shader calculates a brightness value based on the fragment's vertical position.

The screenshots show these two equations.

First calculate a normalised vertical position:

\[
y_\text{pos}=
\frac{\text{gl\_FragCoord.y}}{u_\text{height}}
+u_\text{factor}
\]

Then compute the dimming factor:

\[
d=
\max\left(0,\;1-2e^{-6y_\text{pos}^{2}}\right)
\]

The output RGB is multiplied by this value:

\[
C_\text{out.rgb}=C_\text{texture.rgb}\cdot d
\]

The output alpha remains the texture's alpha.

## 11.1 Why use exponential attenuation?

The exponential term changes quickly around the lower part of the reflection and approaches zero as the vertical position grows:

\[
e^{-6y^2}
\]

The expression \(1-2e^{-6y^2}\) can be negative near the bottom of the plane. The shader clamps negative values to zero, so the reflected image begins black/fully dim and becomes brighter as it approaches the top.

At \(y_\text{pos}=0\):

\[
d=\max(0,1-2)=0
\]

At \(y_\text{pos}=1\):

\[
d=1-2e^{-6}\approx0.995
\]

The reflection is therefore almost at full configured brightness near the top and strongly faded near the bottom.

## 11.2 The lecture's GLSL implementation

~~~glsl
uniform float uHeight;
uniform float uFactor;

void main() {
    float yPos =
        gl_FragCoord.y / uHeight + uFactor;

    float dimFactor =
        1.0 - 2.0 * exp(-6.0 * yPos * yPos);

    dimFactor = max(dimFactor, 0.0);

    vec4 texel = texture2D(
        uTextureSampler,
        vTextureCoordinate
    );

    gl_FragColor = vec4(
        texel.rgb * dimFactor,
        texel.a
    );
}
~~~

The screenshots show the parameters named \`uheight\` and \`ufactor\`, and an example offset around 0.3. The exact value should be tuned to the object position and FBO viewport.

## 11.3 Understand gl_FragCoord

\`gl_FragCoord\` is a built-in fragment-shader input containing the fragment's window-space coordinates. Its X and Y are in framebuffer/viewport pixel coordinates, with the conventional OpenGL origin at the lower-left.

The height uniform must correspond to the viewport whose fragments are being shaded. If the quad is drawn using a different viewport from the captured FBO dimensions, dividing by the FBO height will produce an incorrectly scaled gradient.

For a more layout-independent shader, the normalised interpolated texture coordinate \`vTextureCoordinate.y\` can be used instead. The sample keeps the \`gl_FragCoord\` version available to match the lecture.

## 11.4 What uFactor controls

The object may be positioned around the middle of the FBO, leaving a large empty region above it. If the fade begins at the FBO's bottom edge, the reflection may become too dark before reaching the visible reflected object.

Adding \`uFactor\` shifts the fade curve so the transition starts closer to the reflected object. Increase or decrease it while checking the object and the plane together.

---

# 12. Complete render-pass ordering

The key idea is that the scene is rendered more than once, with different targets and transforms.

## 12.1 Pass A: create the reflection texture

~~~java
reflectionTarget.bindForDrawing();

GLES20.glClearColor(0f, 0f, 0f, 0f);
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);

// Set reflection scene matrices and draw the original scene geometry.
drawScene(reflectionMvpMatrix, reflectionModelViewMatrix);

reflectionTarget.unbindToScreen(screenWidth, screenHeight);
~~~

## 12.2 Pass B: draw the ordinary scene

~~~java
GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
GLES20.glViewport(0, 0, screenWidth, screenHeight);

GLES20.glClearColor(0.03f, 0.04f, 0.06f, 1f);
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);

drawScene(originalMvpMatrix, originalModelViewMatrix);
~~~

## 12.3 Pass C: draw the reflection plane

~~~java
GLES20.glEnable(GLES20.GL_BLEND);
GLES20.glBlendFunc(
    GLES20.GL_SRC_ALPHA,
    GLES20.GL_ONE_MINUS_SRC_ALPHA
);

// Keep depth testing enabled, but avoid writing the translucent plane
// into the depth buffer.
GLES20.glDepthMask(false);

reflectionQuad.draw(
    textureId = reflectionTarget.colorTextureId,
    mvpMatrix = reflectionPlaneMvp,
    flipVertically = true,
    brightness = 0.8f,
    fadeEnabled = true,
    fadeHeight = screenHeight.toFloat(),
    fadeOffset = 0.3f
);

// Restore the expected state before the next pass/frame.
GLES20.glDepthMask(true);
GLES20.glDisable(GLES20.GL_BLEND);
~~~

The sample controller implements these operations as separate calls so the application's renderer can place the original scene and reflection plane in the correct order for its own scene graph.

## 12.4 Depth testing and blending

Blending and depth testing solve different problems:

- **Depth testing** determines whether a fragment is behind previously drawn geometry.
- **Blending** combines a source fragment's colour with the colour already in the framebuffer.
- **Depth writes** decide whether the current fragment updates the depth attachment.

For a translucent reflection plane, a useful starting point is to keep depth testing enabled but disable depth writes while drawing the plane. Restore the depth-write mask afterwards.

If the reflection should appear behind the original object, its plane placement and depth comparison must also be correct. Disabling depth testing globally is not a general solution because it can make hidden parts of the reflection appear through foreground geometry.

---

# 13. FBO lifecycle, resizing and memory

Framebuffer attachments are allocated GPU resources. They should be managed in the renderer, not recreated on every frame.

## 13.1 Allocate or resize in onSurfaceChanged

When the GLSurfaceView surface size changes:

1. update the default window viewport;
2. choose the off-screen target size;
3. allocate/reallocate the colour texture;
4. allocate/reallocate the depth renderbuffer;
5. attach both objects again;
6. check completeness;
7. rebuild projection matrices for the new aspect ratio.

A half-resolution target can reduce fill rate and memory usage for a reflection that does not need to be as sharp as the main scene. For example:

\[
W_\text{FBO}=\frac{W_\text{screen}}{2},
\qquad
H_\text{FBO}=\frac{H_\text{screen}}{2}
\]

The display quad will scale the captured image. Keep the target aspect ratio consistent with the intended reflected view.

## 13.2 Memory estimate

An RGBA8 texture uses approximately four bytes per pixel. A depth16 renderbuffer uses approximately two bytes per pixel.

A basic target therefore uses approximately:

\[
M \approx W\cdot H\cdot(4+2)
\]

For a 1080 × 2400 render target:

\[
M\approx1080\cdot2400\cdot6
=15{,}552{,}000\text{ bytes}
\]

That is about 14.8 MiB before driver allocation overhead, alignment, additional buffers or multisampling.

A half-width and half-height target uses about one quarter of the pixels and therefore about one quarter of this storage.

## 13.3 EGL context loss

OpenGL object names are tied to the current EGL context. When Android recreates the context, framebuffer, texture, renderbuffer, shader and buffer IDs from the previous context are no longer valid.

Recreate all GPU objects from \`onSurfaceCreated\`. Do not assume a previously generated integer ID remains valid after context loss.

## 13.4 Delete resources

When the renderer is permanently disposed, delete:

~~~java
GLES20.glDeleteFramebuffers(1, framebufferIds, 0);
GLES20.glDeleteRenderbuffers(1, renderbufferIds, 0);
GLES20.glDeleteTextures(1, textureIds, 0);
~~~

The sample's \`release()\` method performs cleanup on the GL thread.

---

# 14. GLES20 versus the lecture's GLES32 code

The uploaded screenshots use calls such as \`GLES32.glGenFramebuffers\`, \`GL_DRAW_FRAMEBUFFER\` and \`GL_DEPTH_COMPONENT24\`. That code assumes a higher OpenGL ES context than the simple ES 2.0 renderer used in the previous sample.

The new sample intentionally stays on GLES20 for portability:

| Lecture screenshot | GLES20 sample |
|---|---|
| \`GLES32\` binding | \`GLES20\` binding |
| \`GL_DRAW_FRAMEBUFFER\` | \`GL_FRAMEBUFFER\` |
| 24-bit depth storage | \`GL_DEPTH_COMPONENT16\` |
| Potential separate draw/read framebuffer targets | One \`GL_FRAMEBUFFER\` target |
| GLES 3.2 context must be requested and checked | GLES 2.0 context explicitly requested |

Do not combine a GLES20 context request with GLES32-only entry points and formats. If you want to reproduce the exact 24-bit depth path, request an ES 3.x context before creating the surface, verify the device supports it, and use the matching GLES30/GLES32 APIs.

The FBO concepts are the same: allocate attachments, attach them, check completeness, bind to draw, unbind before sampling.

---

# 15. Audit of the uploaded lecture screenshots

The uploaded ZIP contains 24 PNG screenshots. They document the following parts of the course:

| Screenshot group | Visible topic |
|---|---|
| Opening diagrams | Vertex processing, rasterisation, fragment processing, framebuffer and screen |
| Attachment diagram | Colour texture/renderbuffer and depth renderbuffer attached to an FBO |
| FBO creation code | Generate framebuffer, colour texture, depth renderbuffer, attach and check completeness |
| Texture initialisation code | Activate/bind texture, filtering, clamp-to-edge and empty image allocation |
| Renderer code | Bind off-screen target, set viewport, draw, unbind |
| FrameBufferDisplay class | Quad vertices, indices and UV coordinates |
| Display shader | MVP transformation, UV forwarding, texture sampling and optional black discard |
| Orthographic projection code | Aspect-ratio-aware projection and display-plane scaling |
| Mirror screenshot/code | Vertical UV inversion and reflection-plane transform |
| Dimming code | Brightness uniform and reflected texture intensity |
| Fading diagram/code | gl_FragCoord normalisation and exponential fade |

The archive contains source-code screenshots, not editable Java/Kotlin files. The sample implementation below is therefore deliberately rewritten and documented as a GLES20-compatible reference.

---

# 16. Sample-code map

~~~text
sample-code/
├── README.md
├── FramebufferTarget.kt
├── FramebufferTextureQuad.kt
├── FramebufferEffectsPipeline.kt
├── ReflectionFadeMath.kt
└── ReflectionFadeMathTest.kt
~~~

The files form a reusable render-to-texture building block. The application still supplies its own 3D scene draw calls and mirror-plane model/view/projection matrices.

See [sample-code/README.md](sample-code/README.md) for the integration sequence and thread ownership rules.

---

# 17. Debugging checklist

| Symptom | Likely cause | What to inspect |
|---|---|---|
| FBO is always black | Scene is still drawn to framebuffer 0 | Confirm the FBO is bound before drawing |
| FBO texture is blank | No colour attachment or no scene draw call | Check attachment ID and draw path |
| FBO incomplete | Missing attachment or unsupported format | Check dimensions, formats and status code |
| Scene is stretched | Wrong FBO viewport or aspect ratio | Set viewport to FBO dimensions during capture |
| Only part of the FBO is updated | Viewport is still screen-sized | Call glViewport after binding the target |
| Old image trails remain | FBO colour/depth not cleared | Clear both buffers every capture pass |
| Objects overlap incorrectly | No depth attachment or depth test disabled | Attach depth and enable GL_DEPTH_TEST |
| Display plane is black | Sampler is using wrong unit or texture ID | Match glActiveTexture and glUniform1i |
| Display plane is upside down | UV V-coordinate convention differs | Swap V coordinates only for the reflection |
| Mirror is too bright | Brightness multiplier too high | Tune the reflection RGB multiplier |
| Reflection disappears completely | Fade starts too low or offset is wrong | Plot dimFactor and adjust uFactor |
| Gradient is scaled incorrectly | gl_FragCoord uses another viewport height | Match uHeight to the display-pass viewport |
| Black details disappear | RGB colour-key discard is enabled | Use alpha transparency instead |
| Transparent plane blocks later objects | Depth writes are still enabled | Disable depth writes for the blended pass and restore them afterwards |
| FBO texture samples unpredictably | Texture is sampled while attached to the active draw FBO | Unbind the FBO before sampling its colour texture |
| Texture has edge artefacts | Wrap mode repeats or mipmaps are incomplete | Use CLAMP_TO_EDGE and a non-mipmap filter |
| FBO fails after rotation | Target resources still use old dimensions | Reallocate attachments in onSurfaceChanged |
| Works once, then fails after backgrounding | EGL context was recreated | Rebuild every GL object in onSurfaceCreated |
| App crashes on lower-end devices | Render target exceeds texture-size or memory limits | Query GL_MAX_TEXTURE_SIZE and consider half-resolution targets |

---

# 18. Exercises

1. Create a framebuffer with a colour texture and depth renderbuffer. Print the framebuffer status.
2. Deliberately omit the depth attachment. Compare the result and the status.
3. Change the colour texture from GL_NEAREST to GL_LINEAR and compare a magnified display plane.
4. Change the FBO dimensions to half of the screen width and height. Compare visual quality and memory use.
5. Render the world sphere from Module 15 into the FBO instead of the default framebuffer.
6. Display that captured image on a 2D plane.
7. Map the captured texture onto another 3D sphere or another mesh.
8. Change the texture unit from zero to one. Update the sampler uniform and confirm that both values match.
9. Replace the black-background discard with alpha-based transparency.
10. Flip the V texture coordinates and explain why the image becomes a reflection.
11. Change the reflected brightness from 1.0 to 0.8 and 0.5.
12. Plot the exponential dimming function for several values of uFactor.
13. Change the exponential coefficient from 6 to 3 and then to 10. Compare the fade curve.
14. Resize the surface and verify that the FBO is recreated at the intended dimensions.
15. Pause/resume the app and verify that context recreation does not leave stale framebuffer IDs.
16. Add a second FBO to capture a minimap or alternate camera view.
17. Implement a camera reflected about a plane rather than only flipping the captured image.
18. Compare the GLES20 16-bit-depth path with an ES3 24-bit-depth configuration on a device that supports it.

---

# 19. Key takeaways

- The framebuffer is the render destination at the end of the graphics pipeline.
- An application-created FBO enables rendering to an off-screen image.
- The FBO object does not store pixels; its attachments do.
- The colour attachment is a texture when a later shader pass needs to sample the result.
- A depth renderbuffer is sufficient when depth is needed only during the off-screen scene pass.
- Always check \`glCheckFramebufferStatus\` after attachment setup.
- Binding the FBO does not change the viewport; update it explicitly.
- Clear the colour and depth attachments before drawing each captured frame.
- Unbind the FBO before sampling its texture.
- A display quad needs positions, indices, UV coordinates and a sampler shader.
- The lecture's black-pixel discard is a colour-key trick; alpha is the general solution for transparency.
- A mirror image can be approximated by reversing the V texture coordinates and dimming the displayed result.
- The fading reflection uses a normalised vertical position and an exponential attenuation curve.
- Keep depth testing enabled where geometry occlusion matters; manage depth writes separately for translucent planes.
- Recreate FBO resources when the surface or EGL context changes.
- Use a lower-resolution render target when full-resolution reflection is not necessary.

The mental model is:

\[
\text{3D scene}
\rightarrow
\text{FBO attachments}
\rightarrow
\text{colour texture}
\rightarrow
\text{texture display pass}
\rightarrow
\text{screen / mirror / post-process}
\]

## Official API references

- [glFramebufferTexture2D — attach a texture image](https://docs.gl/es2/glFramebufferTexture2D)
- [glFramebufferRenderbuffer — attach renderbuffer storage](https://docs.gl/es2/glFramebufferRenderbuffer)
- [glCheckFramebufferStatus — check framebuffer completeness](https://docs.gl/es2/glCheckFramebufferStatus)
- [glGenFramebuffers — create framebuffer objects](https://docs.gl/es2/glGenFramebuffers)
- [Khronos OpenGL ES 2.0 reference material](https://registry.khronos.org/OpenGL/index_es.php)
- [Khronos fragment-shader built-in variables — gl_FragCoord](https://wikis.khronos.org/opengl/Fragment_Shader)

## Related modules

- [17 — Binocular Vision and Off-axis Stereo Rendering](../17-opengl-es-binocular-vision-off-axis-stereo/README.md)

- [12 — Texture Mapping, Multiple Objects, Transparency and Interactive Zoom](../12-opengl-es-texture-mapping-multi-object-transparency/README.md)
- [14 — Multiple 3D Objects, Face Culling and Alpha Blending](../14-opengl-es-multi-object-culling-alpha-blending/README.md)
- [15 — Interactive Virtual Globe: Touch, Pinch Zoom and Android Sensors](../15-opengl-es-virtual-globe-touch-and-sensors/README.md)
