# 14. Multiple 3D Objects, Face Culling and Alpha Blending

This module extends the Android OpenGL ES scene from one object to a small environment containing multiple independently transformed objects. It then introduces two ways of handling surfaces that should not be drawn as ordinary opaque triangles:

1. **Face culling** avoids rasterising polygon faces that point away from the camera.
2. **Alpha cutouts and blending** allow texture pixels and geometry to appear partially or completely transparent.

The lesson follows the supplied course transcript and screenshots. The uploaded Test2(5).zip also contains a Kotlin Android project with a red pyramid, a blue semi-transparent cube, a dedicated OpenGL blending renderer and a separate textured-pyramid renderer that enables back-face culling. Those real project sources are used as the reference for the runnable sample in this module.

> **Visual guides:** [Multiple objects and local transforms](assets/multiple-objects-and-transforms.svg) · [Triangle winding and face culling](assets/face-winding-and-culling.svg) · [Alpha cutout versus blending](assets/alpha-cutout-and-blending.svg) · [Blend equation and factor flow](assets/blend-equation.svg)

> **Sample code:** [Kotlin sample](sample-code/) · [Cube mesh](sample-code/Cube3DObject.kt) · [Pyramid mesh](sample-code/Pyramid3DObject.kt) · [Renderer](sample-code/MultiObjectBlendRenderer.kt) · [Blend math and tests](sample-code/BlendMath.kt)

---

# 1. Learning outcomes

By the end of this module, you should be able to:

- render more than one 3D object in a single frame;
- understand why each drawable object must activate its own shader program;
- calculate an independent model-view-projection matrix for each object;
- move one object without accidentally moving the others;
- explain the difference between model, view and projection transforms;
- identify front-facing and back-facing triangles from their winding order;
- configure OpenGL ES back-face culling;
- fix missing faces by correcting vertex/index order;
- distinguish alpha cutout from fractional transparency;
- explain the source and destination terms in the blend equation;
- choose blending factors for common transparency effects;
- explain what glBlendEquation and glBlendFunc do;
- understand why a PNG with an alpha channel is used for a background-free texture;
- render opaque and transparent objects in a deliberate order;
- preserve depth testing while managing depth writes for transparent surfaces.

---

# 2. Multiple 3D objects in one OpenGL scene

A renderer normally receives one frame callback:

~~~java
public void onDrawFrame(GL10 unused) {
    // Clear buffers and prepare the current frame.

    mCharA.draw(mMVPMatrix);
    mCharS.draw(mMVPMatrix);
}
~~~

This is the basic idea: call the draw method for each object that belongs in the scene.

However, drawing multiple objects is not the same as drawing one object repeatedly. Each object can have its own:

- vertex data and index data;
- vertex and fragment shader source;
- linked shader program;
- attribute and uniform locations;
- material colour and alpha;
- texture and sampler;
- local position, orientation and scale;
- visibility, culling and blending policy.

The OpenGL context stores state. In particular, only one shader program is active at a time. If Character A uses one linked program and Character S uses another, the second object must activate its own program before setting its uniforms and drawing its geometry.

## 2.1 Why every object activates its program

The course example adds this line near the beginning of each object's draw method:

~~~java
GLES20.glUseProgram(mProgram);
~~~

For example:

~~~java
public void draw(float[] mvpMatrix) {
    GLES20.glUseProgram(mProgram);

    // Bind this object's vertex attributes.
    // Set this object's uniforms.
    // Submit this object's triangles.
}
~~~

The call tells OpenGL which linked shader program should process the following draw calls.

Without the call, the current program may still be Character A's program when Character S is drawn. The attributes or uniforms expected by Character S may not exist in the currently active program. The result can be incorrect rendering, missing geometry or a GL error.

**Important:** activating a program does not automatically set the correct attribute buffers or uniforms. Each draw method must also bind its own data and update the locations belonging to that program.

A good object draw method follows this order:

1. activate its linked program;
2. bind/enable the object's vertex attributes;
3. upload its model-view-projection matrix;
4. upload its material and texture uniforms;
5. bind the textures it needs;
6. issue the draw call;
7. disable or restore any vertex attribute state it owns.

The sample classes in this module each own a separate program and call glUseProgram from their draw method.

## 2.2 Shader programs are objects, not global scene settings

Think about the scene as a list of drawables:

| Drawable | Geometry | Program | Material |
|---|---|---|---|
| Character A | A mesh | Program A | A's colours |
| Character S | S mesh | Program S | S's colours |
| Gorilla overlay | Two triangles | Textured alpha program | PNG texture |
| Pyramid | Four side triangles | Pyramid program | Red or textured |
| Cube | Twelve triangles | Cube program | Semi-transparent blue |

The renderer decides *when* each object is drawn. Each object is responsible for activating the correct shader and binding the data expected by that shader.

---

# 3. Give every object its own model transform

If two objects receive exactly the same MVP matrix, they occupy the same position and orientation in the virtual scene. Their triangles overlap.

To separate Character A and Character S, move one object along the X axis.

The lecture illustrates this by translating the model matrix by two units:

~~~java
Matrix.translateM(mModelMatrix, 0, 2.0f, 0.0f, 0.0f);

Matrix.multiplyMM(
        mMVMMatrix, 0,
        mViewMatrix, 0,
        mModelMatrix, 0
);

Matrix.multiplyMM(
        mMVPMatrix, 0,
        mProjectionMatrix, 0,
        mMVMMatrix, 0
);

mCharS.draw(mMVPMatrix);
~~~

The translation changes the object's model transform. The view and projection matrices remain the camera and lens for the whole scene.

## 3.1 The MVP equation

For each object:

\[
MVP_i=P\cdot V\cdot M_i
\]

where:

- \(M_i\) is that object's model matrix;
- \(V\) is the shared camera/view matrix;
- \(P\) is the shared projection matrix.

The subscript i matters: object A and object S need not have the same model matrix.

The vertex shader applies the result:

~~~glsl
gl_Position = uMVPMatrix * aPosition;
~~~

The object-local position is transformed into clip space before rasterisation.

## 3.2 Use a separate model matrix for each object

A common mistake is to keep modifying one model matrix and then reuse it for the next object. Transformations accumulate. A translation intended for object S can unintentionally affect object A on the next frame.

A clear approach is:

~~~java
// Character A: leave it at the scene origin.
Matrix.setIdentityM(modelA, 0);
Matrix.translateM(modelA, 0, -1.0f, 0.0f, 0.0f);
buildMvp(modelA, viewMatrix, projectionMatrix, mvpA);
mCharA.draw(mvpA);

// Character S: give it its own local translation.
Matrix.setIdentityM(modelS, 0);
Matrix.translateM(modelS, 0, 1.0f, 0.0f, 0.0f);
buildMvp(modelS, viewMatrix, projectionMatrix, mvpS);
mCharS.draw(mvpS);
~~~

The coordinates here are illustrative. Adjust them to the size and origin of the actual letter meshes.

The sample renderer follows the same pattern with separate model matrices for its red pyramid and blue cube.

## 3.3 Transformation order

Android's Matrix helpers post-multiply the current matrix. With column-vector notation, a matrix product:

\[
M=T\cdot R\cdot S
\]

applies scale first, then rotation, then translation to a vertex:

\[
p_{world}=T(R(Sp_{local}))
\]

The order changes the result. Translating before rotating is not generally equivalent to rotating before translating.

Use setIdentityM at the start of each object's transform calculation unless you deliberately want a parent transform to be inherited.

## 3.4 Keep the camera shared

A multi-object scene normally has one camera and one projection. The objects have separate model matrices, but the view and projection matrices are shared:

~~~java
Matrix.multiplyMM(modelViewA, 0, viewMatrix, 0, modelA, 0);
Matrix.multiplyMM(mvpA, 0, projectionMatrix, 0, modelViewA, 0);

Matrix.multiplyMM(modelViewS, 0, viewMatrix, 0, modelS, 0);
Matrix.multiplyMM(mvpS, 0, projectionMatrix, 0, modelViewS, 0);
~~~

This keeps all objects in the same coordinate system and makes them respond consistently when the camera moves.

---

# 4. Drawing many objects: face culling

A 3D object is usually made from triangles. A closed mesh contains exterior faces and faces that point away from the current camera.

For an opaque closed object, a back-facing triangle cannot normally contribute to the visible exterior. Rasterising it wastes work and may increase overdraw.

OpenGL can skip these triangles using **face culling**.

The course calls:

~~~java
GLES20.glCullFace(GLES20.GL_BACK);
GLES20.glEnable(GLES20.GL_CULL_FACE);
~~~

A complete and explicit setup is:

~~~java
GLES20.glEnable(GLES20.GL_CULL_FACE);
GLES20.glCullFace(GLES20.GL_BACK);
GLES20.glFrontFace(GLES20.GL_CCW);
~~~

- GL_CULL_FACE enables culling.
- GL_BACK specifies that back-facing polygons should be discarded.
- GL_CCW declares counter-clockwise winding as front-facing.

To see the opposite side, the course asks you to try GL_FRONT. That discards front-facing polygons and leaves back-facing polygons visible.

## 4.1 How OpenGL recognises front and back faces

OpenGL uses the order in which the triangle vertices are submitted. This is known as the triangle's **winding order**.

For a triangle projected onto the viewport:

- counter-clockwise order is front-facing when GL_CCW is selected;
- clockwise order is back-facing when GL_CCW is selected.

The rule is based on the projected/window-space winding, not on the variable names used for the vertices.

A triangle has the same three points whichever order you list them in, but reversing the order changes its facing classification.

For example:

~~~java
// One winding order.
short[] ccw = { 0, 1, 2 };

// The same triangle with the order reversed.
short[] cw  = { 0, 2, 1 };
~~~

If one face of a closed mesh is built with the opposite order to its neighbours, that face may be culled even though it should be visible.

## 4.2 Why triangles disappear when culling is first enabled

The course's arbitrary object initially loses triangles after back-face culling is enabled. This is not necessarily an OpenGL bug.

The mesh contains inconsistent triangle winding. Some triangles use a clockwise order while others use counter-clockwise order.

The solution is to inspect each face and make the triangle order consistent.

For a closed, consistently oriented surface, the vertices should describe the outside of the object in the same orientation. The face normal implied by the vertex order should point outward.

One practical way to inspect a triangle is to calculate:

\[
N=(B-A)\times(C-A)
\]

The cross product gives a normal whose direction depends on the vertex order. Reversing B and C reverses the normal:

\[
(B-A)\times(C-A)=-(C-A)\times(B-A)
\]

For a closed object, compare the normal with the direction from the object centre toward the face centre. An outward normal should have a positive dot product with that outward direction.

## 4.3 A repeatable culling-debugging procedure

1. Disable face culling and render the complete object.
2. Draw a wireframe or assign a distinct colour to each face if necessary.
3. Inspect the three indices of each triangle.
4. Calculate or visualise its face normal.
5. Reverse the second and third indices for any face whose winding is inconsistent.
6. Enable GL_BACK culling again.
7. Rotate the object around all axes and inspect every side.

Do not solve missing faces by permanently disabling culling if the mesh is supposed to be a closed opaque object. Fix the mesh winding.

## 4.4 Winding order and negative scale

A transform that mirrors geometry, such as a negative scale on one axis, can reverse projected winding. A mesh that was previously CCW can appear CW after such a transform.

If culling suddenly removes the wrong side after a mirrored transform, check the sign of the transform determinant and the front-face convention. Prefer correcting the mesh/transform or adjusting the front-face state for that draw rather than changing the entire scene accidentally.

## 4.5 When face culling is not appropriate

Face culling is useful for closed opaque objects with consistent exterior winding. It may be inappropriate for:

- two-sided paper or cloth;
- leaves and sprites;
- a flat image overlay;
- intentionally visible interior surfaces;
- meshes whose winding is not consistent.

For a two-sided surface, either disable culling for that draw or design the mesh with both sides explicitly.

---

# 5. Removing a texture background with alpha cutout

A texture can contain pixels that should not be drawn at all. The course uses a photograph of a gorilla and removes its grey background so the 3D Character S behind it remains visible.

The workflow is:

1. start with the gorilla image;
2. remove the grey background in an image editor;
3. make those background pixels transparent;
4. export the result as PNG;
5. load the PNG as an OpenGL texture;
6. inspect the alpha component in the fragment shader;
7. discard fragments whose alpha is below a threshold.

## 5.1 Why PNG instead of JPEG?

PNG supports an alpha channel that can represent per-pixel transparency. A JPEG does not preserve a transparent alpha channel.

For example:

- gorilla body pixel: alpha = 1.0;
- soft edge pixel: alpha = 0.5;
- removed background pixel: alpha = 0.0.

Saving the edited image as JPEG would flatten the transparent region into an opaque colour. Use a PNG when the texture itself needs transparent pixels.

