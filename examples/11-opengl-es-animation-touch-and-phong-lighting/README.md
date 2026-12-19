# 11. Course 3 — Module 1: OpenGL ES Animation, Touch Interaction and Phong Lighting

This module begins the next course sequence and moves from constructing 3D geometry to **controlling, illuminating and inspecting it interactively**.

The uploaded material contains three related Android projects:

1. **Advanced Android MOOC Animation** — the baseline renderer and the prerequisite 3D object classes (Character A, Character S, Sphere and ArbitraryShape).
2. **Design Graphics with OpenGL — Rotate Object** — timer-driven rotation around both X and Y axes, plus the two-sphere/connector geometry used to motivate normal vectors.
3. **Design Graphics with OpenGL — Phong Reflection** — a sphere renderer that combines ambient, diffuse and specular lighting with distance attenuation.

The lecture screenshots add a touch-event implementation and the first point-light/diffuse-light shader stages. Those touch snippets are not present in the uploaded RotateObject ZIP, so this module provides a separately labelled, safer touch extension rather than pretending that it was part of that archive.

> **Visual guides:** [Animation and touch rotation](assets/animation-lighting/animation-and-touch.svg) · [Point versus directional light](assets/animation-lighting/point-vs-directional-light.svg) · [Diffuse reflection and surface normals](assets/animation-lighting/lambert-diffuse-and-normals.svg) · [Distance attenuation](assets/animation-lighting/light-attenuation.svg) · [Ambient, diffuse and Phong specular](assets/animation-lighting/phong-lighting-model.svg)
>
> **Source inventory:** [Project files and provenance](source-snapshots/README.md) · [File-by-file code walkthrough](source-snapshots/Code-Walkthrough.md) · [Touch rotation extension](source-snapshots/extensions/TouchRotationMyView.java) · [Corrected ES 2.0 lighting shaders](shader-reference/) · [CPU-side lighting equations](code-examples/LightingMath.java) · [Equation tests](code-examples/LightingMathTest.java)

---

# 1. What you should understand after this module

By the end, you should be able to explain, derive and implement:

- how an Android Activity creates a GLSurfaceView and connects it to a Renderer;
- how onSurfaceCreated, onSurfaceChanged and onDrawFrame divide GPU setup, viewport/projection setup and per-frame drawing;
- how a rotation angle becomes a model matrix;
- why a TimerTask can animate an object while GLSurfaceView uses RENDERMODE_WHEN_DIRTY;
- why timer updates, UI touch events and GL rendering must be coordinated across threads;
- how finger displacement in pixels maps into X- and Y-axis angular changes;
- what a point light is, why its direction varies from one surface point to another, and why distance changes its intensity;
- how a directional diffuse light uses the dot product between a unit light vector and a unit surface normal;
- how to use the attenuation model 1 / (a + bd + cd²);
- how to calculate a flat-triangle normal using a cross product and a sphere normal using its centre-to-surface direction;
- how ambient illumination, diffuse reflection and Phong specular reflection combine;
- what the vertex shader should calculate, what the fragment shader should combine, and why all positions and directions must use a consistent coordinate space.

This is not merely a set of shader definitions. The goal is to understand the entire path from a finger movement or a light position to the pixels finally written to the Android surface.

---

# 2. Archive provenance and the three project stages

The uploaded ZIPs are independent Android Studio projects with different Java package names. Their code is therefore preserved in separate folders.

| Project archive | Package | Main contribution |
|---|---|---|
| Advanced-Android-MOOC-Animation-master.zip | com.bennyplo.animation | Baseline Activity, GLSurfaceView, Renderer, Character A/S, Sphere and ArbitraryShape |
| DesignGraphicswithOpenGLRotateObject.zip | com.bennyplo.designgraphicswithopenglrotateobject | Timer-driven dual-axis rotation and arbitrary two-sphere/connector geometry |
| DesignGraphicswithOpenGLPhongReflection.zip | com.bennyplo.designgraphicswithopenglphongreflection | Sphere vertex normals, point-light direction, polynomial attenuation, ambient, diffuse and specular lighting |

The exact Kotlin/Java source snapshots are kept under source-snapshots/. Generated build directories, IDE metadata, Gradle caches and compiled APKs are not copied into the learning repository.

## 2.1 Why the sequence matters

The projects represent a progression:

~~~text
Previously learned geometry
(Character A / Character S / sphere / arbitrary shape)
                       |
                       v
           Static model rendered by GLES
                       |
                       v
         Add a model rotation angle
                       |
                       v
         Update angle periodically
                       |
                       v
        Add X-axis and Y-axis control
                       |
                       v
          Convert touch motion to angles
                       |
                       v
             Add surface normals
                       |
                       v
       Calculate the direction to a light
                       |
                       v
     Add distance attenuation and Lambert
                       |
                       v
          Add ambient illumination
                       |
                       v
       Add Phong specular reflection
~~~

Animation changes the object's pose. Touch changes the pose according to user input. Lighting changes the color/intensity of the surface according to its geometry and the virtual illumination model. These are three different systems, even though they all influence the final image.

---

# 3. Android/OpenGL architecture: who owns what?

The basic application structure is:

~~~text
MainActivity
  |
  |-- creates MyView
  |-- installs MyView as the Activity content
  |
  v
MyView extends GLSurfaceView
  |
  |-- requests an EGL/OpenGL ES context
  |-- creates MyRenderer
  |-- calls setRenderer()
  |-- selects WHEN_DIRTY or CONTINUOUSLY
  |-- receives touch events (in the interactive version)
  |
  v
MyRenderer implements GLSurfaceView.Renderer
  |
  |-- onSurfaceCreated(): initialize GL resources/state
  |-- onSurfaceChanged(): viewport and projection
  |-- onDrawFrame(): clear, transforms, draw objects
  |
  v
Shape class (CharacterA / ArbitaryShape / Sphere)
  |
  |-- constructs vertex, normal, color and index data
  |-- creates NIO buffers
  |-- compiles/links its shader program
  |-- binds attributes and uniforms
  |-- calls glDrawElements()
  |
  v
