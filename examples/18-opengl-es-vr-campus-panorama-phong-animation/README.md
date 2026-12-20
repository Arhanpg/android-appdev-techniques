# 18. Course 3, Module 8 — VR Golden Gorilla Campus: 360° Background, Phong Sphere and Animated Avatar

This module turns the stereo-rendering foundation from [Module 17](../17-opengl-es-binocular-vision-off-axis-stereo/README.md) into a complete interactive VR-style campus scene.

The uploaded Android project, **Test2(7).zip**, adds a new home screen called **VR Golden Gorilla Campus**. The renderer draws a 360-degree campus panorama as an inward-facing textured sphere, places a transparent golden-gorilla image plane in front of the viewer, adds a spinning red sphere with Phong-style lighting, and animates a transparent avatar along an elliptical path. The complete scene is rendered separately for the left and right eyes into two framebuffer objects, then composited side by side.

The screen can be rotated using the Android rotation-vector sensor or by dragging a finger across the view. The UI also exposes animation controls, IOD, yaw and pitch.

> **Complete sample source:** [OpenGLVRCampusRenderer.kt](sample-code/app/src/main/java/com/example/test/OpenGLVRCampusRenderer.kt) · [OpenGLVRCampusSurfaceView.kt](sample-code/app/src/main/java/com/example/test/OpenGLVRCampusSurfaceView.kt) · [SphericalVRBackground.kt](sample-code/app/src/main/java/com/example/test/SphericalVRBackground.kt) · [GoldenGorillaPlane.kt](sample-code/app/src/main/java/com/example/test/GoldenGorillaPlane.kt) · [RedPhongSphere.kt](sample-code/app/src/main/java/com/example/test/RedPhongSphere.kt) · [WanderingAvatarPlane.kt](sample-code/app/src/main/java/com/example/test/WanderingAvatarPlane.kt)

> **Integration and resources:** [MainActivity sensor/UI integration](sample-code/integration/MainActivityVRCampusIntegration.md) · [Sample setup](sample-code/README.md) · [JUnit tests](sample-code/app/src/test/java/com/example/test/VRCampusMathTest.kt)

---

# 1. Learning outcomes

After studying this module, you should be able to:

1. Build an equirectangular 360-degree panorama from a 2:1 image.
2. Generate a UV-mapped sphere and render its inside surface as an environment background.
3. Explain why the background sphere uses a large radius and why it must not write depth.
4. Map a PNG/WebP with transparency onto a 3D-positioned quad.
5. Use alpha testing (discard) and alpha blending to preserve a sprite's transparent background.
6. Generate a sphere mesh using latitude/longitude stacks and slices.
7. Create vertex normals and use them in a Phong-style lighting shader.
8. Calculate ambient, diffuse and specular contributions.
9. Apply independent model matrices to multiple objects in one scene.
10. Animate a sphere using a Y-axis rotation angle.
11. Animate an avatar along a parametric elliptical path.
12. Combine the scene with two eye-specific render passes and two framebuffer objects.
13. Connect a rotation-vector sensor to the camera/view transform.
14. Manage sensor registration and unregistration with the Activity lifecycle.
15. Add touch-drag fallback and UI controls for animation and stereo tuning.
16. Audit framebuffer, shader, alpha, sensor-orientation and context-lifecycle edge cases.

---

# 2. What the application renders

The scene contains four visual layers/objects:

| Component | Geometry | Resource / technique | Purpose |
|---|---|---|---|
| Campus environment | Inward-facing sphere, radius 50 | world.webp, equirectangular UVs | 360° panoramic background |
| Golden gorilla | Textured square quad at Z = -0.8 | gorilla.webp, alpha discard and blending | Foreground image cutout |
| Red sphere | Indexed sphere, radius 0.15 | Procedural vertices/normals and Phong-style shader | Lit, rotating 3D object |
| Campus avatar | Textured square quad | avatar.webp, alpha discard and blending | Animated walking character |

The environment and foreground assets are Android drawable resources. The renderer loads their bitmaps on the OpenGL thread and uploads them as GLES20 textures.

## 2.1 Campus panorama

![Panoramic campus texture](sample-code/app/src/main/res/drawable/world.webp)

The panorama is a 2:1 equirectangular image. It covers the full horizontal 360-degree direction and the vertical range from the top to the bottom of the environment.

The original archive contained a 2048 × 1024 JPEG. The repository sample includes a compact 512 × 256 WebP copy for a smaller teaching repository, preserving the resource name world so the source continues to use R.drawable.world. Replace it with the original image for higher-detail headset viewing.

## 2.2 Golden gorilla cutout

![Transparent golden gorilla texture](sample-code/app/src/main/res/drawable/gorilla.webp)

The gorilla is not a polygonal 3D model. It is a textured plane. The source PNG contains an alpha channel so the empty background can be discarded or blended away.

