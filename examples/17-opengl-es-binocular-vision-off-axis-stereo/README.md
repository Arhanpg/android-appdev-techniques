# 17. Course 3, Module 7 — Binocular Vision and Off-axis Stereo Rendering

This module builds directly on the framebuffer and render-to-texture techniques from [Module 16](../16-opengl-es-framebuffers-mirrors-fading-reflections/README.md). Instead of capturing one scene into one framebuffer, the renderer draws the same 3D scene twice: once from the left-eye viewpoint and once from the right-eye viewpoint.

Each eye gets its own view matrix and projection matrix. The two images are then displayed side by side. A VR viewer's lenses separate the left and right images so each eye sees its corresponding view. The small horizontal difference between the images is binocular disparity, one of the visual cues used by humans to perceive depth.

This lesson is based on the supplied lecture transcript, screenshots, the original Java/GLES32 VirtualReality-StereoView-AS project, and the Kotlin/GLES20 binocular implementation in Test2(6).zip.

> **Sample code:** [OffAxisStereoProjection.kt](sample-code/OffAxisStereoProjection.kt) · [StereoFramebufferPair.kt](sample-code/StereoFramebufferPair.kt) · [Math tests](sample-code/OffAxisStereoProjectionTest.kt) · [Sample integration notes](sample-code/README.md)

> **Visual guides:** [Depth cues](assets/depth-cues.svg) · [Binocular disparity](assets/binocular-disparity.svg) · [Off-axis frustum geometry](assets/off-axis-frustum.svg) · [Two-FBO render pipeline](assets/stereo-framebuffer-pipeline.svg)

---

# 1. Learning outcomes

By the end of this module, you should be able to:

1. Explain why a 3D scene rendered on a normal Android screen is still a 2D image.
2. Identify the visual cues that help humans infer depth.
3. Explain binocular vision, binocular disparity and intraocular/inter-pupillary distance.
4. Explain how left-eye and right-eye images differ.
5. Compare simple horizontal view offset, toe-in stereo and off-axis stereo.
6. Explain why parallel cameras with asymmetric frustums are preferred for planar stereo projection.
7. Calculate the frustum shift from IOD, near-plane distance and screen/convergence distance.
8. Calculate separate left and right frustum bounds.
9. Build per-eye view matrices and projection matrices.
10. Render the same 3D scene into two independent framebuffer objects.
11. Composite the two framebuffer textures into left and right screen regions.
12. Understand how eye separation, convergence distance, field of view and viewport aspect ratio affect disparity.
13. Audit the legacy Java/GLES32 implementation and the newer Kotlin/GLES20 implementation.
14. Test stereo projection mathematics without needing a GPU.
15. Identify framebuffer, shader, viewport, context-loss and stereo-comfort problems.

---

# 2. Why a 3D object can look flat on a 2D screen

A 3D object has width, height and depth. A conventional phone display has only width and height. The graphics pipeline projects 3D geometry onto a 2D image plane before the display presents it.

The GPU can calculate perspective, depth testing, lighting and shadows, but the final screen image is still a two-dimensional arrangement of pixels.

To make the projected image look three-dimensional, applications use visual depth cues. Stereo vision adds another cue by providing a different image to each eye.

## 2.1 Perspective

Objects that are farther away generally appear smaller than equal-sized objects that are nearer.

Perspective is created by the projection transformation and the perspective divide. For a point in camera space, its projected size depends on its depth.

The effect helps the brain estimate relative distance even when only one image is available.

## 2.2 Occlusion

A nearer opaque object can cover part of a farther object. The covered region provides evidence that the first object is in front.

In OpenGL ES, the depth buffer is normally used to make this happen correctly. Fragments that fail the depth test do not overwrite the nearer surface.

## 2.3 Detail

Nearby objects usually show more visible surface detail. Small texture features and edges can be distinguished more easily when the object occupies more pixels.

Texture filtering and mipmapping help render these details without excessive aliasing.

## 2.4 Shading

Lighting changes the brightness and colour across a surface. A flat 2D image with suitable shading can therefore suggest a curved or angled 3D surface.

The earlier lighting modules introduced ambient, diffuse and specular contributions.

## 2.5 Shadow

A cast shadow provides information about the relationship between an object, a light source and a receiving surface. Shadow size and direction can help infer depth and shape, although the result depends on the light geometry and the scene.

## 2.6 Motion and motion parallax

When the viewer moves, nearby objects usually move across the image more quickly than faraway objects. This relative motion is called motion parallax.

An Android application can create motion-related effects using touch, camera tracking or the motion sensors introduced in Module 15. The key is to update the view consistently with the viewer's movement.

## 2.7 Binocular disparity

The left eye and right eye occupy different physical positions. Each eye therefore sees a slightly different projection of the same scene.

The brain compares these two images. The difference in apparent horizontal position is binocular disparity.

The lecture's first diagram summarises these visual cues. See [Depth cues](assets/depth-cues.svg).

---

# 3. Binocular vision and disparity

## 3.1 Left eye and right eye do not see identical images

Consider an object in front of the viewer. The left eye views it from a position slightly to the left, while the right eye views it from a position slightly to the right.

The two rays from the eyes to the object have different directions. Consequently, the object's projected location differs between the two retinal images.

A stereo renderer reproduces this by rendering two camera views:

\[
I_L=\operatorname{Render}(Scene,Camera_L)
\]

\[
I_R=\operatorname{Render}(Scene,Camera_R)
\]

The result is a pair of images:

\[
StereoFrame=(I_L,I_R)
\]

A VR viewer or other stereo display ensures that the left eye receives the left image and the right eye receives the right image.

## 3.2 Intraocular distance (IOD) and inter-pupillary distance (IPD)