OpenGL ES pipeline -> rasterized fragments -> framebuffer
~~~

## 3.1 MainActivity

The uploaded Activity creates the custom GL view:

~~~java
GLView = new MyView(this);
setContentView(GLView);
~~~

It also applies immersive/full-screen system UI flags. The Activity owns Android window/navigation concerns. It should not calculate sphere vertices or issue glDrawElements calls.

## 3.2 MyView

The view is responsible for creating the OpenGL ES context and attaching the renderer:

~~~java
setEGLContextClientVersion(2);
mRenderer = new MyRenderer();
setRenderer(mRenderer);
setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
~~~

The first line requests an OpenGL ES 2.0 context. The render-mode line says that a new frame is not drawn continuously. A frame is drawn when the application requests it, for example after a timer update or a touch movement.

That is an event-driven rendering strategy.

## 3.3 MyRenderer callbacks

| Callback | Responsibility | Typical operations |
|---|---|---|
| onSurfaceCreated | The GL context/surface is ready | Clear colour, depth-test state, shader/program/buffer creation |
| onSurfaceChanged | Surface dimensions changed | glViewport, aspect ratio, projection matrix |
| onDrawFrame | Render one frame | Clear buffers, build model/view/projection, upload uniforms, draw meshes |

A GL context may be recreated after lifecycle or surface events. GPU handles belong to a particular context. If the context is recreated, shader programs and GPU buffers must be rebuilt.

The supplied examples create some GL objects inside their shape constructors. Since those constructors are called from onSurfaceCreated, they normally run on the GL thread in these samples. A more scalable application would make that ownership explicit and keep all GL calls inside the renderer lifecycle.

---

# 4. The scene transformation pipeline

A 3D model vertex starts in object/local coordinates. It is transformed into world/model space, then camera/view space, then clip space.

The standard transform is:

\[
p_{clip}=PVMp_{object}
\]

where:

- M is the model matrix;
- V is the view matrix;
- P is the projection matrix.

The uploaded renderer calculates the intermediate model-view matrix:

\[
MV=VM
\]

and then:

\[
MVP=P(MV)
\]

In code, this appears as:

~~~java
Matrix.multiplyMM(mMVMatrix, 0, mViewMatrix, 0, mModelMatrix, 0);
Matrix.multiplyMM(mMVPMatrix, 0, mProjectionMatrix, 0, mMVMatrix, 0);
~~~

The order is important. Matrix multiplication is not commutative. Reversing two rotations changes the final pose.

## 4.1 Camera and projection

The renderer sets the camera with:

~~~java
Matrix.setLookAtM(
    mViewMatrix, 0,
    0f, 0f, 1f,     // camera position
    0f, 0f, 0f,     // target
    0f, 1f, 0f      // up direction
);
~~~

The camera is at (0,0,1), looks toward the origin and uses positive Y as its up vector.

The surface callback derives the width/height ratio and builds a frustum:

~~~java
float ratio = (float) width / height;
Matrix.frustumM(
    mProjectionMatrix, 0,
    -ratio, ratio,
    -1f, 1f,
    1f, 8f
);
~~~

The near and far clipping distances are 1 and 8. The model must be placed inside this visible depth range after view transformation.

Production code should guard height against zero before division and should decide whether its horizontal bounds should be aspect-scaled or its vertical bounds should be adjusted. The current code uses the viewport ratio to keep the horizontal viewing span proportional to the aspect ratio.

---

# 5. Animation: move the angle, not the vertices

A rotating rigid object does not require recomputing every vertex. Its mesh remains unchanged; only the model transformation changes.

The renderer stores an angle:

~~~java
private float mAngle;
~~~

Then creates a Y-axis rotation matrix:

~~~java
Matrix.setRotateM(
    mRotationMatrix,
    0,
    mAngle,
    0f, 1f, 0f
);
~~~

The parameters are:

- destination matrix;
- offset into the destination array;
- angle in degrees;
- X, Y and Z components of the rotation axis.

For rotation around Y, the axis is (0,1,0). For X, it is (1,0,0). For Z, it is (0,0,1).

The renderer exposes a setter:

~~~java
public void setAngle(float angle) {
    mAngle = angle;
}
~~~

The setter separates animation state from drawing. The view/timer decides the new angle; the renderer consumes it when drawing the next frame.

## 5.1 TimerTask-driven animation

The RotateObject project uses a Timer and TimerTask in MyView:

~~~java
timer = new Timer();

TimerTask task = new TimerTask() {
    float pxangle = 0;
    float pyangle = 90;

    @Override
    public void run() {
        pyangle += 1;
        if (pyangle >= 360) pyangle = 0;

        pxangle++;
        if (pxangle >= 360) pxangle = 0;

        mRenderer.setXAngle(pxangle);
        mRenderer.setYAngle(pyangle);
        requestRender();
    }
};

timer.scheduleAtFixedRate(task, 0, 10);
~~~

The update interval is 10 milliseconds:

\[
f_{timer}=\frac{1000\text{ ms}}{10\text{ ms}}=100\text{ updates/s}
\]

The angle advances by one degree for each timer tick. Therefore the nominal angular speed is:

\[
100\frac{\text{degrees}}{\text{second}}
\]

A full revolution takes approximately:

\[
T=\frac{360^\circ}{100^\circ/s}=3.6s
\]

This is a *nominal update rate*, not a promise that the display presents 100 unique frames each second. The device display may refresh at 60 Hz, 90 Hz, 120 Hz or another supported rate. Rendering may skip intermediate timer states.

## 5.2 Why RENDERMODE_WHEN_DIRTY is useful here

The view uses:

~~~java
setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
~~~

The timer changes the angle and calls:

~~~java
requestRender();
~~~

This combination means:

1. the object does not redraw while its state is unchanged;
2. the timer modifies the desired angle;
3. requestRender schedules a new frame;
4. the GL thread reads the current angle and draws the object.

This avoids continuously rendering when nothing is changing.