The original 1024 × 1024 PNG is represented in the repository sample by a compact 384 × 384 WebP texture with alpha transparency retained. Replace it with the original PNG or a higher-resolution WebP when fine sprite detail is important.

## 2.3 Wandering avatar

![Transparent avatar texture](sample-code/app/src/main/res/drawable/avatar.webp)

The avatar is also a textured plane. Its local quad is centred at the origin, allowing the renderer to translate, rotate/flip and animate it using a model matrix.

The repository includes a compact 256 × 256 WebP copy. Its transparent pixels are preserved; use the original 512 × 512 PNG for higher-detail output.

---

# 3. Application architecture

The new feature adds a dedicated renderer and surface view:

- MainActivity owns the navigation entry, user controls and Android sensor listener.
- OpenGLVRCampusSurfaceView owns the OpenGL ES 2.0 context, starts/stops the animation timer, handles touch-drag input and forwards sensor angles.
- OpenGLVRCampusRenderer owns the stereo framebuffers, camera matrices, scene objects and two-eye render sequence.
- SphericalVRBackground draws the panorama sphere.
- GoldenGorillaPlane draws the transparent gorilla quad.
- RedPhongSphere generates and shades the spinning 3D sphere.
- WanderingAvatarPlane draws the animated transparent avatar quad.

The render path is:

~~~text
MainActivity
  |
  +-- navigation: VR Golden Gorilla Campus
  |
  +-- UI controls
  |     +-- Play / Pause / Reset
  |     +-- Rotation-vector sensor checkbox
  |     +-- IOD slider
  |     +-- Yaw slider
  |     +-- Pitch slider
  |
  +-- SensorManager / TYPE_ROTATION_VECTOR
          |
          v
OpenGLVRCampusSurfaceView
  |
  +-- touch drag -> yaw / pitch
  +-- Timer -> sphereAngle / avatarPhase
  |
  v
OpenGLVRCampusRenderer
  |
  +-- create campus sphere / gorilla / red sphere / avatar
  +-- create left FBO and right FBO
  +-- calculate left projection and view
  +-- calculate right projection and view
  |
  +-- render scene to left FBO
  +-- render scene to right FBO
  |
  +-- unbind FBO
  +-- draw left texture to left viewport
  +-- draw right texture to right viewport
~~~

The scene objects are reused between the two eye passes. Only the per-eye camera matrices and the framebuffer target change.

---

# 4. Building the 360-degree environment sphere

The class SphericalVRBackground constructs a UV sphere from latitude and longitude segments.

The submitted renderer uses:

~~~kotlin
buildSphereGeometry(
    radius = 50.0f,
    stacks = 36,
    slices = 36
)
~~~

The method returns three arrays:

- vertex positions (verts);
- UV texture coordinates (uvs);
- triangle indices (indices).

## 4.1 Latitude and longitude parameterisation

Let:

- R be the sphere radius;
- theta be the polar angle from the positive Y axis;
- phi be the azimuth angle around the Y axis.

For each grid location:

\[
\theta_i=\frac{i\pi}{stacks}
\]

\[
\phi_j=\frac{2\pi j}{slices}+\phi_{offset}
\]

The vertex position is:

\[
x=R\sin(\theta)\cos(\phi)
\]

\[
y=R\cos(\theta)
\]

\[
z=R\sin(\theta)\sin(\phi)
\]

This creates a sphere from the north pole to the south pole and around the full circumference.

## 4.2 Texture coordinates

The panorama uses normalized coordinates:

\[
u=\frac{j}{slices}
\]

\[
v=\frac{i}{stacks}
\]

The U coordinate moves horizontally across the panorama. The V coordinate moves vertically from one pole to the other.

In the submitted code, phiOffset = 0.66 * PI rotates the sphere's longitude sampling so that the selected campus courtyard faces the starting camera direction. It is a scene-specific orientation offset, not a general equirectangular requirement.

## 4.3 Vertex and index counts

With 36 stacks and 36 slices, each grid direction has one extra endpoint so adjacent patches share boundary vertices:

\[
vertexCount=(36+1)(36+1)=1369
\]

Each vertex has three position components:

\[
positionFloatCount=1369\cdot3=4107
\]

Each vertex has two UV components:

\[
uvFloatCount=1369\cdot2=2738
\]

There are 36 × 36 grid cells. Each cell is split into two triangles, with three indices per triangle:

\[
indexCount=36\cdot36\cdot2\cdot3=7776
\]

The JUnit test checks all three counts.

## 4.4 Why render the inside of the sphere?

The viewer is located near the centre of the sphere, looking outward toward the sphere's inside surface. This is different from a normal object viewed from outside.

For that reason, the background renderer disables face culling before drawing the sphere. It also disables depth writes while drawing the panorama:

~~~kotlin
GLES20.glDisable(GLES20.GL_CULL_FACE)
GLES20.glDepthMask(false)
~~~