The course calls the distance between the eyes **intraocular distance (IOD)**. In practical VR hardware and user settings, the term **inter-pupillary distance (IPD)** is commonly used for the distance between the pupils.

For this module, IOD is the variable used in the lecture equations.

The lecture mentions approximately 6.3 cm as a typical adult eye separation. This is only an illustrative value: users differ, and an actual headset should use its supported physical adjustment or calibrated IPD where available.

**Do not blindly enter 0.063 into a renderer whose world coordinates are arbitrary units.** The IOD must be expressed in the same coordinate scale as the virtual scene, or converted through a known world-to-metres mapping.

The uploaded examples use values such as:

- Java lecture project: IOD = 0.8 world units.
- Kotlin implementation: iod = 0.5f world units.

These are scene parameters, not measurements in metres.

## 3.3 What is disparity?

Let xL be the horizontal image position of a point in the left-eye view and xR the corresponding position in the right-eye view.

A simple signed disparity is:

\[
d=x_L-x_R
\]

The sign and magnitude tell us how the point is positioned relative to the display's convergence plane. In a standard parallel-camera off-axis setup:

- points on the convergence plane have approximately zero disparity;
- points closer than the convergence plane have one disparity sign;
- points farther than the convergence plane have the opposite sign.

The exact sign convention depends on whether image X coordinates increase left-to-right and on how the two eyes are labelled. The important property is that the left and right projections move in opposite directions around the chosen zero-parallax plane.

See [Binocular disparity](assets/binocular-disparity.svg).

---

# 4. Three approaches to stereo rendering

The lecture introduces three approaches. They may all produce two images, but they do not have the same geometric quality.

## 4.1 Method A — simple horizontal offset

The simplest technique creates two views and shifts one relative to the other.

For example:

- shift the left-eye image slightly left;
- shift the right-eye image slightly right.

This can create a visible disparity effect, but it is not a complete stereo camera model. It can crop different parts of the scene, create incorrect correspondences and produce inconsistent depth across the image.

The technique is useful as a basic demonstration but should not be mistaken for geometrically correct stereo projection.

## 4.2 Method B — toe-in cameras

In the toe-in approach, the two cameras are moved to the left and right and then rotated inward so that their forward directions meet at a common focus point.

The cameras are aimed toward a shared convergence point.

This sounds intuitive, but the two image planes are no longer parallel. The resulting projections can introduce vertical parallax, especially away from the central point. Corresponding features may not have the same vertical image coordinate.

The user may experience discomfort when viewing the images for extended periods.

Toe-in is useful to understand as a comparison, but it is generally not the preferred construction for a conventional planar stereo display.

## 4.3 Method C — off-axis parallel cameras

The off-axis method uses two cameras whose viewing directions are parallel. The cameras are translated horizontally, and the projection frustums are shifted in opposite directions.

The projection matrices are therefore not identical. They are asymmetric.

This arrangement allows both eyes to view the same convergence plane without rotating the cameras inward. It avoids the vertical keystone mismatch caused by toe-in cameras in the ideal planar setup.

The lecture identifies this as the preferred approach. It is the method implemented by the reusable projection helper in this module.

### Comparison

| Method | Eye positions | Camera directions | Projection frustums | Main limitation |
|---|---|---|---|---|
| Simple offset | Shifted | Often unchanged or reused | Same or reused | Not a complete stereo projection; can crop or misalign |
| Toe-in | Shifted | Rotated toward a focus point | Often symmetric | Can introduce vertical parallax |
| Off-axis | Shifted | Parallel | Shifted asymmetrically | Requires correct eye-specific frustum calculations |

---

# 5. Geometry and sign conventions for off-axis projection

Stereo equations are easy to misapply when the coordinate conventions are unclear. This module uses the following convention:

- Camera forward direction is along negative Z.
- The left eye is at x = -IOD/2.
- The right eye is at x = +IOD/2.
- The near clipping distance n is positive.
- The far clipping distance f is positive and greater than n.
- The convergence/screen plane is at z = -C, where C is its distance from the camera.
- Both cameras remain parallel and look along negative Z.
- The eye-specific viewport is the width and height of one eye's framebuffer, not the full side-by-side display width.

The lecture uses the variable screenZ, which is negative under this convention. Therefore:

\[
C=|screenZ|
\]

The lecture's formula can be written in either of these equivalent forms:

\[
frustumShift=-\frac{IOD}{2}\frac{nearZ}{screenZ}
\]

or, since screenZ is negative:

\[
frustumShift=\frac{IOD}{2}\frac{n}{C}
\]

The shift is positive for a positive IOD.

## 5.1 Screen aspect ratio

The aspect ratio for each eye is:

\[
aspect=\frac{eyeViewportWidth}{eyeViewportHeight}
\]

For a side-by-side display, the width of one eye viewport is normally approximately half the full surface width.

For example, if the total screen is 2400 × 1080 pixels:

\[
eyeWidth=1200
\]

\[
aspect=\frac{1200}{1080}\approx1.1111
\]

Do not use the full screen width when building a projection for an eye framebuffer that is only half as wide. That would produce the wrong field of view.

## 5.2 Calculate the frustum's vertical and horizontal half-size

The lecture examples use a near plane at one unit and a top/bottom range of +1 and -1, which corresponds to a 90-degree vertical field of view.

A more general renderer can accept a vertical field of view theta:

\[
halfHeight=n\tan\left(\frac{\theta}{2}\right)
\]

\[
halfWidth=halfHeight\cdot aspect
\]

For a 90-degree vertical FOV and n=1:

\[
halfHeight=1
\]

and therefore:

\[
halfWidth=aspect
\]