The alternative RENDERMODE_CONTINUOUSLY asks GLSurfaceView to draw frames continuously. If that mode is selected, calling requestRender on every timer tick is generally unnecessary.

## 5.3 Timer-based animation has a limitation

The supplied TimerTask increments by a fixed amount per callback. If the timer is delayed, the object's speed depends on callback timing. If the timer is scheduled at a fixed rate, delayed callbacks may also attempt to catch up.

A more robust animation uses elapsed time:

\[
\Delta t=t_{now}-t_{previous}
\]

\[
\theta_{new}=\theta_{old}+\omega\Delta t
\]

where \(\omega\) is the angular velocity in degrees per second. This makes rotation speed independent of frame-rate variation.

The timer in the uploaded project also writes mXAngle/mYAngle from a Timer thread while onDrawFrame reads them on the GL thread. This is a data race. The safer pattern is to submit changes to the GL thread with queueEvent, or move the animation clock/state update entirely into the renderer.

---

# 6. Dual-axis rotation and matrix composition

The RotateObject renderer stores:

~~~java
private float mYAngle = 0;
private float mXAngle = 0;
~~~

It creates separate matrices:

~~~java
Matrix.setRotateM(mRotationMatrixY, 0, mYAngle, 0f, 1f, 0f);
Matrix.setRotateM(mRotationMatrixX, 0, mXAngle, 1f, 0f, 0f);
~~~

The uploaded source names the variables mRotationMatrix2 and mRotationMatrix, but the important point is that they are separate matrices for two independent axes.

The source then builds the model transform by translating the object to Z = −5 and multiplying Y and X rotations:

~~~java
Matrix.translateM(mModelMatrix, 0, 0f, 0f, -5f);
Matrix.multiplyMM(mModelMatrix, 0, mModelMatrix, 0, mRotationMatrixY, 0);
Matrix.multiplyMM(mModelMatrix, 0, mModelMatrix, 0, mRotationMatrixX, 0);
~~~

The resulting matrix is:

\[
M=T R_y R_x
\]

With column-vector convention, the rightmost transform acts on a point first. Thus the local point is X-rotated, then Y-rotated, then translated.

A shape that is symmetric around Y may look unchanged when only Y rotation is applied. X or Z rotation reveals the depth and cross-section that a front-facing view hides.

![Two-axis rotation and touch interaction](assets/animation-lighting/animation-and-touch.svg)

---

# 7. Touch interaction: convert pixels into degrees

A touchscreen reports screen coordinates, usually in pixels. OpenGL rotation expects an angle. The application needs a scale mapping.

The lecture uses:

~~~java
private static final float TOUCH_SCALE_FACTOR = 180.0f / 320;
private float mPreviousX;
private float mPreviousY;
~~~

The scale factor is:

\[
s=\frac{180^\circ}{320\text{ px}}=0.5625^\circ/\text{px}
\]

If the finger moves 8 px horizontally:

\[
\Delta\theta_y=8(0.5625)=4.5^\circ
\]

If it moves 6 px vertically:

\[
\Delta\theta_x=6(0.5625)=3.375^\circ
\]

The usual mapping is:

\[
\theta_y \leftarrow \theta_y+\Delta x\cdot s
\]

\[
\theta_x \leftarrow \theta_x+\Delta y\cdot s
\]

The horizontal movement controls Y rotation because a horizontal drag makes the object turn left/right. Vertical movement controls X rotation because it tilts the object up/down.

## 7.1 The lecture's quadrant direction adjustment

The screenshot additionally flips the sign based on which half of the screen receives the touch:

~~~java
if (y < getHeight() / 2) dx = -dx;
if (x < getWidth() / 2) dy = -dy;
~~~

This makes the direction feel dependent on the finger's position around the screen, but it is not a true virtual-trackball calculation. A simple drag controller can use a consistent sign. A virtual trackball/arcball maps touch positions onto a virtual sphere and derives a 3D rotation from the two mapped vectors.

The extension included in this module uses consistent drag deltas and correctly handles ACTION_DOWN, ACTION_MOVE, ACTION_UP, ACTION_CANCEL and pointer changes. It is labelled as a recommended implementation, not as a source file from the ZIP.

## 7.2 Correct event sequence

1. ACTION_DOWN records the starting pointer and coordinates.
2. ACTION_MOVE finds the tracked pointer and computes dx/dy.
3. The view converts dx/dy into angular changes.
4. The renderer angle values are updated on the GL thread.
5. requestRender schedules the next frame.
6. Previous coordinates are replaced by the current coordinates.
7. ACTION_UP/CANCEL releases the tracked pointer.

Using ACTION_DOWN to initialise previous coordinates prevents a large artificial jump on the first movement. Tracking pointer IDs prevents an accidental coordinate jump when a second finger is added or lifted.

## 7.3 Thread ownership

Touch callbacks run on the UI thread. OpenGL drawing runs on GLSurfaceView's GL thread. Do not perform GLES calls directly inside onTouchEvent.

The extension calls queueEvent to hand off the updated angles:

~~~java
queueEvent(() -> {
    renderer.setXAngle(nextXAngle);
    renderer.setYAngle(nextYAngle);
});
requestRender();
~~~

This schedules the renderer-state mutation on the GL thread. The view still owns the input gesture, and the renderer still owns its render state.

---

# 8. Point light: illumination depends on distance

A point light is described by a position:

\[
P_L=(x_L,y_L,z_L)
\]

A surface point is:

\[
P=(x,y,z)
\]

The vector from the surface point toward the light is:

\[
\vec{L}_{raw}=P_L-P
\]

The distance is:

\[
d=\|\vec{L}_{raw}\|
\]

The unit direction is:

\[
L=\frac{P_L-P}{\|P_L-P\|}
\]

A point light emits in all directions. Each vertex of the object sees a different direction and usually a different distance to the light source.

## 8.1 Inverse-square falloff

For an ideal point source in free space, irradiance decreases with the square of the distance:

\[
I(d)=\frac{I_0}{d^2}
\]

The lecture example uses 10 as the source intensity:

~~~glsl
float distFromLight = distance(uPointLightingLocation, mvPosition.xyz);
float pointLightWeighting = 10.0 / (distFromLight * distFromLight);
~~~

This is a distance-only brightness term. By itself it does not account for the direction a surface faces. A surface on the back of a sphere may still receive this scalar value even though it should not receive direct diffuse illumination from a light in front.

A more complete diffuse point-light model multiplies attenuation by Lambert's cosine term.

To avoid division by zero in an implementation, clamp the squared distance or denominator to a small positive epsilon.

![Point light versus directional light](assets/animation-lighting/point-vs-directional-light.svg)

---

# 9. Diffuse reflection: Lambert's cosine law

Diffuse reflection models a matte surface. The amount of direct light received depends on the angle between the surface normal and the direction toward the light.

Let:

- N be the unit surface normal;
- L be the unit vector from the surface point toward the light;
- theta be the angle between N and L;
- kd be the diffuse reflection coefficient;
- Ld be the diffuse light colour.

For unit vectors:

\[
N\cdot L=\cos(\theta)
\]

The diffuse term is:

\[
I_d=k_dL_d\max(N\cdot L,0)
\]

The clamp is essential:

- if theta = 0 degrees, the surface faces the light and the dot product is +1;
- if theta = 90 degrees, the light grazes the surface and the diffuse term is 0;
- if theta is greater than 90 degrees, the light is behind the surface and the diffuse term must not become negative.

A value of −0.5 must not make a surface emit negative light. This is why max(dot(N,L), 0.0) appears in the shader.

## 9.1 Point light and directional light are related, but not identical

**Point light:** the source has a finite position. L is computed separately for each surface point using P_L − P, and attenuation depends on distance.

**Directional light:** the light is treated as infinitely far away. All surface points use the same direction vector. There is no distance attenuation across the object.

In both cases the Lambert diffuse response uses max(dot(N,L),0). The point-versus-directional distinction concerns how L and distance are defined.

## 9.2 Light-direction convention

The equations above define L as the vector *from the surface toward the light*. If a variable instead stores the direction in which light rays travel (from the light toward the surface), the shader must negate that vector before calculating N dot L.

A frequent lighting bug is to use the correct dot-product equation with the opposite vector convention.

![Lambert diffuse reflection and the surface normal](assets/animation-lighting/lambert-diffuse-and-normals.svg)

---

# 10. Distance attenuation: constant, linear and quadratic terms

The lecture first introduces inverse-distance attenuation and then adds coefficients to control the falloff:

\[
A(d)=\frac{1}{a+bd+cd^2}
\]

where:

- a is the constant attenuation term;
- b controls the linear-distance contribution;
- c controls the quadratic-distance contribution;
- d is distance from the light to the surface point.

The coefficients are not the light colour. They control how quickly the contribution fades with distance.

The uploaded Phong Sphere.java sets:

~~~java
attenuation[0] = 1f;
attenuation[1] = 0.14f;
attenuation[2] = 0.07f;
~~~

The shader computes:

~~~glsl
float attenuation = 1.0 / (
    uAttenuation.x
    + uAttenuation.y * distance
    + uAttenuation.z * distance * distance
);
~~~

The video/screenshot examples illustrate other coefficient settings as well. These should be treated as tunable values, not as a single universal set.

## 10.1 Why the constant term matters

If a=b=c=0, the denominator is zero. A positive constant term prevents that case and keeps the intensity finite near the light source.

A practical renderer should still clamp the denominator:

\[
A(d)=\frac{1}{\max(a+bd+cd^2,\epsilon)}
\]

## 10.2 Combining attenuation and diffuse reflection

For a point source, a useful diffuse contribution is:

\[
I_{diffuse}=k_dL_dA(d)\max(N\cdot L,0)
\]

The dot product handles orientation; attenuation handles distance. They describe different physical effects.

![Light intensity decreases with distance under polynomial attenuation](assets/animation-lighting/light-attenuation.svg)

---

# 11. Surface normals: how does a surface know which way it faces?

A normal is a direction perpendicular to a surface. It determines how much direct light the surface receives and how the specular highlight is reflected.

## 11.1 Normal of a triangle

Given triangle vertices P1, P2 and P3:

\[
u=P_2-P_1
\]

\[
v=P_3-P_1
\]

The unnormalised face normal is:

\[
n=u\times v
\]

The unit normal is:

\[
N=\frac{n}{\|n\|}
\]

The cross-product order controls the direction. Swapping u and v reverses the normal. This is tied to triangle winding (clockwise versus counter-clockwise when viewed from outside).

A degenerate triangle has zero area and therefore a zero cross product. A robust mesh builder should reject or handle it before dividing by its length.

## 11.2 Normal of a sphere

For a sphere centred at C, a point P on the surface has outward normal:

\[
N=\frac{P-C}{r}
\]

For a sphere centred at the origin and radius r:

\[
N=\frac{P}{r}
\]

The uploaded Sphere.java generates the unit radial direction directly:

~~~java
normal[normIndex++] = (float) x;
normal[normIndex++] = (float) y;
normal[normIndex++] = (float) z;
~~~

Since x²+y²+z² = 1 for the unit sphere parameterisation, this is already a unit normal.

## 11.3 Normal of an arbitrary connector

The lecture's arbitrary object joins two spheres using connector/ring surfaces. It is tempting to copy the position into a normal array, but that is only valid for a sphere centred at the origin (or after subtracting the correct sphere centre and normalising).

For a general connector, calculate a normal from its actual local geometry or derive the analytic normal from the surface parameterisation. A cone/frustum side normal is not generally equal to the vertex position because the surface has a non-zero axial slope.

The RotateObject archive writes some normal arrays using the translated vertex coordinates, including the vertical offset. Those arrays are useful for studying the intended data layout, but the values are not geometrically correct normals for all translated sphere and connector vertices.

### 11.3.1 How the uploaded ArbitraryShape creates its connector

The RotateObject archive calls createSphere(2, 30, 30), then sets dist = 3. The same latitude/longitude parameterisation generates two sphere surfaces:

\[
P_{upper}=(2x,\;2y+3,\;2z)
\]

\[
P_{lower}=(2x,\;2y-3,\;2z)
\]

The sphere centres are therefore (0,3,0) and (0,−3,0). Each surface has:

\[
(30+1)(30+1)=961\text{ vertices}
\]

and:

\[
30\cdot30\cdot6=5400\text{ indices}
\]

The index count is six because each grid cell is a quad split into two triangles.

The source also extracts four circular vertex rings while it is generating the sphere coordinates:

| Ring group | Source condition | Y-coordinate construction | Purpose |
|---|---|---|---|
| 0 | upper sphere row 20 | 2y + 3 | upper sphere connector boundary |
| 1 | row 15 | y + 0.2·dist | upper-middle connector section |
| 2 | row 10 | y − 0.1·dist | lower-middle connector section |
| 3 | lower sphere row 20 | −2y − 3 | lower sphere connector boundary |

For each ring group, the loop stores 31 points (one for each longitude including the duplicated seam point). Four groups therefore contain 124 connector vertices.

The connector index builder joins each adjacent ring pair. Every longitudinal segment forms one quad, split into two triangles. There are three ring-to-ring bands:

\[
3\cdot30\cdot2=180\text{ triangles}
\]

\[
180\cdot3=540\text{ indices}
\]

This is a useful procedural-mesh strategy: first sample cross-section loops, then bridge adjacent loops with indexed triangle strips/quads.

The source separately stores positions, colors and a normal-like array for each object section. The draw method binds the corresponding position/color buffer and draws the sphere, second sphere and connector in separate calls.

**Normal caveat:** the uploaded code fills several normal values from the vertex positions, including their vertical offsets. For a translated sphere, the outward normal should be calculated relative to that sphere's centre, not relative to the world origin. For the connector's ring surfaces, normals should be derived from the connector geometry/parameterisation. The normal arrays are not actually consumed by this version's shader: its vertex shader only passes vertex position/color and its fragment shader writes the colour directly.

## 11.4 Normal buffers must match vertex buffers

If a vertex buffer contains N vertices, its normal buffer must contain N three-component normals in the same vertex order:

~~~text
Position buffer: P0, P1, P2, ... PN-1
Normal buffer:   N0, N1, N2, ... NN-1
Color buffer:    C0, C1, C2, ... CN-1
Index buffer:    references vertex records by integer index
~~~

The renderer can bind a different normal buffer before drawing each section of a composite object, but each buffer must correspond exactly to that section's currently bound vertex buffer.

![Triangle cross product and sphere radial normal](assets/animation-lighting/lambert-diffuse-and-normals.svg)

---

# 12. Ambient illumination

Diffuse light only contributes when a surface faces the light. In a scene with only direct diffuse illumination, parts turned away from the light can become completely black.

Ambient illumination approximates light scattered throughout the environment:

\[
I_a=k_aL_a
\]

where:

- ka is the ambient reflection coefficient;
- La is the ambient light colour/intensity.

Ambient light has no per-fragment direction in this simple model. It provides a uniform base illumination.

The lecture describes an example ambient value of about (0.3,0.3,0.3). The uploaded Phong Sphere.java sends:

~~~java
GLES32.glUniform3f(uAmbientColorHandle, 0.6f, 0.6f, 0.6f);
~~~

These are different example settings. Increasing ambient intensity brightens surfaces that receive little direct illumination, but too much ambient light removes contrast and makes the object appear flat.

The fragment shader multiplies the vertex material colour by ambient intensity:

\[
C_{ambient}=C_{material}\odot L_a
\]

where the component-wise product is applied to RGB.

Ambient lighting in this classic model is an approximation. It is not a physically accurate simulation of indirect bounce lighting.

---

# 13. Specular reflection: Phong highlight

Diffuse illumination describes the broad matte response. Specular reflection adds a concentrated highlight that makes a surface appear glossy.

The uploaded Phong Sphere.java uses a reflected-light vector:

\[
R=\operatorname{reflect}(-L,N)
\]

and a view/eye direction:

\[
V=\operatorname{normalize}(P_{camera}-P)
\]

If the camera is at the origin of eye space, V can be calculated as normalize(−P_eye).

The Phong specular weight is:

\[
I_s=k_s\max(R\cdot V,0)^p
\]

where:

- ks is specular strength;
- p is the material shininess exponent;
- p small: broad, soft highlight;
- p large: narrow, concentrated highlight.

The source sets:

~~~java
specularcolor[0] = 1f;
specularcolor[1] = 1f;
specularcolor[2] = 1f;
specularcolor[3] = 1f;
MaterialShininess = 10f;
~~~

A white specular colour means the highlight is white even when the sphere's base vertex colour is red. The shininess exponent 10 produces a relatively broad highlight.

The Phong model used here is not a mirror reflection or environment map. It is a local lighting approximation that adds a specular lobe to the surface colour.

## 13.1 Phong versus Blinn–Phong

Module 10 introduced Blinn–Phong for the AGENTIC CLASSROOM logo. This module's uploaded Phong Sphere.java uses the reflection-vector form.

**Phong:**

\[
R=\operatorname{reflect}(-L,N),\quad
I_s\propto\max(R\cdot V,0)^p
\]

**Blinn–Phong:**

\[
H=\operatorname{normalize}(L+V),\quad
I_s\propto\max(N\cdot H,0)^p
\]

Both are classic empirical shading models. Blinn–Phong uses the halfway vector and is often convenient for real-time shading; Phong compares the reflected light direction with the view direction.

![Ambient, diffuse and Phong specular contributions](assets/animation-lighting/phong-lighting-model.svg)

---

# 14. Putting the lighting terms together

The complete classic lighting approximation used by the uploaded shader can be understood as:

\[
C_{final}=C_{ambient}+C_{diffuse}+C_{specular}
\]

A more explicit form is:

\[
C_{final}=
C_m\odot L_a
+
C_dA(d)\max(N\cdot L,0)
+
C_sA(d)\max(R\cdot V,0)^p
\]