The colour fragments are still rendered, but the panorama does not fill the depth buffer and prevent the foreground objects from appearing.

After drawing, the renderer restores depth writes:

~~~kotlin
GLES20.glDepthMask(true)
~~~

This is important because the gorilla, avatar and Phong sphere should still participate in normal depth testing.

## 4.5 Panorama texture parameters

The campus texture is bound as a 2D texture. The submitted code uses linear filtering:

~~~kotlin
GLES20.glTexParameteri(
    GLES20.GL_TEXTURE_2D,
    GLES20.GL_TEXTURE_MIN_FILTER,
    GLES20.GL_LINEAR
)

GLES20.glTexParameteri(
    GLES20.GL_TEXTURE_2D,
    GLES20.GL_TEXTURE_MAG_FILTER,
    GLES20.GL_LINEAR
)
~~~

The horizontal wrap uses GL_REPEAT, because the panorama's left and right edges meet. The vertical wrap uses GL_CLAMP_TO_EDGE, because the top and bottom poles should not repeat.

The uploaded panorama is 2048 × 1024, so both dimensions are powers of two. That is compatible with the ES 2.0 baseline restrictions for repeat wrapping.

---

# 5. Textured transparent planes

The gorilla and avatar are 2D image cutouts positioned in 3D space. They share a simple rendering pattern:

1. Define six vertices forming two triangles.
2. Store XYZ position and UV coordinates in one interleaved float array.
3. Create a direct native-order FloatBuffer.
4. Load the bitmap and upload it into a GL_TEXTURE_2D texture.
5. Compile a vertex shader and fragment shader.
6. Pass the texture coordinates from the vertex shader to the fragment shader.
7. Sample the texture for each fragment.
8. Discard fully transparent pixels.
9. Enable alpha blending for the remaining pixels.
10. Apply the model-view-projection matrix and draw the two triangles.

## 5.1 Interleaved vertex format

Each vertex contains five floats:

| Offset | Attribute | Components |
|---:|---|---:|
| 0 | Position XYZ | 3 |
| 3 | Texture UV | 2 |

The stride is:

\[
stride=5\cdot sizeof(float)=20\ bytes
\]

The position attribute uses offset zero, while the UV attribute starts at the third float:

~~~kotlin
GLES20.glVertexAttribPointer(
    positionHandle,
    3,
    GLES20.GL_FLOAT,
    false,
    20,
    vertexBuffer
)

vertexBuffer.position(3)

GLES20.glVertexAttribPointer(
    texCoordHandle,
    2,
    GLES20.GL_FLOAT,
    false,
    20,
    vertexBuffer
)
~~~

This is the same interleaved-buffer technique used by earlier textured objects in the course.

## 5.2 Golden gorilla geometry

The gorilla quad uses X and Y bounds of approximately ±0.36 and a local Z coordinate of -0.8.

The renderer applies a small vertical adjustment:

~~~kotlin
Matrix.setIdentityM(modelMatrix, 0)
Matrix.translateM(modelMatrix, 0, 0.0f, -0.04f, 0.0f)
~~~

The geometry already contains its Z placement. The model matrix only moves it slightly down.

## 5.3 Avatar geometry

The avatar uses a local square quad with X and Y bounds of ±0.28 and local Z equal to zero.

Because it is centred around its local origin, the renderer can place it at the current position of its walking path using a translation matrix.

## 5.4 Texture alpha discard

The fragment shader samples the texture:

~~~glsl
vec4 fragmentColor = texture2D(uTexture, vTexCoord);
~~~

Fully transparent or nearly transparent fragments are discarded:

~~~glsl
if (fragmentColor.a < 0.1) {
    discard;
}
~~~

A discarded fragment does not update the colour or depth buffer.

The threshold of 0.1 removes almost-transparent background pixels while retaining the more opaque body of the character.

## 5.5 Alpha blending

The submitted gorilla and avatar renderers enable:

~~~kotlin
GLES20.glEnable(GLES20.GL_BLEND)
GLES20.glBlendFunc(
    GLES20.GL_SRC_ALPHA,
    GLES20.GL_ONE_MINUS_SRC_ALPHA
)
~~~

This applies the standard source-over blending equation:

\[
C_{out}=\alpha_s C_s+(1-\alpha_s)C_d
\]

where:

- Cs is the sampled texture colour;
- Cd is the colour already in the framebuffer;
- alpha_s is the sampled source alpha.

The blend mode is disabled after the quad is drawn so that later opaque objects do not inherit that state accidentally.

---

# 6. Procedural red sphere

RedPhongSphere creates a sphere mesh at construction time. The renderer reuses its buffers and shader program for every frame.

The current instance uses:

~~~kotlin
buildSphereGeometry(
    radius = 0.15f,
    stacks = 32,
    slices = 32
)
~~~

## 6.1 Position and normal generation