**Asset note:** the supplied Test2(5).zip contains the Angkor image and the cube/pyramid blending project, but it does not contain the Gorilla PNG shown in the lecture screenshot. The shader below is ready for an RGBA PNG supplied by the learner; no fake Gorilla resource is included.

## 5.2 Alpha cutout shader

The fragment shader samples the texture and discards pixels below the alpha threshold:

~~~glsl
precision mediump float;

varying vec2 vTextureCoordinate;
uniform sampler2D uTextureSampler;

void main() {
    vec4 fragmentColor = texture2D(
        uTextureSampler,
        vTextureCoordinate
    );

    if (fragmentColor.a < 0.1) {
        discard;
    }

    gl_FragColor = fragmentColor;
}
~~~

The word discard is important. It tells the graphics pipeline that this fragment should not update the framebuffer.

The alpha threshold of 0.1 is an example from the lecture. A larger threshold removes more faint pixels; a smaller threshold preserves more semi-transparent edge pixels.

## 5.3 Keep texture alpha when combining with lighting

The lecture's textured Gorilla example can also keep the lighting terms from the Phong lesson. The important rule is to preserve the sampled texture alpha when writing the final fragment:

~~~glsl
vec4 textureColor = texture2D(
    uTextureSampler,
    vTextureCoordinate
);

if (textureColor.a < 0.1) {
    discard;
}

vec3 litRgb =
    textureColor.rgb * vLightWeighting
    + diffuseColor.rgb
    + specularColor.rgb;

gl_FragColor = vec4(litRgb, textureColor.a);
~~~

The RGB channels receive the lighting contribution while the alpha channel continues to describe the image mask. In a real material, the diffuse and specular terms should be scaled and clamped according to the lighting model; do not accidentally replace the texture's transparency with an opaque alpha value.

## 5.4 Alpha cutout is not the same as blending

Alpha cutout produces a binary decision:

- alpha below the threshold: the fragment does not exist for this draw;
- alpha at or above the threshold: the sampled fragment is written.

It does not smoothly combine a half-transparent edge with the pixels behind it.

Use alpha cutout for hard-edged masks such as foliage cards, fences, logos and sprites with a fully transparent background.

For soft edges, glass, smoke or a semi-transparent surface, use blending instead.

---

# 6. Alpha blending: combine source and destination colours

Blending combines the fragment currently being drawn with the colour already stored in the framebuffer.

The course calls the new fragment the **source** and the existing framebuffer value the **destination**.

The general blend equation is:

\[
C_{out}=f_sC_s+f_dC_d
\]

where:

- \(C_s\): source fragment colour;
- \(C_d\): destination colour already in the framebuffer;
- \(f_s\): source blend factor;
- \(f_d\): destination blend factor;
- \(C_{out}\): resulting colour.

The source is the object being drawn now. The destination is what was drawn before it.

For example, if a semi-transparent gorilla card is drawn in front of Character S:

- gorilla pixel = source;
- Character S pixel = destination;
- output = weighted combination of both pixels.

The factors are not necessarily the same for the source and destination.

## 6.1 Enable blending

Blending is disabled by default in a typical OpenGL ES scene. Enable it for the draw calls that need it:

~~~java
GLES20.glEnable(GLES20.GL_BLEND);
GLES20.glBlendEquation(GLES20.GL_FUNC_ADD);
GLES20.glBlendFunc(
        GLES20.GL_SRC_ALPHA,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);
~~~

The standard source-over blend is:

\[
C_{out}=\alpha_s C_s+(1-\alpha_s)C_d
\]

where \(\alpha_s\) is the source fragment's alpha.

- If alpha is 1, the source is opaque and covers the destination.
- If alpha is 0.5, the source contributes half and the destination contributes half.
- If alpha is 0, the source contributes nothing and the destination remains visible.

This is the common blend mode for ordinary RGBA textures.

## 6.2 Numerical example: red over blue

Suppose the source is half-transparent red:

\[
C_s=(1,0,0),\quad \alpha_s=0.5
\]

and the destination is opaque blue:

\[
C_d=(0,0,1)
\]

Then:

\[
C_{out}=0.5(1,0,0)+0.5(0,0,1)
\]

\[
C_{out}=(0.5,0,0.5)
\]

The overlapping region becomes purple. This is the same visual principle as the overlapping red and blue circles in the lecture.

For a normalised colour buffer, values are ultimately clamped to its representable range.

## 6.3 The lecture's GL_ONE example