where C_m is the material colour, C_d is the diffuse-light colour, C_s is the specular-light colour and A(d) is the distance attenuation.

The stages are:

1. transform the vertex position;
2. transform its normal into the same coordinate space;
3. find the vector from the surface point to the point light;
4. normalise the light direction;
5. calculate distance and attenuation;
6. calculate the diffuse dot product;
7. calculate the reflection and view directions;
8. calculate the specular exponent;
9. pass material and lighting terms to the fragment stage;
10. combine ambient, diffuse and specular values into the fragment colour.

In the uploaded shader, lighting weights are calculated in the vertex shader and interpolated across each triangle. This is Gouraud-style per-vertex lighting. A modern alternative is to pass eye-space position, normal and material data to the fragment shader and calculate the lighting per fragment (Phong shading). Per-fragment lighting usually gives better specular highlights, especially on large triangles.

---

# 15. Shader data flow and a coordinate-space correction

The uploaded Sphere.java uses attributes:

- aVertexPosition — XYZ position;
- aVertexNormal — XYZ normal;
- aVertexColor — RGBA material/vertex colour.

It uses uniforms for:

- uMVPMatrix — model-view-projection transform;
- uLightSourceLocation — point light position;
- uAmbientColor — ambient RGB;
- uDiffuseColor — diffuse RGBA;
- uAttenuation — a, b and c coefficients;
- uSpecularColor — specular RGBA;
- uMaterialShininess — specular exponent.

The vertex shader calculates diffuse and specular weights; the fragment shader multiplies them by their light colours and adds the ambient term.

## 15.1 Important defect in the uploaded shader

The archive uses the MVP matrix to calculate lighting position:

~~~glsl
vec4 mvPosition = uMVPMatrix * vec4(aVertexPosition, 1.0);
~~~

It also transforms normals with:

~~~glsl
vec3 transformedNormal =
    normalize((uMVPMatrix * vec4(aVertexNormal, 0.0)).xyz);
~~~

This is not the correct general lighting transform.

- MVP includes projection. Lighting vectors should not be calculated in projected clip space.
- A normal is not transformed like a point or an ordinary direction under a general model transform.
- The light position and eye direction must be expressed in the same coordinate space as the surface point.

A correct pipeline uses:

\[
P_{eye}=VM P_{object}
\]

\[
N_{eye}=\operatorname{normalize}((VM)^{-T}N_{object})
\]

\[
P_{clip}=P P_{eye}
\]

The supplied shader-reference folder contains an ES 2.0-compatible corrected version that separates uModelViewMatrix, uMVPMatrix and uNormalMatrix. Use it as the engineering reference; the original ZIP snapshot remains unchanged so the lesson can compare original and corrected code.

---

# 16. The point-light and diffuse-light examples in sequence

The screenshots show the course progressing through several versions of the shader.

## Stage 1 — Distance-only point light

- Add uPointLightingLocation.
- Calculate the distance from the light to each vertex.
- Use source intensity divided by squared distance.
- Pass the scalar intensity from the vertex shader to the fragment shader.
- Multiply the surface colour by the intensity.

This demonstrates that a point source's influence decreases with distance, but does not yet handle which direction the surface faces.

## Stage 2 — Lambert diffuse lighting

- Add a normal attribute.
- Calculate the light direction from the surface point to the light.
- Normalise both vectors.
- Use max(dot(N,L),0).
- Multiply by the diffuse-light colour.

Now a surface facing away from the light no longer receives direct diffuse illumination.

## Stage 3 — Attenuated diffuse lighting

- Calculate the point-to-light distance.
- Use the constant, linear and quadratic coefficients.
- Multiply Lambert diffuse by attenuation.

This combines surface orientation and distance falloff.

## Stage 4 — Ambient illumination

- Add a uniform ambient RGB value.
- Multiply it by the material colour.
- Add the result to diffuse illumination.

This prevents surfaces outside the direct light from becoming completely black.

## Stage 5 — Phong specular reflection

- Add specular light colour.
- Add material shininess.
- Calculate the eye/view direction.
- Reflect the negative light direction around the normal.
- Raise the clamped reflection/view dot product to the shininess exponent.
- Add the specular contribution.

The uploaded Phong Sphere.java contains stages 3–5 in one shader.

---

# 17. Libraries, classes and data structures

| API / data structure | Why it is used |
|---|---|
| Activity | Owns the Android screen/window and creates the GL view |
| GLSurfaceView | Owns EGL surface integration and the GL rendering thread |
| GLSurfaceView.Renderer | Defines surface creation, resize and frame callbacks |
| GLES20 / GLES32 | Shader, program, buffer binding, uniforms and draw calls |
| android.opengl.Matrix | Creates rotation, translation, view, projection and MVP matrices |
| MotionEvent | Reports pointer action, position and pointer identity |
| Timer / TimerTask | Uploaded periodic animation mechanism |
| float[] | Compact position, normal, colour, matrix and light-coefficient data |
| int[] / IntBuffer | 32-bit element indices in the uploaded projects |
| ByteBuffer.allocateDirect | Allocates native-facing direct memory for GPU attributes/indices |
| FloatBuffer | Provides typed access to the packed float arrays |
| Math.sin / Math.cos | Evaluates latitude/longitude sphere coordinates |
| LightingMath | CPU-side, testable inverse-square, attenuation, Lambert and Phong equations |
| JUnit 4 | Verifies numerical lighting examples without requiring a GL context |
| Arrays.copyOf | Trims oversized temporary arrays to the number of generated values |

No 3D game engine is used. The source explicitly builds the geometry and shaders.

## 17.1 Why direct NIO buffers?

OpenGL consumes contiguous attribute/index data. Java arrays are managed by the runtime and are not necessarily stored in memory suitable for a native graphics call.

The common pattern is:

~~~java
ByteBuffer bytes = ByteBuffer.allocateDirect(values.length * 4);
bytes.order(ByteOrder.nativeOrder());
FloatBuffer buffer = bytes.asFloatBuffer();
buffer.put(values);
buffer.position(0);
~~~