The geometry uses the same spherical parameterisation as the panorama sphere.

For a sphere centred at the origin, the normal direction is the normalized direction from the centre to the surface:

\[
N=\frac{P}{\|P\|}
\]

For the unit sphere parameterisation used by the code:

\[
N=
\begin{bmatrix}
\sin\theta\cos\phi\\
\cos\theta\\
\sin\theta\sin\phi
\end{bmatrix}
\]

The position is the same direction multiplied by the sphere radius.

## 6.2 Indexed triangles

The mesh contains:

\[
(32+1)(32+1)=1089\ vertices
\]

The indexed surface contains:

\[
32\cdot32\cdot2=2048\ triangles
\]

\[
2048\cdot3=6144\ indices
\]

Each index is stored as a 16-bit unsigned element (GL_UNSIGNED_SHORT). This is safe for this mesh because 1089 vertices fit within the 16-bit index range.

## 6.3 Vertex shader responsibilities

The vertex shader receives:

- aPosition;
- aNormal;
- uMVPMatrix;
- uModelMatrix.

It transforms the position into world space for lighting and computes the clip-space position:

~~~glsl
vec4 worldPos = uModelMatrix * aPosition;
vPosition = worldPos.xyz;
vNormal = mat3(uModelMatrix) * aNormal;
gl_Position = uMVPMatrix * aPosition;
~~~

The normal is passed to the fragment shader for lighting.

The source uses mat3(uModelMatrix) because this scene applies rotation and translation but no non-uniform scaling to the red sphere. For general non-uniform model scaling, normals should use the inverse-transpose normal matrix.

## 6.4 Phong reflection terms

The fragment shader normalizes:

- the surface normal N;
- the view direction V;
- the light direction L.

The diffuse term follows Lambert's cosine rule:

\[
diffuse=\max(N\cdot L,0)
\]

The reflected light direction is:

\[
R=reflect(-L,N)
\]

The specular term is:

\[
specular=\max(R\cdot V,0)^{shininess}
\]

The submitted shader combines a primary light and a subtle fill light. The primary light position is:

\[
L_{primary}=(0,0,-10)
\]

The fill direction is:

\[
L_{fill}=(0.45,0.55,1.0)
\]

The shader then combines ambient, diffuse and specular contributions. Its constants are deliberately retained from the uploaded implementation:

| Contribution | Primary light | Fill light |
|---|---:|---:|
| Diffuse multiplier | 0.70 | 0.68 |
| Specular multiplier | 0.60 | 0.55 |
| Shininess | 32 | 28 |

Ambient contribution is 0.24.

A small longitude-dependent sheen term makes the Y-axis rotation easier to observe:

\[
spinSheen=0.90+0.10\cos(2\phi)
\]

The final RGB value is clamped between zero and one.

## 6.5 Camera-vector assumption in the sample

The sample computes:

~~~glsl
vec3 V = normalize(-vPosition);
~~~

This assumes the camera/viewer is at the world origin. The stereo renderer uses two eye positions separated by IOD, so this is an approximation: a physically consistent specular view vector should use the actual eye position for the current pass.

This is a useful shader refinement exercise and is documented as a source-audit item rather than silently changing the submitted example.

---

# 7. Transforming and positioning the objects

The scene objects use independent model matrices. Each object starts with an identity matrix, then receives its own translation and rotation.

The model-view-projection matrix is calculated in the conventional order:

\[
MVP=P\cdot V\cdot M
\]

where:

- M is the object's model matrix;
- V is the current eye's view matrix;
- P is the current eye's projection matrix.

## 7.1 Red sphere transform

The current model transform places the sphere beside the gorilla:

~~~kotlin
Matrix.setIdentityM(modelMatrix, 0)
Matrix.translateM(
    modelMatrix, 0,
    0.30f, -0.02f, -0.78f
)
Matrix.rotateM(
    modelMatrix, 0,
    sphereAngle, 0f, 1f, 0f
)
~~~

The angle is applied around the Y axis.

## 7.2 Gorilla transform

The gorilla's local geometry already sits at Z = -0.8. The renderer translates the quad slightly down along Y.

## 7.3 Avatar transform

The avatar receives a new model matrix each frame. Its position changes according to the animated path described in the next section.

---

# 8. Elliptical avatar animation

The avatar follows a closed elliptical path in the XZ plane. A phase angle p determines the current position.

The source uses:

\[
x(p)=0.56\sin(p)
\]

\[
z(p)=-1.00+0.38\cos(p)
\]

The vertical position contains a small periodic bob:

\[
y(p)=-0.09+0.02|\sin(5p)|
\]

The code uses the current phase to calculate all three coordinates:

~~~kotlin
val phase = avatarPhase.toDouble()

val avatarX = (sin(phase) * 0.56).toFloat()
val avatarZ = -1.00f + (cos(phase) * 0.38).toFloat()
val avatarY = -0.09f +
    (abs(sin(phase * 5.0)) * 0.02).toFloat()