This recovers the lecture's use of aspect as the horizontal half-width when top=1 and bottom=-1.

## 5.3 Calculate the frustum shift

The horizontal shift is:

\[
\boxed{
s=\frac{IOD}{2}\frac{n}{C}
}
\]

or in terms of the negative screen coordinate:

\[
\boxed{
s=-\frac{IOD}{2}\frac{n}{screenZ}
}
\]

Interpretation:

- Increasing IOD increases the shift.
- Increasing near-plane distance increases the shift.
- Moving the convergence plane farther away decreases the shift.
- Moving the convergence plane closer increases the shift.

The shift must be calculated for the same coordinate units and eye separation used by the scene.

---

# 6. Deriving the left-eye and right-eye frustums

Let:

\[
h=halfHeight,\quad w=halfWidth,\quad s=frustumShift
\]

The left and right eyes use the same top and bottom boundaries:

\[
top=+h,\qquad bottom=-h
\]

Their horizontal boundaries differ.

## 6.1 Left-eye frustum

The left eye is located at:

\[
E_L=\left(-\frac{IOD}{2},0,0\right)
\]

Its frustum bounds are:

\[
\boxed{left_L=s-w}
\]

\[
\boxed{right_L=s+w}
\]

\[
bottom_L=-h,\qquad top_L=+h
\]

The frustum centre is shifted to the right by s.

For the lecture's 90-degree vertical FOV case:

\[
left_L=s-aspect
\]

\[
right_L=s+aspect
\]

This matches the code in the uploaded Java StereoView.java source.

## 6.2 Right-eye frustum

The right eye is located at:

\[
E_R=\left(+\frac{IOD}{2},0,0\right)
\]

Its frustum bounds are:

\[
\boxed{left_R=-w-s}
\]

\[
\boxed{right_R=w-s}
\]

\[
bottom_R=-h,\qquad top_R=+h
\]

The frustum centre is shifted left by s.

For the lecture's 90-degree vertical FOV case:

\[
left_R=-aspect-s
\]

\[
right_R=aspect-s
\]

This also matches the uploaded Java source.

## 6.3 Android Matrix.frustumM

The Java/Kotlin Android API accepts the six frustum boundaries and the near/far distances:

~~~java
Matrix.frustumM(
    projectionMatrix,
    0,
    left,
    right,
    bottom,
    top,
    nearZ,
    farZ
);
~~~

Construct a separate projection matrix for each eye. Do not calculate one symmetric projection and reuse it for both views.

The full geometry is shown in [Off-axis frustum geometry](assets/off-axis-frustum.svg).

---

# 7. Why off-axis projection places the convergence plane at zero disparity

The key property of the off-axis construction is that a point on the convergence plane, centred at x=0, should project to the centre of both eye images.

For the left eye:

- camera X position is -IOD/2;
- the centred world point appears at eye-space X +IOD/2;
- the left frustum centre is +s.

For the right eye:

- camera X position is +IOD/2;
- the centred world point appears at eye-space X -IOD/2;
- the right frustum centre is -s.

For a point at depth C, the horizontal projection terms cancel when:

\[
s=\frac{IOD}{2}\frac{n}{C}
\]

Thus:

\[
x_{L,\mathrm{ndc}}\approx0
\]

\[
x_{R,\mathrm{ndc}}\approx0
\]

The two images agree on the chosen convergence plane. Points in front of or behind that plane produce non-zero disparity.

This is a useful unit-test property. The new Kotlin math tests verify it numerically instead of only checking the value of the frustum shift.

---

# 8. Constructing the eye view matrices

The projection matrix defines the frustum. The view matrix defines the eye's location and orientation.

For parallel-camera off-axis stereo, keep both eye directions parallel.

A simple construction is:

~~~java
float halfIOD = iod / 2.0f;

float leftEyeX = -halfIOD;
float rightEyeX = halfIOD;

Matrix.setLookAtM(
    leftViewMatrix,
    0,
    leftEyeX, 0.0f, eyeZ,
    leftEyeX, 0.0f, eyeZ - 1.0f,
    0.0f, 1.0f, 0.0f
);

Matrix.setLookAtM(
    rightViewMatrix,
    0,
    rightEyeX, 0.0f, eyeZ,
    rightEyeX, 0.0f, eyeZ - 1.0f,
    0.0f, 1.0f, 0.0f
);
~~~

The eye positions differ in X, but each camera looks straight down negative Z. The two view directions remain parallel.

## 8.1 How this relates to the lecture screenshot

The uploaded Java screenshot uses:

~~~java
Matrix.setLookAtM(
    mFrame_ViewMatrix, 0,
    -IOD / 2.0f, 0, 0.1f,
    0f, 0f, screenZ,
    0f, 1f, 0f
);
~~~

The right-eye code similarly places the eye at +IOD/2 and targets the centre of the screen plane.

Because the target X coordinate is zero for both eyes, this aims each view inward. Geometrically, that introduces a toe-in component. The lecture's asymmetric frustum is also applied, so this combines two techniques.

For a clean off-axis implementation, keep the target X coordinate equal to the eye X coordinate, as in the parallel-camera example above. If reproducing the lecture project exactly for comparison, preserve its target point and inspect vertical correspondence rather than silently assuming the views are perfectly parallel.

This distinction is important: the theoretical off-axis method and a sample implementation that slightly toes in the cameras are not identical.

---

# 9. Model matrix: share the same object transform between eyes

The 3D scene should represent the same moment in time for both eyes.

Calculate the object's model matrix once per frame:

~~~java
Matrix.setIdentityM(modelMatrix, 0);

Matrix.translateM(
    modelMatrix, 0,
    objectX, objectY, objectZ
);