Each float occupies 4 bytes. Setting native byte order makes the representation match the platform's native convention. Setting position back to zero makes the next native read begin at the first element.

The Phong Sphere.java uses a heap IntBuffer for indices. A robust implementation should use a direct ByteBuffer-backed IntBuffer (or a ShortBuffer if using 16-bit indices).


## 17.1 CPU-side equation helpers and tests

The module includes code-examples/LightingMath.java. It separates the small mathematical equations from Android and GLES so they can be tested without creating an EGL context.

| Method | Calculation | Why it exists |
|---|---|---|
| inverseSquareWeight(d, I0) | I0 / max(d², ε) | Demonstrates the distance-only point-source stage |
| attenuation(d, a, b, c) | 1 / max(a + bd + cd², ε) | Implements the tunable falloff curve |
| lambertDiffuse(N, L) | max(normalize(N) · normalize(L), 0) | Tests orientation-dependent diffuse response |
| phongSpecular(N, L, V, p) | max(reflect(−L,N) · V, 0)^p | Tests the Phong highlight lobe |
| normalize3(v) | v / ||v|| | Ensures dot products use unit directions |

LightingMathTest.java checks representative aligned/back-facing vectors, distance falloff and a maximum Phong highlight. These are CPU-side formula tests, not GPU screenshot or Android instrumentation tests.

---

# 18. Source-level audit: what is correct, what needs care

The source snapshots are preserved as uploaded. These are the findings a graphics engineer should notice before extending the projects.

## 18.1 Context version and index type mismatch

The projects call:

~~~java
setEGLContextClientVersion(2);
~~~

but use GLES32 APIs and draw with:

~~~java
GLES32.GL_UNSIGNED_INT
~~~

OpenGL ES 2.0 element indices support unsigned byte and unsigned short. Unsigned-int element indices are part of OpenGL ES 3.0. This means the code's stated ES 2.0 context does not match its 32-bit index format.

Choose one approach:

1. Keep ES 2.0: use GLES20-compatible APIs and convert indices to unsigned 16-bit ShortBuffer, ensuring the vertex/index range fits.
2. Use ES 3.0 or later: request an ES 3 context, verify device support, and use the 32-bit index path intentionally.

Do not assume that importing GLES32 automatically creates a 3.2 context.

## 18.2 Point-light coordinate-space bug

The uploaded Phong shader calculates mvPosition using uMVPMatrix. That mixes projection into the lighting calculation. Use model-view space for position, a normal matrix for normals, and projection only for gl_Position.

## 18.3 Incorrect normal transformation

The normal is multiplied by the 4×4 MVP matrix. Under non-uniform scaling this does not preserve perpendicularity. Use the inverse-transpose of the model-view 3×3 linear transform.

For rotations and uniform scaling, simpler transforms may look acceptable, but the general rule is the inverse-transpose normal matrix.

## 18.4 Normal arrays for the arbitrary shape

The RotateObject ArbitaryShape class constructs normal arrays for two sphere sections and connector/ring sections. It derives several entries from translated or scaled vertex coordinates.

For a sphere translated along Y, subtract the sphere's centre before normalising. For a connector that is not spherical, calculate normals from the surface's geometry. A point's position vector is not a universal surface-normal formula.

## 18.5 The RotateObject arbitrary-shape shader is not the Phong shader

The RotateObject archive declares normal buffers and computes normal-like arrays, but its fragment shader writes vColor directly. It does not actually bind the normal attribute or compute the lighting shown later in the course.

The PhongReflection archive is a later, separate implementation: it binds aVertexNormal and combines ambient, diffuse, attenuation and specular calculations.

This distinction is important when reading the source code. The existence of a normal array by itself does not mean the object is lit.

## 18.6 Attribute component count

In Phong Sphere.java, aVertexColor is declared as vec4 and initially bound with four components, but the draw method later rebinds the attribute with COORDS_PER_VERTEX (3). The final alpha component then uses the OpenGL default value rather than the stored vertex alpha.

The RGB result may still look acceptable because alpha defaults to 1 for a missing fourth component, but the code is inconsistent. Bind aVertexColor with COLOR_PER_VERTEX (4) every time.

## 18.7 Index buffer storage

The uploaded Phong Sphere.java uses IntBuffer.allocate(), which creates a heap buffer. Prefer a direct ByteBuffer-backed IntBuffer when passing index data into GLES. Also make the buffer type consistent with the requested GL index type.

## 18.8 Shader compile/link validation

The sample loadShader() compiles source but does not inspect GL_COMPILE_STATUS or the shader info log. Program linking similarly omits GL_LINK_STATUS checks.

A robust renderer should fail early with the complete shader/program log. Otherwise a typo or unsupported GLSL expression can leave a blank surface with little diagnostic information.

## 18.9 Timer lifecycle and concurrency

The RotateObject MyView starts a Timer in its constructor but does not cancel it in an Activity pause/detach lifecycle method in the supplied snapshot. It also modifies renderer angles from the timer thread while the GL thread reads them.

Fix these by:
- owning timer start/stop in lifecycle-aware methods;
- cancelling the Timer when the view is detached or paused;
- mutating renderer state with queueEvent;
- using elapsed time to calculate angular displacement;
- keeping the render mode consistent with the animation strategy.

## 18.10 Fixed-size temporary arrays

The geometry generators allocate arrays of 65,535 entries, then trim them using Arrays.copyOf. This works for the selected resolution but makes the memory limit implicit and can overflow when tessellation increases.

Calculate capacity from the parameters:

\[
V=(n_{lat}+1)(n_{lon}+1)
\]

\[
I=6n_{lat}n_{lon}
\]

Then allocate:
- positions: 3V floats;
- normals: 3V floats;
- colors: 4V floats;
- indices: I integers (or shorts after range validation).

For 30 latitudes and 30 longitudes, V = 31×31 = 961 vertices and I = 6×30×30 = 5,400 indices.

---

# 19. Practical implementation checklist

## Animation