~~~

The plane is horizontally flipped depending on the sign of the path's cosine:

~~~kotlin
val facingSign =
    if (cos(phase) >= 0.0) 1.0f else -1.0f

Matrix.scaleM(
    modelMatrix, 0,
    facingSign, 1.0f, 1.0f
)
~~~

This is a lightweight way to make the character face the opposite direction on the other half of its path. It is not a full skeletal animation or a tangent-aligned 3D character controller.

## 8.1 Animation timer

OpenGLVRCampusSurfaceView owns a daemon Timer that updates the two animation parameters approximately 30 times per second.

The timer delay is 50 ms, with a 33 ms repeat interval:

~~~kotlin
schedule(task, 50L, 33L)
~~~

The renderer advances:

~~~kotlin
sphereAngle = (sphereAngle + 2.4f) % 360.0f
avatarPhase = (
    avatarPhase + 0.025f
) % (2.0 * PI).toFloat()
~~~

Approximate rates:

- sphere: 2.4 degrees per tick, about 72.7 degrees per second at 30.3 ticks per second;
- avatar: 0.025 radians per tick, about 0.76 radians per second.

The renderer uses Volatile properties for values that are written by the timer/UI/sensor side and read by the GL rendering thread.

## 8.2 Play, pause and reset

- Play enables timer animation and sensor control.
- Pause disables animation and sensor updates.
- Reset resets IOD, yaw, pitch and roll, then restores sensor and animation flags.
- The timer itself remains scheduled while the view is attached/resumed; isAnimationRunning determines whether angles advance.

The timer is cancelled when the view is detached or paused and restarted when attached/resumed.

---

# 9. Stereo framebuffer rendering

The campus scene uses two framebuffer objects:

- left FBO: left-eye colour texture + left-eye depth renderbuffer;
- right FBO: right-eye colour texture + right-eye depth renderbuffer.

Each target has its own dimensions. For full display width W and height H:

\[
W_L=\lfloor W/2\rfloor
\]

\[
W_R=W-W_L
\]

\[
H_L=H_R=H
\]

The right side receives the extra pixel if the display width is odd.

## 9.1 Framebuffer allocation

initFBO():

1. Deletes a previous framebuffer/texture/renderbuffer if the stored names are non-zero.
2. Generates a framebuffer.
3. Generates a 2D texture for its colour attachment.
4. Allocates RGBA storage for the eye viewport.
5. Sets linear minification/magnification filters.
6. Sets S/T wrapping to GL_CLAMP_TO_EDGE.
7. Generates a renderbuffer for depth.
8. Allocates GL_DEPTH_COMPONENT16 storage.
9. Attaches the colour texture to GL_COLOR_ATTACHMENT0.
10. Attaches the depth renderbuffer to GL_DEPTH_ATTACHMENT.
11. Checks glCheckFramebufferStatus.
12. Unbinds the framebuffer.

The FBO status is currently logged when incomplete. A production version should stop the pass or display an error rather than trying to render into an incomplete target.

## 9.2 Eye projection parameters

The submitted renderer uses:

| Parameter | Value |
|---|---:|
| Default IOD | 0.08 world units |
| Near plane | 0.1 |
| Far plane | 100 |
| Screen/convergence Z | -1.0 |
| top | nearZ * 0.78 = 0.078 |
| Vertical FOV | approximately 75.9° |
| Frustum shift | 0.004 |

The shift is calculated from:

\[
s=\frac{IOD}{2}\frac{nearZ}{|screenZ|}
\]

For the defaults:

\[
s=\frac{0.08}{2}\cdot\frac{0.1}{1}=0.004
\]

The eye frustums are horizontally shifted in opposite directions:

~~~kotlin
Matrix.frustumM(
    projMatrixLeft, 0,
    left + frustumShift,
    right + frustumShift,
    bottom, top,
    nearZ, farZ
)

Matrix.frustumM(
    projMatrixRight, 0,
    left - frustumShift,
    right - frustumShift,
    bottom, top,
    nearZ, farZ
)
~~~

## 9.3 View matrices and an important distinction

The current renderer places the left and right eye at -IOD/2 and +IOD/2, respectively, and calls Matrix.setLookAtM with the same screen-centre target (0, 0, screenZ) for both eyes.

This means the camera directions are slightly convergent (a toe-in component), while the asymmetric frustums are also shifted. It is therefore a hybrid teaching implementation, not the pure parallel-camera off-axis construction described in Module 17.

For a pure off-axis renderer, keep each eye's look-at target X coordinate equal to its own eye X coordinate, so both viewing directions remain parallel. Then use the asymmetric frustums to establish the convergence plane. Compare the two approaches and inspect vertical correspondence before choosing one for a headset.

## 9.4 Render the full scene once for each eye