One screenshot illustrates this factor pair:

~~~java
GLES20.glBlendFunc(
        GLES20.GL_ONE,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);
~~~

Its RGB equation is:

\[
C_{out}=C_s+(1-\alpha_s)C_d
\]

With source RGB (1,0,0), source alpha 0.5 and destination RGB (0,0,1), the result is (1,0,0.5).

This is the common premultiplied-alpha blend form when the source RGB has already been multiplied by its alpha. If the texture stores ordinary straight-alpha RGB, use GL_SRC_ALPHA as the source factor instead. Otherwise, the source contribution is too strong. The numerical result shown above is the direct result of the lecture's selected factors.

## 6.4 Source-alpha and destination-alpha factors

The factor GL_SRC_ALPHA is the alpha component of the source fragment:

\[
f_s=\alpha_s
\]

The factor GL_ONE_MINUS_SRC_ALPHA is:

\[
f_d=1-\alpha_s
\]

Together they make source-over blending.

The supplied Kotlin cube/pyramid sample assigns the blue cube an alpha of 0.65. A lower alpha lets more of the destination colour contribute through that cube.

---

# 7. Blending factors

glBlendFunc accepts a source factor and a destination factor. OpenGL ES provides factors that use zero, one, source colour, destination colour, source alpha, destination alpha and a constant blend colour.

| Factor | Meaning |
|---|---|
| GL_ZERO | 0 |
| GL_ONE | 1 |
| GL_SRC_COLOR | Source colour |
| GL_ONE_MINUS_SRC_COLOR | 1 minus source colour |
| GL_DST_COLOR | Destination colour |
| GL_ONE_MINUS_DST_COLOR | 1 minus destination colour |
| GL_SRC_ALPHA | Source alpha |
| GL_ONE_MINUS_SRC_ALPHA | 1 minus source alpha |
| GL_DST_ALPHA | Destination alpha |
| GL_ONE_MINUS_DST_ALPHA | 1 minus destination alpha |
| GL_CONSTANT_COLOR | Constant blend colour |
| GL_ONE_MINUS_CONSTANT_COLOR | 1 minus constant blend colour |
| GL_CONSTANT_ALPHA | Constant blend alpha |
| GL_ONE_MINUS_CONSTANT_ALPHA | 1 minus constant blend alpha |

The factor is applied component-wise to the source/destination colour vector.

## 7.1 glBlendColor and constant factors

The constant blend colour is set using:

~~~java
GLES20.glBlendColor(red, green, blue, alpha);
~~~

For example:

~~~java
GLES20.glBlendColor(0.0f, 0.0f, 0.0f, 0.35f);
~~~

This makes the constant alpha equal to 0.35. A factor of GL_ONE_MINUS_CONSTANT_ALPHA therefore evaluates to:

\[
1-0.35=0.65
\]

This only affects a blend operation when one of the selected factors explicitly uses the constant colour or constant alpha.

## 7.2 Understanding the supplied project's blend configuration

The uploaded Test2 project configures:

~~~kotlin
GLES20.glEnable(GLES20.GL_BLEND)
GLES20.glBlendEquation(GLES20.GL_FUNC_ADD)
GLES20.glBlendFunc(
    GLES20.GL_ONE,
    GLES20.GL_ONE_MINUS_CONSTANT_ALPHA
)
GLES20.glBlendColor(0f, 0f, 0f, 0.35f)
~~~

Its RGB equation is:

\[
C_{out}=1\cdot C_s+0.65\cdot C_d
\]

That is a constant destination attenuation effect. It is **not** the same as standard source-alpha transparency, because the source factor is GL_ONE rather than GL_SRC_ALPHA.

The course code is useful for learning how constant factors work. For a conventional semi-transparent blue object whose own alpha should control opacity, use GL_SRC_ALPHA and GL_ONE_MINUS_SRC_ALPHA instead.

If the goal is a uniform global opacity of 0.35 independent of the object's per-fragment alpha, a direct factor pair is:

~~~java
GLES20.glBlendColor(1f, 1f, 1f, 0.35f);
GLES20.glBlendFunc(
        GLES20.GL_CONSTANT_ALPHA,
        GLES20.GL_ONE_MINUS_CONSTANT_ALPHA
);
~~~

Use constant factors only when that is the visual effect you actually want.

## 7.3 RGB alpha and framebuffer alpha