Matrix.rotateM(
    modelMatrix, 0,
    rotateY, 0.0f, 1.0f, 0.0f
);

Matrix.rotateM(
    modelMatrix, 0,
    rotateX, 1.0f, 0.0f, 0.0f
);
~~~

Then calculate two model-view-projection matrices:

\[
MVP_L=P_LV_LM
\]

\[
MVP_R=P_RV_RM
\]

In Android's Matrix.multiplyMM calls:

~~~java
Matrix.multiplyMM(leftMV, 0, leftView, 0, model, 0);
Matrix.multiplyMM(leftMVP, 0, leftProjection, 0, leftMV, 0);

Matrix.multiplyMM(rightMV, 0, rightView, 0, model, 0);
Matrix.multiplyMM(rightMVP, 0, rightProjection, 0, rightMV, 0);
~~~

Only the eye-specific view and projection matrices differ. The model matrix is shared.

## 9.1 Do we also need to translate the model by half the IOD?

The Java lecture source has a modeltranslation value that is positive for the left eye and negative for the right eye. It applies this to the model matrix in addition to shifting the camera and frustum.

That is an additional per-eye model offset. It is not required by the standard parallel-camera off-axis construction described above. If it is combined with shifted eye positions and the matching asymmetric frustums without a separate geometric reason, the stereo separation can be counted twice.

For a clean implementation:

- translate the cameras by ±IOD/2;
- shift the two frustums according to the convergence distance;
- use the same world-space model matrix for both eyes.

Only introduce an additional model translation when the intended scene or convergence setup explicitly requires it, and then re-derive the zero-parallax condition.

---

# 10. Two framebuffer objects: one for each eye

Module 16 introduced a framebuffer with a colour texture and depth renderbuffer. Stereo rendering uses the same mechanism twice.

Create two independent targets:

- leftFramebuffer with leftColorTexture and leftDepthBuffer;
- rightFramebuffer with rightColorTexture and rightDepthBuffer.

Both targets have dimensions corresponding to one eye's output.

For a surface width W and height H:

\[
W_L=\left\lfloor\frac{W}{2}\right\rfloor
\]

\[
W_R=W-W_L
\]

\[
H_L=H_R=H
\]

When the width is even, left and right targets have identical sizes. When it is odd, the right viewport can take the extra pixel.

The two FBOs must be independent because each eye has different rendered colour and depth values.

## 10.1 Create and validate each target

The sequence from Module 16 is repeated per eye:

1. Generate the framebuffer.
2. Generate a 2D RGBA texture.
3. Allocate texture storage at the eye viewport dimensions.
4. Set minification and magnification filters.
5. Set both wrap modes to GL_CLAMP_TO_EDGE.
6. Generate a depth renderbuffer.
7. Allocate depth storage.
8. Bind the framebuffer.
9. Attach the colour texture to GL_COLOR_ATTACHMENT0.
10. Attach the depth renderbuffer to GL_DEPTH_ATTACHMENT.
11. Call glCheckFramebufferStatus.
12. Restore bindings.

The sample StereoFramebufferPair.kt reuses FramebufferTarget.kt from Module 16 to avoid duplicating this resource-management code.

## 10.2 Why use two depth attachments?

The left and right eyes see the same geometry from different positions. The depth ordering of overlapping fragments is evaluated from each eye's camera.

Therefore each eye needs its own depth attachment. The left-eye depth buffer cannot be reused as the right-eye depth buffer.

## 10.3 Clear both buffers per eye

Before each eye render:

~~~java
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);
~~~

Do not reuse stale depth values from the previous frame.

See [Two-FBO render pipeline](assets/stereo-framebuffer-pipeline.svg).

---

# 11. Full stereo render sequence

A complete stereo frame can be understood as five stages.

## Stage 1 — read the current render parameters

At the beginning of a frame, snapshot the parameters that can change from UI controls:

- IOD;
- X, Y and Z rotation;
- object scale;
- convergence distance;
- field of view.

Use the same snapshot for both eyes. Otherwise a UI update between the left and right render passes could produce two images representing different object poses or different IOD values.

## Stage 2 — calculate per-eye camera matrices

Build:

- left frustum and projection;
- right frustum and projection;
- left view matrix;
- right view matrix;
- one shared model matrix.

Then calculate leftMVP and rightMVP.

## Stage 3 — render the left eye

~~~java
GLES20.glBindFramebuffer(
    GLES20.GL_FRAMEBUFFER,
    leftFramebufferId
);

GLES20.glViewport(
    0, 0,
    leftWidth,
    eyeHeight
);

GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);

characterS.draw(leftMvp);
characterA.draw(leftMvp);
~~~

The draw calls now write to the left-eye FBO, not to the screen.

## Stage 4 — render the right eye

~~~java
GLES20.glBindFramebuffer(
    GLES20.GL_FRAMEBUFFER,
    rightFramebufferId
);

GLES20.glViewport(
    0, 0,
    rightWidth,
    eyeHeight
);

GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);

characterS.draw(rightMvp);
characterA.draw(rightMvp);
~~~

The same geometry and model transform are used, but the right-eye MVP is different.

## Stage 5 — composite both textures on the screen

First return to the default framebuffer:

~~~java
GLES20.glBindFramebuffer(
    GLES20.GL_FRAMEBUFFER,
    0
);

GLES20.glViewport(
    0, 0,
    screenWidth,
    screenHeight
);

GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT |
    GLES20.GL_DEPTH_BUFFER_BIT
);
~~~

Then draw the left image into the left screen region:

~~~java
GLES20.glViewport(
    0, 0,
    leftWidth,
    screenHeight
);

drawTextureQuad(leftColorTextureId);
~~~

Finally draw the right image into the right screen region:

~~~java
GLES20.glViewport(
    leftWidth, 0,
    rightWidth,
    screenHeight
);

drawTextureQuad(rightColorTextureId);
~~~

The texture-display quad is the same kind of object introduced in Module 16. It needs a 2D position, UV coordinates, a sampler uniform and a shader program.

**A viewport changes the region in which subsequent drawing occurs; it does not automatically select a different framebuffer.** The FBO must be bound separately for the capture passes.

---

# 12. The texture-display shader

The two eye textures are already rendered images. The final display pass only needs to map each texture onto a quad.

## 12.1 Vertex shader

~~~glsl
attribute vec2 aPosition;
attribute vec2 aTexCoord;

varying vec2 vTexCoord;

void main() {
    gl_Position = vec4(aPosition, 0.0, 1.0);
    vTexCoord = aTexCoord;
}
~~~

## 12.2 Fragment shader

~~~glsl
precision mediump float;

uniform sampler2D uTexture;
varying vec2 vTexCoord;

void main() {
    gl_FragColor = texture2D(uTexture, vTexCoord);
}
~~~

## 12.3 Bind the correct sampler

For each screen region:

~~~java
GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
GLES20.glBindTexture(
    GLES20.GL_TEXTURE_2D,
    eyeColorTextureId
);
GLES20.glUniform1i(textureSamplerHandle, 0);
~~~

The sampler uniform receives the texture-unit index, not the texture object ID.

The left quad samples the left-eye texture. The right quad samples the right-eye texture.

---

# 13. Why the display projection is different from the eye projection

There are two separate projection jobs:

1. **Scene projection:** converts 3D scene geometry into the image for one eye. This uses the eye-specific asymmetric perspective frustum.
2. **Display projection:** draws a 2D quad that fills one screen region. This can use clip-space coordinates directly or an orthographic matrix.

The eye-specific perspective projection should not be reused to draw the final display quad. The display quad is simply presenting a texture.

The uploaded Java StereoView.java keeps these two projection paths separately:

- mProjectionMatrix is used when drawing the 3D scene into the eye framebuffer.
- mDisplayProjectionMatrix is used when drawing the framebuffer texture as a 2D surface.

That separation is conceptually correct.

---

# 14. Useful parameters and what they change

| Parameter | Meaning | Increasing it generally does this |
|---|---|---|
| IOD | Separation between the virtual eyes | Increases stereo disparity |
| nearZ | Near clipping distance | Increases frustum shift when other values stay fixed |
| farZ | Far clipping distance | Extends the visible depth range |
| screenZ / convergence distance | Zero-parallax plane location | Increasing its absolute distance reduces frustum shift |
| aspect | Eye viewport width / height | Widens the horizontal frustum |
| verticalFov | Vertical field of view | Widens both vertical and horizontal frustum extents |
| depthZ | Object placement along Z | Changes the object's disparity relative to convergence |
| scaleFactor | Scene/object scale | Changes apparent size, not the eye separation itself |
| rotX/Y/Z | Shared model rotations | Changes the object pose identically for both eyes |

## 14.1 IOD is not a zoom setting

Increasing IOD changes the separation between the eye viewpoints. It changes the stereo effect, not the camera's field of view.

An excessively large IOD can produce excessive disparity and make the views difficult to fuse.

## 14.2 Convergence distance changes the zero-parallax plane

The convergence distance determines which depth plane appears at the screen plane with approximately zero disparity.

Objects in front of this plane appear to protrude relative to the display. Objects behind it appear further away.

Choose the convergence plane intentionally and keep the scene depth range manageable.

## 14.3 Per-eye aspect ratio matters

Always calculate the eye aspect using the width and height of one eye's render target. Using the full display width for both eye frustums produces incorrect horizontal scaling.

---

# 15. How the Android renderer is structured

The course example follows the familiar Android OpenGL architecture:

- MainActivity hosts the view and user controls.
- MyView or a GLSurfaceView subclass owns the renderer.
- MyRenderer implements GLSurfaceView.Renderer.
- StereoView represents an eye's framebuffer, camera matrices and texture-display surface.

The Kotlin Test2(6).zip implementation uses:

- OpenGLBinocularSurfaceView;
- OpenGLBinocularRenderer;
- CharacterA3D;
- CharacterS3D;
- two FBO/texture/depth-buffer sets;
- a texture-display quad shader.

The MainActivity section also contains controls for IOD, Y-axis rotation, rotation speed, play, pause and reset.

The high-level flow is:

~~~text
MainActivity controls
        |
        v
OpenGLBinocularSurfaceView
        |
        v
OpenGLBinocularRenderer
        |
        +------ calculate left-eye matrices
        |               |
        |               v
        |        render scene to left FBO
        |
        +------ calculate right-eye matrices
        |               |
        |               v
        |        render scene to right FBO
        |
        v
bind default framebuffer
        |
        +------ draw left texture in left viewport
        |
        +------ draw right texture in right viewport
~~~

---

# 16. Source audit: original Java/GLES32 course project

The uploaded VirtualReality-StereoView-AS.zip is the original Java sample. The relevant source files are:

- app/src/main/java/com/bennyplo/virtualreality/StereoView.java
- app/src/main/java/com/bennyplo/virtualreality/MyRenderer.java
- app/src/main/java/com/bennyplo/virtualreality/CharacterA.java
- app/src/main/java/com/bennyplo/virtualreality/CharacterS.java
- app/src/main/java/com/bennyplo/virtualreality/MainActivity.java

## 16.1 What the source demonstrates correctly