The renderer performs:

1. Bind left FBO.
2. Set left viewport.
3. Clear colour and depth.
4. Draw the panorama.
5. Draw the red sphere.
6. Draw the gorilla.
7. Draw the avatar.
8. Repeat the same scene draw sequence for the right eye.

The renderer uses the same current animation values in both passes, so the left and right images represent the same scene state.

## 9.5 Composite the FBO textures

After the two off-screen passes, the renderer binds the default framebuffer and disables depth testing for the screen-space quad pass.

The left texture is drawn into:

~~~kotlin
GLES20.glViewport(
    0, 0,
    halfW,
    viewportHeight
)
drawFBOQuad(leftTextureID[0])
~~~

The right texture is drawn into:

~~~kotlin
GLES20.glViewport(
    halfW, 0,
    rightW,
    viewportHeight
)
drawFBOQuad(rightTextureID[0])
~~~

The quad shader samples a 2D texture and maps it to the viewport. It does not re-render the 3D scene.

---

# 10. Android rotation-vector sensor integration

The new MainActivity implements SensorEventListener.

It obtains:

~~~kotlin
mSensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

mRotationSensor = mSensorManager?.getDefaultSensor(
    Sensor.TYPE_ROTATION_VECTOR
)
~~~

The rotation-vector sensor combines device motion information into an orientation representation suitable for obtaining a rotation matrix.

## 10.1 Sensor lifecycle

The Activity registers the listener in onResume():

~~~kotlin
mSensorManager?.registerListener(
    this,
    sensor,
    SensorManager.SENSOR_DELAY_GAME
)
~~~

It unregisters in onPause():

~~~kotlin
mSensorManager?.unregisterListener(this)
~~~

This avoids leaving sensor updates running while the Activity is paused.

## 10.2 Convert rotation vector to yaw, pitch and roll

When a rotation-vector event arrives:

1. Create a 3 × 3 rotation matrix.
2. Call SensorManager.getRotationMatrixFromVector.
3. Call SensorManager.getOrientation.
4. Convert radians to degrees.

~~~kotlin
val rotationMatrix = FloatArray(9)

SensorManager.getRotationMatrixFromVector(
    rotationMatrix,
    event.values
)

val orientationValues = FloatArray(3)

SensorManager.getOrientation(
    rotationMatrix,
    orientationValues
)

val yaw = Math.toDegrees(
    orientationValues[0].toDouble()
).toFloat()

val pitch = Math.toDegrees(
    orientationValues[1].toDouble()
).toFloat()

val roll = Math.toDegrees(
    orientationValues[2].toDouble()
).toFloat()
~~~

The values are then passed to OpenGLVRCampusSurfaceView.sensorRotates().

## 10.3 Establish a stable forward baseline

The submitted Activity avoids immediately treating the first sensor reading after resume as the user's intended orientation.

It waits until:

- at least 250 ms have elapsed since resume;
- a previous reading exists;
- yaw, pitch and roll changes are each below 0.8 degrees after angle-wrap normalization.

When the readings settle, the current orientation becomes the baseline. Later samples are converted into relative angles from that baseline.

This prevents a sudden camera jump when the sensor fusion system is still settling after resume.

## 10.4 Angle wrapping

Angles wrap around at ±180/360 degrees. The helper maps a delta into the range -180° to +180°:

~~~kotlin
private fun normalizeAngleDelta(delta: Float): Float {
    var d = delta % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}
~~~

Without this normalization, a small physical rotation across the 0°/360° boundary could look like a very large change.

## 10.5 Sensor versus touch control

The screen can also be rotated by dragging:

~~~kotlin
renderer.rotY =
    (renderer.rotY + dx * 0.4f) % 360f

renderer.rotX =
    (renderer.rotX + dy * 0.4f) % 360f
~~~

The sensor checkbox enables or disables sensor-driven rotations. The sliders provide manual yaw and pitch.

The implementation does not currently remap the rotation matrix axes according to Display.getRotation(). On devices that switch between portrait and landscape, sensor axes may therefore need remapping to keep the scene's control directions intuitive. Module 15 covers the display-axis remapping concept.

---

# 11. UI integration

The new navigation destination is named **VR Golden Gorilla Campus (Home)** and becomes the Activity's initial screen.

The new layout includes:

- a GLSurfaceView that occupies most of the available area;
- Play, Pause and Reset buttons;
- a rotation-vector sensor checkbox;
- an IOD seek bar;
- a yaw seek bar;
- a pitch seek bar.

The project includes both:

- fragment_opengl_vr_campus.xml for portrait orientation;
- layout-land/fragment_opengl_vr_campus.xml for landscape orientation.

The landscape layout uses a compact horizontal control strip to preserve more space for the side-by-side stereo render.

The MainActivity integration notes show the fields, view binding, listener setup, sensor lifecycle and navigation menu item without copying the entire multi-module Activity into this module.