- [ ] Verify the model is centred where the rotation pivot is expected.
- [ ] Store angles in the renderer, not by modifying the vertex array.
- [ ] Confirm rotation axis values (1,0,0), (0,1,0), (0,0,1).
- [ ] Use delta time for frame-rate-independent motion.
- [ ] Pause/cancel animation when the Activity stops.
- [ ] Avoid redundant requestRender calls in continuous mode.

## Touch

- [ ] Initialise previous coordinates on ACTION_DOWN.
- [ ] Calculate dx/dy only for the tracked pointer.
- [ ] Handle POINTER_UP, UP and CANCEL.
- [ ] Tune touch sensitivity in degrees per pixel.
- [ ] Update renderer state on the GL thread.
- [ ] Test drag direction and orientation in all four screen quadrants.

## Lighting

- [ ] Position, normal, light direction and view direction use one coordinate space.
- [ ] Light and view vectors are normalised before dot products.
- [ ] Diffuse term uses max(dot(N,L),0).
- [ ] Attenuation denominator remains positive.
- [ ] Ambient, diffuse and specular strengths are independently adjustable.
- [ ] Normal matrix uses inverse-transpose for non-uniform transforms.
- [ ] Back-facing surfaces do not create unintended specular highlights.

## OpenGL and buffers

- [ ] Requested context version matches the API and index type.
- [ ] Attribute stride and component counts match the data layout.
- [ ] Every index is within the vertex range.
- [ ] Buffers are direct and rewound before use.
- [ ] Shader compile and program link status are checked.
- [ ] Depth testing is enabled for overlapping 3D surfaces.
- [ ] GL resources are rebuilt after context recreation.

---

# 20. Suggested experiments

1. Set only Y rotation and render Character A. Record why the front view can hide depth.
2. Add X rotation. Compare the perceived thickness and silhouette.
3. Change the timer interval while keeping a fixed +1 degree increment. Observe why speed changes.
4. Replace fixed increments with degrees-per-second multiplied by delta time.
5. Try touch sensitivity at 0.25, 0.56 and 1.0 degrees per pixel.
6. Place the point light at (2,1,2), then move it to (−2,1,2).
7. Set attenuation to (1,0,0), then (1,0.14,0.07). Compare the brightness falloff.
8. Set diffuse coefficient to zero and keep ambient. Observe the flat base illumination.
9. Set ambient to zero and diffuse to one. Observe the dark side of the sphere.
10. Increase material shininess from 10 to 64 and then 128. Observe how the Phong highlight narrows.
11. Reverse triangle winding and see how the computed face normal reverses.
12. Translate a sphere and test why its normal must be calculated relative to the sphere centre.

---

# 21. Final mental model

**Animation:** change the model transform over time.

**Touch:** convert user input into transform parameters and send those changes to the renderer safely.

**Point light:** compute a direction and distance from every shaded surface point to a finite light position.

**Diffuse reflection:** use the cosine between the surface normal and light direction.

**Attenuation:** reduce direct-light contribution with distance.

**Ambient illumination:** add an approximate environment-wide base term.

**Phong specular:** compare the reflected light vector with the viewer direction and sharpen the highlight with a material exponent.

**Normals:** encode surface orientation; transform them with the normal matrix, not the projection matrix.

**OpenGL threading:** keep graphics operations on the GL thread and explicitly hand off state changes from Android UI/timer threads.

## 22. Specular reflection and the complete Phong model

The next lesson introduces shiny materials and combines ambient, diffuse and specular components into a complete classic Phong illumination model.

Read the dedicated [Specular Reflection and Phong Model lesson](Specular-and-Phong-Reflection.md). It derives the reflection vector, view vector, angle phi, specular coefficient ks, shininess exponent alpha, attenuation and multi-light summation; then traces the lecture's GLSL and Java uniform code and explains important implementation pitfalls.

The core specular equation is:

\[
I_s=A(q)k_sL_s\max(R\cdot V,0)^\alpha
\]

Remember the two independent material controls: ks changes the highlight amplitude, while alpha changes its angular width. Higher alpha produces a narrower highlight without changing the peak at perfect alignment.

The combined multi-light model follows the course screenshot:

\[
I=k_aL_a+\sum_{m=1}^{M}A(q_m)\left[
k_dL_{d,m}\max(N\cdot L_m,0)+
k_sL_{s,m}\max(R_m\cdot V,0)^\alpha
\right]
\]

The ambient term is added once; each point light contributes its own attenuated diffuse and specular terms.

**New visual guides:** [Specular highlight and shininess](assets/animation-lighting/specular-highlight-shininess.svg) · [Multi-light Phong accumulation](assets/animation-lighting/multi-light-phong-sum.svg).

**New executable references:** [multi-light GLSL shaders](shader-reference/multi-light-phong.frag) · [CPU Phong reference](code-examples/PhongLightingModel.java) · [uniform-array packer](code-examples/MultiLightUniformData.java) · [tests](code-examples/).

The multi-light GLSL example fixes its maximum at two point lights to keep the uniform budget conservative for the OpenGL ES 2.0 minimum fragment-uniform limits. Devices with higher limits may raise the constant after querying their capabilities and checking shader-link status.

## Related modules

- [12 — Texture Mapping, Multiple Objects, Transparency and Interactive Zoom](../12-opengl-es-texture-mapping-multi-object-transparency/README.md)
- [06 — OpenGL ES 2D Shape Rendering](../06-opengl-es-2d-shapes/README.md)
- [07 — 3D Pyramids, Per-Vertex Color, Indexed Cubes and Rotation](../07-opengl-es-3d-pyramid-indexed-cube-rotation/README.md)
- [08 — Advanced 3D Characters and Bézier Surfaces](../08-opengl-es-advanced-3d-characters-bezier-surfaces/README.md)
- [09 — Sphere Meshes and Arbitrary 3D Forms](../09-opengl-es-sphere-meshes-arbitrary-3d-forms/README.md)
- [10 — Comprehensive 3D Logo Project](../10-opengl-es-comprehensive-3d-logo-project/README.md)