- It uses two StereoView objects: one for the left eye and one for the right eye.
- Each eye has its own framebuffer, colour texture and depth renderbuffer.
- It calculates a separate projection matrix for each eye.
- It calculates a separate view matrix for each eye.
- It uses shared rotation input to render both views.
- It binds each eye's FBO, sets that eye's viewport, clears, draws and unbinds.
- It then draws each eye's framebuffer texture to its corresponding side of the screen.
- It provides a texture-display shader and a 2D plane.

## 16.2 Important implementation details

The Java sample sets:

~~~java
private float nearZ = 1f;
private float farZ = 8.0f;
private float screenZ = -10f;
private float IOD = 0.8f;

private float frustumshift =
    -(IOD / 2) * nearZ / screenZ;
~~~

Since screenZ is negative, frustumshift is positive.

The left projection uses:

~~~java
Matrix.frustumM(
    mProjectionMatrix, 0,
    frustumshift - aspect,
    frustumshift + aspect,
    -1, 1,
    nearZ, farZ
);
~~~

The right projection uses:

~~~java
Matrix.frustumM(
    mProjectionMatrix, 0,
    -aspect - frustumshift,
    aspect - frustumshift,
    -1, 1,
    nearZ, farZ
);
~~~

These are the asymmetric horizontal frustums shown in the lecture.

## 16.3 Source-review cautions

The sample is a teaching implementation and should not be assumed to be a production-ready VR renderer.

1. Its setLookAtM calls aim both eyes at the centre of the screen plane. This introduces a toe-in component, whereas the ideal off-axis method keeps the view directions parallel.
2. It additionally translates the model by +IOD/2 for the left eye and -IOD/2 for the right eye. The standard parallel off-axis construction does not need this additional model shift. Check the resulting zero-parallax plane before retaining it.
3. It sets farZ=8 while screenZ=-10. The convergence plane is therefore beyond the configured far clipping distance. This may be deliberate as a teaching configuration, but the relationship between the convergence plane and visible scene depth should be explicit.
4. It allocates the plane index buffer with IntBuffer.allocate(...), which is a heap buffer. Prefer a direct native-order buffer for GLES buffer arguments.
5. Shader compile status, program link status and framebuffer completeness should be checked and reported.
6. The frameBufferTextureID array has two entries although the class creates one texture for that eye. This is unnecessary unless the second slot is intentionally reserved for another attachment.
7. Framebuffer and shader resources need an explicit recreation/deletion strategy when the EGL context is lost or the surface is destroyed.

The new math helper keeps the off-axis camera directions parallel and tests the zero-parallax property. It is a corrected reference path, not a claim that the legacy Java source already follows every ideal stereo-camera detail.

---

# 17. Source audit: Kotlin/GLES20 implementation in Test2(6).zip

The uploaded Test2(6).zip contains a larger Kotlin Android project. The binocular-related files include:

- OpenGLBinocularRenderer.kt
- OpenGLBinocularSurfaceView.kt
- MainActivity.kt
- BinocularMathTest.kt
- CharacterA3D.kt
- CharacterS3D.kt

## 17.1 What is already implemented

OpenGLBinocularRenderer:

- stores IOD and X/Y/Z rotation values;
- creates character A and character S objects;
- creates two framebuffer/texture/depth-buffer groups;
- builds separate left and right projection matrices;
- builds separate left and right view matrices;
- builds a shared model transform for the character scene;
- renders character S and character A into the left FBO;
- renders character S and character A into the right FBO;
- samples the two FBO textures using a display-quad shader;
- displays the two views in separate screen viewports.

OpenGLBinocularSurfaceView:

- requests an OpenGL ES 2.0 context;
- owns the renderer;
- handles touch-drag rotation;
- exposes automatic rotation controls;
- stops its timer when detached from the window.

MainActivity:

- connects play, pause and reset controls;
- lets the user adjust IOD;
- lets the user adjust Y rotation;
- lets the user adjust rotation speed.

## 17.3 Camera aiming caveat in the Kotlin sample

The Kotlin OpenGLBinocularRenderer also calls setLookAtM with the left and right eye positions at negative/positive IOD/2 while targeting the same centre point at (0, 0, screenZ). Like the legacy Java sample, this aims the cameras slightly inward. The asymmetric frustum is applied at the same time.

For the parallel off-axis implementation in this module, set each camera's look-at target X coordinate equal to its own eye X coordinate. The view direction is then parallel for both eyes, and the asymmetric frustums provide the convergence shift.

The uploaded Kotlin renderer does not apply the additional model translation present in the Java StereoView class. This is another reason to inspect the two source projects separately rather than treating them as identical implementations.

## 17.2 Improvements needed before treating this as a robust renderer

The Kotlin sample is a valuable implementation starting point, but the source review found several items to improve:

| Area | Current sample behaviour | Recommended improvement |
|---|---|---|
| FBO validation | Attaches colour and depth but does not check status | Call glCheckFramebufferStatus after both attachments |
| Texture wrapping | Sets min/mag filtering but not S/T wrapping | Set both to GL_CLAMP_TO_EDGE, especially for non-power-of-two eye targets |
| Shader validation | Compiles and links without checking status | Check GL_COMPILE_STATUS and GL_LINK_STATUS; include shader/program logs |
| FBO dimensions | Uses width / 2 for both eyes | Handle odd screen widths explicitly and reject zero-sized targets |
| Texture allocation | Uses the eye viewport dimensions | Also check GL_MAX_TEXTURE_SIZE and allocation errors |
| Context loss | Old IDs can remain in arrays | Forget old IDs after EGL context loss and recreate all GL objects |
| Cleanup | No explicit framebuffer/texture/renderbuffer release path | Delete resources on the GL thread when permanently disposing the renderer |
| Attribute lookup | Looks up quad attribute/uniform locations every display draw | Cache the locations after successful program linking |
| Eye state consistency | Parameters can be changed from UI/timer threads | Snapshot IOD and all rotations once at the beginning of each frame |
| Tests | Tests one frustum-shift value and mesh sizes | Also test zero-parallax, opposite disparity signs, frustum symmetry and invalid parameters |