---

# 12. Detailed source-code audit

The Kotlin sample files reproduce the relevant scene and rendering implementation from the uploaded Test2(7).zip, with focused teaching comments and integration notes. The Activity and shared app resources are represented by a separate exact integration patch. This section separates what the project actually does from suggested production hardening.

## 12.1 What is implemented

| Area | Verified in uploaded source |
|---|---|
| Panorama | Equirectangular texture mapped onto a generated radius-50 sphere |
| UVs | Normalized U/V coordinates with a scene-specific longitude offset |
| Background draw | Culling disabled and depth writes temporarily disabled |
| Gorilla | Transparent image texture mapped to a six-vertex quad |
| Avatar | Transparent image texture mapped to a six-vertex quad |
| Sphere | Procedural indexed sphere with normals |
| Lighting | Ambient, two diffuse directions and two specular contributions |
| Animation | Timer-driven sphere rotation and avatar phase |
| Stereo | Separate colour/depth FBOs for left and right eyes |
| Output | Two FBO textures composited to separate screen viewports |
| Sensors | Rotation-vector sensor, yaw/pitch/roll extraction and baseline stabilization |
| Touch | Drag-to-rotate fallback |
| UI | Play, pause, reset, sensor checkbox, IOD, yaw and pitch controls |
| Layout | Separate portrait and landscape resource files |
| Unit tests | Five VRCampusMathTest methods |

## 12.2 Improvements to make before production use

| Area | Current code | Recommended hardening |
|---|---|---|
| FBO completeness | Logs an incomplete status and continues | Fail the eye target creation and provide a safe error/fallback |
| Shader compile | Logs compile failure but returns the shader handle | Delete failed shader and stop program creation |
| Program link | Does not check GL_LINK_STATUS | Check link status and include the program info log |
| Context loss | Recreates objects in onSurfaceCreated; old ID arrays are not explicitly reset first | Reset stale GL names and rebuild all resources for the new EGL context |
| Resource cleanup | No single permanent release method for all textures/programs/FBOs | Delete GL resources on the GL thread when permanently disposing |
| Stereo camera | Both eyes target the same screen-centre point | Keep camera directions parallel for pure off-axis stereo, or explicitly label/test the hybrid |
| Specular view vector | V = normalize(-vPosition) assumes viewer at the origin | Supply the current eye world position to the shader |
| Sensor axes | Uses raw rotation matrix without display-rotation remapping | Remap coordinate axes for portrait/landscape orientation |
| Eye aspect | Uses left half-width aspect for both eyes | Calculate the right-eye aspect from rightW when the full width is odd |
| Unsupported sensor | Null sensor is not surfaced in the UI | Disable the checkbox or show a manual-control fallback when absent |
| Transparent ordering | Alpha-blended quads use depth testing and write depth | For multiple overlapping translucent objects, sort back-to-front and consider depth-mask control |
| State restoration | Background toggles depth-write/culling state | Use explicit render-state setup at the start of each object pass |

These are review findings and recommended improvements. The source files in this learning module intentionally preserve the uploaded implementation so that the course explanation can be compared against the actual project.

---

# 13. Unit testing and validation

The uploaded project adds VRCampusMathTest.kt with five tests:

1. testSphereBackgroundGeometry checks the panorama sphere vertex, UV and index counts.
2. testGoldenGorillaQuadVertices checks the gorilla quad's interleaved vertex array and Z position.
3. testWanderingAvatarQuadVertices checks the avatar quad vertex count and local Z placement.
4. testRedPhongSphereLightLocationAndGeometry checks light position, red material, generated vertex and normal counts, and index count.
5. testStereoscopicFrustumShiftCalculation checks the default IOD/near/screen values produce a 0.004 frustum shift.

The uploaded archive also contains a Gradle HTML report for the full application test task. That saved report records **44 tests, 0 failures and 0 skipped**, including the five VR campus tests. This is the report supplied inside the archive; it has not been re-executed in this repository workspace.

These unit tests validate data generation and selected configuration values. They do not validate actual GLES shader execution, framebuffer completeness on a physical GPU, sensor calibration or VR comfort.

## 13.1 Manual device/emulator validation

1. Launch the Activity and confirm the VR Golden Gorilla Campus screen appears.
2. Confirm the campus panorama wraps in every horizontal direction without a visible seam.
3. Confirm the gorilla background is transparent rather than a solid rectangle.
4. Confirm the avatar's transparent background is preserved.
5. Confirm the red sphere rotates and its highlight changes with the surface orientation.
6. Confirm the left and right views show slightly different horizontal perspectives.
7. Adjust IOD and inspect the change in stereo separation.
8. Disable the sensor checkbox and rotate the scene by dragging.
9. Re-enable the rotation-vector sensor and move the device slowly.
10. Pause and confirm both sensor-driven movement and animation stop.
11. Resume and confirm the baseline prevents a sudden orientation jump.
12. Rotate the device to landscape and inspect whether the sensor axes still feel correct.
13. Test on a device without a rotation-vector sensor and confirm manual controls remain usable.
14. Insert the phone into the intended viewer and confirm left/right image routing.