glBlendFunc applies its selected factors to the alpha channel as well as the RGB channels. If the framebuffer alpha channel is meaningful, the alpha result may need different factors from the RGB result.

OpenGL ES 2.0 provides glBlendFuncSeparate. For straight-alpha source-over compositing, a common choice is:

~~~java
GLES20.glBlendFuncSeparate(
        GLES20.GL_SRC_ALPHA,
        GLES20.GL_ONE_MINUS_SRC_ALPHA,
        GLES20.GL_ONE,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);
~~~

This uses source-over factors for RGB and computes output alpha as:

\[
\alpha_{out}=\alpha_s+(1-\alpha_s)\alpha_d
\]

When the destination framebuffer is fully opaque and its alpha is not used later, the RGB result is usually the main concern.

---

# 8. Blending equations

glBlendEquation selects the operation used after the source and destination factors have been applied.

For the source and destination terms:

- GL_FUNC_ADD: add them;
- GL_FUNC_SUBTRACT: subtract the destination term from the source term;
- GL_FUNC_REVERSE_SUBTRACT: subtract the source term from the destination term.

Mathematically:

\[
\text{ADD: } C_{out}=f_sC_s+f_dC_d
\]

\[
\text{SUBTRACT: } C_{out}=f_sC_s-f_dC_d
\]

\[
\text{REVERSE: } C_{out}=f_dC_d-f_sC_s
\]

Examples:

~~~java
GLES20.glBlendEquation(GLES20.GL_FUNC_ADD);
GLES20.glBlendEquation(GLES20.GL_FUNC_SUBTRACT);
GLES20.glBlendEquation(GLES20.GL_FUNC_REVERSE_SUBTRACT);
~~~

The factors still matter. Changing the equation does not reset or replace the factors chosen by glBlendFunc.

Subtraction can produce negative values; in a normalised colour buffer these values are clamped. This can create strong or unexpectedly dark colour effects, so use it as an artistic blend mode rather than a normal transparency mode.

---

# 9. Correct draw order for transparent objects

Opaque geometry and transparent geometry should not normally be rendered in the same arbitrary order.

A robust real-time scene uses two broad passes.

## 9.1 Opaque pass

1. enable depth testing;
2. enable depth writes;
3. disable blending;
4. draw opaque objects from any convenient order, often front-to-back to reduce overdraw.

~~~java
GLES20.glEnable(GLES20.GL_DEPTH_TEST);
GLES20.glDepthMask(true);
GLES20.glDisable(GLES20.GL_BLEND);

drawOpaquePyramid();
drawOpaqueCharacter();
~~~

Opaque surfaces write their depth. The depth buffer now records the nearest opaque surface at each pixel.

## 9.2 Transparent pass

For ordinary transparent surfaces:

1. keep depth testing enabled, so transparent fragments behind opaque geometry are rejected;
2. sort transparent objects back-to-front where possible;
3. enable blending;
4. disable depth writes while drawing transparent geometry;
5. restore depth writes afterwards.

~~~java
GLES20.glEnable(GLES20.GL_DEPTH_TEST);
GLES20.glEnable(GLES20.GL_BLEND);
GLES20.glBlendEquation(GLES20.GL_FUNC_ADD);
GLES20.glBlendFunc(
        GLES20.GL_SRC_ALPHA,
        GLES20.GL_ONE_MINUS_SRC_ALPHA
);

GLES20.glDepthMask(false);

drawTransparentObjectsBackToFront();

GLES20.glDepthMask(true);
GLES20.glDisable(GLES20.GL_BLEND);
~~~

Depth testing is still active. The transparent fragment must be in front of the opaque depth already stored in the depth buffer. Disabling depth writes prevents the first transparent surface from blocking later transparent surfaces.

## 9.3 Why not simply disable the depth test?

The lecture notes that depth testing can disrupt the see-through example and suggests disabling it. That can make a simple overlay visible, but it is not a general solution for a 3D scene.

If depth testing is disabled, a transparent object can appear over opaque geometry that should be in front of it. The result depends only on draw order, not on actual 3D depth.

The safer general method is:

- keep depth testing enabled;
- draw opaque geometry first;
- draw transparent geometry after it;
- disable depth writes during the transparent pass;
- sort transparent surfaces back-to-front.

For a one-off flat overlay, depth testing may be intentionally disabled if the design requires it to be drawn on top of everything. That is a specific UI/overlay decision, not a general 3D transparency rule.