## 17.4 Texture wrapping on ES 2.0

Framebuffer textures may have dimensions that are not powers of two. For a non-power-of-two 2D texture in the OpenGL ES 2.0 baseline, the safe configuration is:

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

The Kotlin sample sets GL_LINEAR filters but does not set these wrap modes. Add them when hardening the FBO setup.

## 17.5 Shader compile/link diagnostics

A successful glCreateShader or glCreateProgram does not prove that the GLSL source is valid.

After compiling a shader, inspect GL_COMPILE_STATUS and glGetShaderInfoLog. After linking a program, inspect GL_LINK_STATUS and glGetProgramInfoLog.

Do not continue using a failed shader program. Report the full log so a shader error can be diagnosed.

## 17.6 FBO completeness

After attaching the texture and renderbuffer, call:

~~~java
int status = GLES20.glCheckFramebufferStatus(
    GLES20.GL_FRAMEBUFFER
);

if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
    throw new IllegalStateException(
        "Stereo framebuffer incomplete: 0x" +
        Integer.toHexString(status)
    );
}
~~~

Validate the left and right targets independently.

## 17.7 Surface width and viewport bounds

Integer division drops the remainder for an odd screen width. Use:

~~~java
int leftWidth = screenWidth / 2;
int rightWidth = screenWidth - leftWidth;
~~~

Then the viewports become:

~~~java
GLES20.glViewport(0, 0, leftWidth, screenHeight);
GLES20.glViewport(leftWidth, 0, rightWidth, screenHeight);
~~~

The framebuffer dimensions and display viewports should agree.

## 17.8 Render-thread ownership

All GLES object creation, use and deletion must occur on the thread where the EGL context is current. UI controls should update parameters or queue GL work; they should not call framebuffer or shader APIs directly.

Use a single parameter snapshot at the start of onDrawFrame so both eyes represent the same frame.

---

# 18. Stereo comfort and practical VR notes

A correct matrix calculation is necessary, but it is not enough to guarantee a comfortable VR experience.

- Use a viewer-appropriate IOD/IPD and keep the value consistent with the scene's world scale.
- Avoid excessive left/right disparity.
- Keep the convergence plane intentional and stable.
- Avoid large sudden changes to IOD or camera pose.
- Avoid inconsistent frame timing between left and right render passes.
- Use the same animation timestamp for both eyes.
- Avoid vertical image mismatch.
- Make the eye images match the display's expected left/right ordering.
- Respect the VR viewer's lens separation and optical alignment.
- Test with the intended headset or viewer; a side-by-side phone preview alone cannot prove correct optical alignment.

The course example uses a phone in a simple VR viewer. The two side-by-side images are only the intermediate display format. The viewer lenses and physical alignment are what route each half of the display to the intended eye.

---

# 19. Performance considerations

Stereo rendering draws the scene twice. That means the geometry and fragment workloads are approximately doubled, although exact performance depends on scene complexity, overdraw, shader cost and GPU architecture.

Practical optimisations include:

1. Reuse the same mesh buffers and shader programs for both eyes.
2. Compute the shared model matrix once per frame.
3. Compute only the eye-specific view/projection/MVP matrices separately.
4. Reuse FBOs instead of recreating them every frame.
5. Cache shader attribute and uniform locations.
6. Use a render-target resolution appropriate to the display and device.
7. Avoid unnecessary texture copies.
8. Keep the scene draw order and animation time consistent between eyes.
9. Profile on the target device rather than assuming the same performance across GPUs.

For a complex scene, rendering two full-resolution views can become fill-rate limited. Reducing eye-target resolution can improve speed but also reduce image clarity.

## 19.1 Approximate FBO memory cost

A simple RGBA8 colour target uses approximately four bytes per pixel. A depth16 attachment uses approximately two bytes per pixel.

For one eye:

\[
M_{eye}\approx W_{eye}\cdot H\cdot6
\]

For both eyes:

\[
M_{stereo}\approx2\cdot W_{eye}\cdot H\cdot6
\]

This excludes driver overhead, alignment, multisampling and other resources. Use the actual target dimensions when estimating memory.

---

# 20. Debugging checklist

| Symptom | Likely issue | Check |
|---|---|---|
| Both views look identical | Same eye view/projection used twice | Check each eye's eye offset and asymmetric frustum |
| Left/right views appear swapped | Texture-to-viewport assignment reversed | Swap the final texture IDs and confirm eye ordering |
| Object appears doubled too far apart | IOD too large or world scale inconsistent | Reduce IOD and verify units |
| No disparity at any depth | Same symmetric projection reused | Apply asymmetric left/right frustums |
| Vertical mismatch appears | Toe-in camera orientation or incorrect view-up vectors | Keep view directions parallel and up vectors identical |
| Object has different rotation in each eye | UI/timer parameter read at different times | Snapshot rotation once per frame |
| One eye is black | Its FBO was not allocated, attached or checked | Check FBO ID, texture ID and completeness status |
| Both eyes are black | Shader failure or missing texture binding | Inspect compile/link logs and sampler unit |
| Framebuffer is incomplete | Missing attachment or unsupported format | Validate both eye FBOs after attachment |
| Texture has edge/repeat artefacts | Wrong wrap mode for NPOT texture | Set S/T to CLAMP_TO_EDGE |
| One side is wider | Wrong viewport width or aspect ratio | Use each eye's actual viewport dimensions |
| Last column is blank on odd width | Both viewports use floor(width/2) | Give the right side the remainder |
| The scene appears squashed | Full-screen aspect used for a half-width eye target | Use eyeWidth / eyeHeight |
| Depth ordering is wrong | Missing depth attachment or depth test | Check per-eye depth buffers and GL_DEPTH_TEST |
| App fails after screen rotation | FBOs still use old size | Resize both eye targets in onSurfaceChanged |
| App fails after background/foreground | EGL context was recreated | Recreate all FBOs, shaders and buffers |
| Performance drops sharply | Scene is rendered twice | Profile; lower FBO resolution or simplify shaders |
| VR viewer shows reverse depth | Eye images routed to the wrong physical lens | Verify viewer layout and the app's left/right ordering |