---

# 14. Practical exercises

1. Change the panorama sphere radius from 50 to 20. Explain why the visual background should remain effectively at infinity as long as the camera stays inside it and the depth behaviour is correct.
2. Change stacks and slices from 36 to 72. Calculate the new vertex and index counts.
3. Remove the longitude offset and compare which campus building faces the initial view.
4. Change the panorama's horizontal wrap from GL_REPEAT to GL_CLAMP_TO_EDGE. Inspect the seam.
5. Remove glDepthMask(false) from the background draw and explain how it can interfere with later scene objects.
6. Change the gorilla alpha threshold from 0.1 to 0.5. Observe the effect on soft edges.
7. Disable blending and compare the result with alpha discard alone.
8. Move the gorilla plane closer to the viewer and compare occlusion.
9. Increase the red sphere's stacks and slices. Measure the geometry-size increase.
10. Move the primary light in front of the sphere and remove the fill light. Compare the Phong highlight.
11. Replace V = normalize(-vPosition) with a uniform eye-world-position calculation.
12. Change the avatar ellipse radii and vertical bob frequency.
13. Replace the current left/right camera aiming target with parallel view directions and compare the stereo result.
14. Use a different convergence plane and calculate the new frustum shift.
15. Test an odd screen width and calculate the two eye aspect ratios independently.
16. Add display-axis remapping for portrait and landscape sensor use.
17. Add an explicit FBO failure path and a shader program link-status check.
18. Run the scene using only touch controls on a device without a rotation-vector sensor.

---

# 15. Key takeaways

- A 360-degree equirectangular image can be displayed on the inside of a UV sphere to create a panoramic environment.
- The background sphere should not write depth when it is intended to sit behind every foreground object.
- A transparent image can be placed into a 3D scene by mapping it onto a quad.
- Alpha discard removes nearly transparent pixels; blending combines partially transparent pixels with the destination colour.
- A procedural sphere uses latitude/longitude sampling, normals and indexed triangles.
- Phong-style shading combines ambient, diffuse and specular terms.
- Model matrices allow each scene object to have independent position and rotation.
- A parametric phase can animate an avatar along a closed ellipse.
- A stereo scene is rendered twice, once per eye, and composited from two framebuffer textures.
- A rotation-vector sensor can control the view; Activity lifecycle callbacks must register and unregister the listener.
- Sensor values need a stable baseline and correct display-axis handling.
- The uploaded renderer uses shifted frustums but aims both eyes at a common screen-centre point, creating a toe-in component. Module 17 describes the pure parallel off-axis alternative.
- The saved Gradle report in the uploaded project records 44 passing unit tests; GPU and physical VR validation are separate.

The complete scene can be summarised as:

\[
\boxed{
\text{360° campus sphere}
+
\text{transparent gorilla quad}
+
\text{Phong sphere}
+
\text{animated avatar}
}
\]

rendered twice:

\[
\boxed{
\text{left-eye FBO}
+
\text{right-eye FBO}
\rightarrow
\text{side-by-side VR display}
}
\]

---

# 16. Official Android and graphics references

- [Android OpenGL ES guide](https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl)
- [Android GLSurfaceView reference](https://developer.android.com/reference/android/opengl/GLSurfaceView)
- [Android Matrix reference](https://developer.android.com/reference/android/opengl/Matrix)
- [Android SensorManager reference](https://developer.android.com/reference/android/hardware/SensorManager)
- [Android SensorEventListener reference](https://developer.android.com/reference/android/hardware/SensorEventListener)
- [Android motion sensors guide](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion)
- [OpenGL ES 2.0 texture upload](https://docs.gl/es2/glTexImage2D)
- [OpenGL ES 2.0 blend function](https://docs.gl/es2/glBlendFunc)
- [OpenGL ES 2.0 framebuffer status](https://docs.gl/es2/glCheckFramebufferStatus)
- [Khronos OpenGL ES registry](https://registry.khronos.org/OpenGL/index_es.php)

## Related modules

- [19 — Virtual Art Gallery and Grand Art Museum Capstones](../19-android-virtual-art-gallery-grand-museum/README.md)

- [15 — Interactive Virtual Globe: Touch, Pinch Zoom and Android Sensors](../15-opengl-es-virtual-globe-touch-and-sensors/README.md)
- [16 — OpenGL ES Framebuffers, Mirrors and Fading Reflections](../16-opengl-es-framebuffers-mirrors-fading-reflections/README.md)
- [17 — Binocular Vision and Off-axis Stereo Rendering](../17-opengl-es-binocular-vision-off-axis-stereo/README.md)