## 9.4 Transparent meshes and sorting

Sorting entire objects is enough only when objects do not interpenetrate and each object's surfaces can be composited as a group.

A transparent cube, sphere or arbitrary closed mesh may need more care because its front and back surfaces can overlap in screen space. For a convex transparent mesh, rendering the back-facing surfaces before the front-facing surfaces can improve the result. Complex intersecting transparent meshes may require sorting at triangle level or using an order-independent transparency technique.

A single glDrawArrays call cannot magically sort its internal triangles by depth.

---

# 10. Alpha cutout versus blending: choose the correct tool

| Property | Alpha cutout | Alpha blending |
|---|---|---|
| Main operation | Discard pixels below a threshold | Combine source and destination |
| Typical shader | if alpha < threshold, discard | Output the sampled colour and alpha |
| Background | Fully removed | Partially visible through |
| Soft edges | Threshold can look jagged | Fractional alpha gives smooth edges |
| Typical use | Foliage, fences, logos, sprite masks | Glass, smoke, translucent objects, soft image overlays |
| Draw ordering | Usually treated as opaque for depth | Usually sorted after opaque surfaces |
| Depth writes | Can normally remain enabled | Commonly disabled during transparent pass |

The Gorilla image in the lecture is a classic alpha-cutout example: the grey background is made transparent in the PNG, and the shader discards those pixels. The later cube/pyramid experiment is a blending example: a semi-transparent blue object combines with the red pyramid behind it.

Do not use blending when all you need is a hard transparent hole. Do not use discard when you need a soft translucent edge.

---

# 11. Reading the supplied Test2 project

The uploaded Test2(5).zip contains a Kotlin Android project. The relevant files are:

| File in the uploaded project | What it demonstrates |
|---|---|
| Cube3DObject.kt | 2 × 2 × 2 cube mesh, blue colour with alpha 0.65, its own shader program and draw method |
| Pyramid3DObject.kt | Four triangular side faces, red colour, its own program and draw method |
| OpenGLBlendingRenderer.kt | Shared scene camera, model transform, blending state and the pyramid-then-cube draw order |
| OpenGLBlendingSurfaceView.kt | GLES 2.0 surface, rotation timer, touch rotation and blend toggle |
| OpenGLPyramidRenderer.kt | Separate textured-pyramid example enabling GL_BACK culling and GL_CCW front-face order |
| BlendingMathTest.kt | Geometry sizes and material-alpha unit checks |
| fragment_opengl_blending.xml | Play/pause/reset, blend toggle and rotation controls |

The supplied renderer uses a red opaque pyramid and a blue cube with alpha 0.65. Both objects own their own GLSL program; each object's draw method calls glUseProgram before setting attributes and uniforms.

The uploaded walkthrough.artifact.md reports a successful Gradle debug build and 36 passing unit tests for that Test2 project. This is the result recorded in the supplied project report; it is not a fresh build independently run for this repository module.

## 11.1 A detail worth noticing in the supplied renderer

The uploaded renderer uses GL_ONE and GL_ONE_MINUS_CONSTANT_ALPHA with a constant alpha of 0.35. As shown in Section 7, this is a constant destination attenuation effect, not standard source-alpha compositing.

The new sample uses standard source-over blending for its transparent cube, and the documentation preserves the original constant-alpha formula so you can compare both behaviours.

## 11.2 Source scope and assets

The archive contains the cube and pyramid source classes and the Angkor texture image. It does not include the Gorilla PNG from the lecture video, nor the CharacterA/CharacterS mesh source files shown in the Java screenshots.

The module therefore includes a reusable alpha-cutout shader, explains where a transparent PNG is required, and uses the supplied cube/pyramid as its self-contained multi-object blend example.

---

# 12. Sample project structure

~~~text
sample-code/
├── README.md
├── ColoredMeshObject.kt
├── Cube3DObject.kt
├── Pyramid3DObject.kt
├── MultiObjectBlendRenderer.kt
├── AlphaCutout.frag
├── BlendMath.kt
└── MultiObjectBlendMathTest.kt
~~~

The Kotlin files are a focused GLES20 reference implementation to copy into an Android application module. They are not a full standalone Android Studio project; the surrounding app supplies its Activity, GLSurfaceView and Gradle configuration.

The renderer creates both meshes on the GL thread, keeps independent model matrices for the pyramid and cube, draws the opaque pyramid first and then draws the transparent cube with source-over blending.