---

# 21. Unit-testing stereo mathematics

GPU output is difficult to test with ordinary JVM unit tests. The geometry used to calculate frustums can be tested independently.

The new sample contains:

- OffAxisStereoProjection.kt — pure Kotlin stereo geometry and projection math;
- OffAxisStereoProjectionTest.kt — tests for formula, frustum symmetry, zero-parallax and disparity direction;
- StereoFramebufferPair.kt — pairs two framebuffer targets using the helper introduced in Module 16.

Important properties to test:

1. Left and right eye offsets are equal in magnitude and opposite in sign.
2. Left and right frustum centres are equal in magnitude and opposite in sign.
3. The zero-X point at the convergence depth projects to the centre in both views.
4. A point closer than the convergence plane produces opposite signed disparities.
5. A point farther than the convergence plane produces the reverse disparity sign.
6. Increasing IOD increases the magnitude of the disparity for the same point.
7. Invalid viewport sizes, near/far values and FOV values are rejected.

Run the repository's Android/JUnit test task in the containing Android project after copying the helper files into its source set.

---

# 22. Exercises

1. Render Character A to one eye framebuffer and Character S to the other. Explain why this is not a valid stereo pair.
2. Render both characters into both eye targets using the same model matrix.
3. Set IOD to zero. Confirm that the left and right images are identical.
4. Increase IOD gradually. Observe how the horizontal disparity changes.
5. Keep IOD fixed and move the convergence plane farther away.
6. Move one object in front of the convergence plane and another behind it.
7. Implement simple horizontal image offset and compare it with an off-axis projection.
8. Implement toe-in cameras and inspect vertical correspondence away from the centre.
9. Implement parallel cameras with asymmetric frustums.
10. Change the vertical FOV and calculate the corresponding half-width and half-height.
11. Change the screen orientation and verify the eye aspect ratio.
12. Test an odd surface width and ensure no unused column remains.
13. Add an explicit framebuffer-completeness check to both targets.
14. Add shader compile and program link error handling.
15. Add texture wrap parameters and test a non-power-of-two target.
16. Snapshot animation and IOD values once per frame.
17. Add a second 3D object and ensure both eyes use the same world transform.
18. Test the result in a real VR viewer and confirm that the left and right images are routed to the correct eyes.

---

# 23. Key takeaways

- A normal 2D display shows a projection of a 3D scene.
- Depth can be suggested using perspective, occlusion, detail, shading, shadow and motion.
- Binocular disparity comes from the small positional difference between the left and right eye views.
- IOD/IPD controls the virtual separation of the two eyes.
- Simple image offset is a teaching approximation, not a complete camera model.
- Toe-in views can introduce vertical parallax.
- Off-axis stereo keeps the cameras parallel and shifts the projection frustums in opposite directions.
- The left eye uses a positive frustum centre shift; the right eye uses the corresponding negative shift under this coordinate convention.
- The convergence plane is the zero-parallax plane.
- Each eye requires its own view and projection matrices.
- The same model transform and animation time should be used for both eyes.
- Two FBOs provide independent colour and depth images.
- The final display pass samples the left texture in the left viewport and the right texture in the right viewport.
- The screen/display projection is separate from the eye's 3D scene projection.
- The Kotlin sample should check FBO completeness, shader status, NPOT texture wrapping and context-loss recreation.
- A side-by-side preview is not, by itself, proof of correct VR optics or user comfort.

The complete mental model is:

\[
\boxed{
\text{One 3D scene}
\rightarrow
\begin{cases}
P_LV_LM \rightarrow FBO_L\\
P_RV_RM \rightarrow FBO_R
\end{cases}
\rightarrow
\text{Side-by-side display}
\rightarrow
\text{Left/right eyes}
}
\]

---

# 24. Official and technical references

- [Android OpenGL ES guide](https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl)
- [Android GLSurfaceView reference](https://developer.android.com/reference/android/opengl/GLSurfaceView)
- [Android Matrix reference](https://developer.android.com/reference/android/opengl/Matrix)
- [OpenGL ES 2.0 frustum reference](https://docs.gl/es2/glFrustum)
- [OpenGL ES 2.0 framebuffer texture attachment](https://docs.gl/es2/glFramebufferTexture2D)
- [OpenGL ES 2.0 framebuffer completeness](https://docs.gl/es2/glCheckFramebufferStatus)
- [Khronos OpenGL ES registry](https://registry.khronos.org/OpenGL/index_es.php)

## Related modules

- [18 — VR Golden Gorilla Campus: Panorama, Phong Sphere and Animated Avatar](../18-opengl-es-vr-campus-panorama-phong-animation/README.md)

- [15 — Interactive Virtual Globe: Touch, Pinch Zoom and Android Sensors](../15-opengl-es-virtual-globe-touch-and-sensors/README.md)
- [16 — OpenGL ES Framebuffers, Mirrors and Fading Reflections](../16-opengl-es-framebuffers-mirrors-fading-reflections/README.md)