---

# 13. Common problems and debugging

| Symptom | Likely cause | What to check |
|---|---|---|
| Second object uses the first object's colours/shader | Wrong program remains active | Call glUseProgram for each drawable in its draw method |
| Objects overlap unexpectedly | Same model matrix used for both | Build an independent model matrix and MVP per object |
| Moving one object moves the other next frame | Transform matrix is reused cumulatively | Reset with setIdentityM or keep one matrix per object |
| A face disappears after enabling culling | Triangle winding is reversed | Check vertex/index order and face normals |
| The inside of a closed object is visible | Wrong cull mode or front-face winding | Use GL_BACK with a consistent GL_CCW mesh |
| Gorilla background is grey | PNG has no transparent pixels | Inspect the image alpha channel |
| Transparent pixels look like black squares | Texture alpha was lost or blending is disabled | Confirm RGBA image upload and blend state |
| Transparent image looks jagged | Thresholded cutout is being used for soft edges | Use blending for fractional alpha |
| Transparent surface hides everything behind it | Alpha output or blend factors are wrong | Check the sampled alpha and blend factors |
| Transparent objects render in the wrong order | Draw order is not back-to-front | Sort transparent objects/surfaces |
| Transparent object looks on top of geometry behind it | Depth testing disabled | Keep depth test enabled for 3D transparency |
| Later transparent objects vanish | Depth writes were left enabled | Use glDepthMask(false) during transparent pass |
| Everything is too bright | Additive/constant factors exceed the intended weights | Calculate the exact source and destination terms |
| Subtract mode produces dark or clipped colours | Subtraction creates negative channel values | Check equation and framebuffer clamping |
| Culling removes all faces | Front-face convention does not match mesh order | Test GL_CCW/GL_CW and inspect winding |

---

# 14. Exercises

1. Draw Character A and Character S in one frame. Confirm that both draw methods activate their own shader program.
2. Give each character its own model matrix. Translate Character S two units along X without changing Character A.
3. Add a third object. Keep the view and projection matrices shared but compute a third model matrix.
4. Enable GL_BACK culling on a cube. Verify that the outside is still fully visible while the hidden rear-facing polygons are removed.
5. Change the cube's triangle order by swapping the second and third vertex of one face. Observe the missing face.
6. Change GL_BACK to GL_FRONT and explain why the visible result is reversed.
7. Make the Gorilla PNG background transparent and use the alpha-cutout shader.
8. Change the discard threshold from 0.1 to 0.5. Observe what happens to soft edge pixels.
9. Replace discard with source-over blending and compare the result.
10. Blend a half-transparent red source over an opaque blue destination and calculate the purple result by hand.
11. Try GL_FUNC_SUBTRACT and GL_FUNC_REVERSE_SUBTRACT with the same factors. Explain why the two outputs differ.
12. Compare the supplied project's constant-alpha blending with standard source-alpha blending.
13. Render an opaque pyramid, then a transparent cube. Keep depth testing enabled and disable depth writes only for the transparent pass.
14. Move the transparent object behind the pyramid. Verify that the depth test prevents it from showing through the opaque object.

---

# 15. Final mental model

A multi-object OpenGL scene is a sequence of stateful draw calls:

\[
\text{Object}
\rightarrow\text{Program}
\rightarrow\text{Attributes and uniforms}
\rightarrow\text{MVP}
\rightarrow\text{Triangles}
\]

A correct transparent scene adds an ordered compositing stage:

\[
\text{Opaque pass}
\rightarrow\text{Depth buffer}
\rightarrow\text{Back-to-front transparent pass}
\rightarrow\text{Blend equation}
\]

Remember these distinctions:

- The renderer decides which object is drawn next.
- Each object activates the shader program it needs.
- Each object has its own model transform.
- The camera and projection are generally shared by the scene.
- Face culling uses triangle winding, not material transparency.
- Alpha cutout discards fragments; blending combines fragments.
- Blending needs both an equation and factors.
- Depth testing and depth writing are separate controls.
- A transparent object does not automatically sort its own triangles correctly.

Once these pieces are separated, rendering multiple 3D objects and combining them with transparent images becomes a predictable sequence of geometry, state and framebuffer operations.


## Next module

- [15 — Interactive Virtual Globe: Touch, Pinch Zoom and Android Sensors](../15-opengl-es-virtual-globe-touch-and-sensors/README.md)
