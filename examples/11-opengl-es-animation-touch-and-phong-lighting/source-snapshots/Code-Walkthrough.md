# File-by-file code walkthrough — Module 11

This guide connects the lecture concepts to the exact source files preserved in this module. Read this after the main Module 11 README, then keep the relevant Java file open while following the sequence.

## A. Baseline animation project

### A1. MainActivity.java

The Activity has one important rendering decision:

~~~java
GLView = new MyView(this);
setContentView(GLView);
~~~

It creates the custom GLSurfaceView programmatically and gives it the whole Activity content area. The full-screen flags are window/UI configuration; they do not modify the OpenGL scene.

### A2. MyView.java

The constructor performs four steps:

1. Calls super(context) to construct the Android view.
2. Requests an OpenGL ES 2.0 context.
3. Creates MyRenderer and attaches it using setRenderer().
4. Selects RENDERMODE_WHEN_DIRTY.

No Timer exists in this baseline MyView. It is the static rendering scaffold on top of which the later rotation project adds periodic updates.

### A3. MyRenderer.java

**onSurfaceCreated()**

- Sets the clear colour to opaque black.
- Constructs CharacterA, CharacterS, Sphere and ArbitaryShape.
- These model constructors prepare their mesh data and GL resources.

**onSurfaceChanged()**

- Updates the viewport to the new surface width/height.
- Calculates the aspect ratio.
- Creates a perspective frustum with near=1 and far=8.

**onDrawFrame()**

- Clears both colour and depth buffers.
- Enables depth testing and uses LEQUAL.
- Resets the model, model-view and MVP matrices.
- Builds an X rotation of 30 degrees and Y rotation of 30 degrees.
- Builds the view matrix with the camera at (0,0,1), looking at the origin.
- Translates the model by −5 on Z.
- Multiplies the model transform and calculates MV and MVP.
- Draws CharacterA; alternative objects are left as commented-out draw calls.

The default sample therefore starts with a fixed pose. It is not yet animated.

## B. Dual-axis rotation project

### B1. MyView.java — update loop

The source creates a Timer and a TimerTask. The task owns two local angle variables:

- pxangle starts at 0 degrees;
- pyangle starts at 90 degrees.

Each tick increments both by one degree, wraps each back to zero at 360 degrees, updates the renderer angles and requests a frame.

The scheduling call is:

~~~java
timer.scheduleAtFixedRate(task, 0, 10);
~~~

The period is 10 ms, or nominally 100 angle updates per second. Since each tick adds one degree, the nominal angular speed is 100 degrees per second. It is not “10 frames per second”; 10 ms is one hundredth of a second, so the theoretical timer rate is 100 Hz.

The code uses RENDERMODE_WHEN_DIRTY, so requestRender is what schedules each redraw.

### B2. MyRenderer.java — two axes

The renderer keeps mYAngle and mXAngle. On every draw:

~~~java
Matrix.setRotateM(rotationY, 0, mYAngle, 0f, 1f, 0f);
Matrix.setRotateM(rotationX, 0, mXAngle, 1f, 0f, 0f);
~~~

It then creates:

~~~java
M = T * R_y * R_x
MV = V * M
MVP = P * MV
~~~

The object is rotated about X and Y, then positioned at Z = −5. The object class receives MVP, and uses it for clip-space positioning.

The setters setXAngle() and setYAngle() are the bridge from the view/timer to the renderer. In the uploaded implementation, however, they are called directly from the Timer thread. The touch extension demonstrates how to do the handoff safely with queueEvent().

### B3. ArbitaryShape.java — composite mesh and normals

createSphere(2,30,30) creates two sphere-like surfaces whose centres are displaced to Y=+3 and Y=−3. The routine also captures four latitude-derived rings and bridges neighbouring rings with triangles.

The source allocates separate buffers for:
- upper sphere position and colour;
- lower sphere position and colour;
- connector/ring position and colour;
- upper/lower/ring normal arrays;
- each object's index array.

The constructor copies these arrays into NIO buffers. draw() rebinds position and colour buffers for each mesh section and issues three indexed draw calls.

Although normal arrays are built, this version's shader only passes aVertexColor and writes vColor to gl_FragColor. It is not yet a normal-lit shader. The normal arrays are preparatory data and illustrate how separate mesh sections would carry their own attributes.

## C. Phong reflection project

### C1. MyRenderer.java

The renderer creates a sphere when the GL surface is ready. It sets a perspective frustum and a camera at (0,0,1), looking toward the origin. The model is translated to Z=−5, then the final MVP matrix is passed into Sphere.draw().

There is no animation in this project snapshot. It is a static lighting demonstration.

### C2. Sphere.java — mesh generation

The misspelled method createShpere(radius, nolatitude, nolongitude) generates a UV-style latitude/longitude grid.

For each row:

~~~java
theta = row * PI / nolatitude;
~~~

For each column:

~~~java
phi = col * 2 * PI / nolongitude;
~~~

The unit-sphere coordinate is:

~~~java
x = cos(phi) * sin(theta);
y = cos(theta);
z = sin(phi) * sin(theta);
~~~

For radius 2, the position is (2x,2y,2z). The normal is stored as (x,y,z), which is the outward unit radial direction for a sphere centred at the origin.

With 30 latitude subdivisions and 30 longitude subdivisions:

- rows = 31;
- columns = 31;
- vertices = 31×31 = 961;
- each of the 30×30 cells becomes two triangles;
- indices = 30×30×6 = 5,400;
- triangles = 1,800.

The seam is duplicated at phi=0 and phi=2π so the last strip can connect to the first without wrapping the vertex index.

### C3. Sphere.java — attributes and buffers

Each vertex has:
- three position floats;
- three normal floats;
- four colour floats.

The source creates direct buffers for positions, colours and normals. It creates the index buffer with IntBuffer.allocate(), which is a heap buffer and should be changed to a direct ByteBuffer-backed IntBuffer for reliable native GL use.

### C4. Sphere.java — light parameters

The uploaded defaults are:

| Parameter | Value | Role |
|---|---|---|
| Point-light position | (2,1,2) | Position of finite light source |
| Diffuse colour | (1,1,1,1) | White diffuse light |
| Attenuation | (1,0.14,0.07) | Constant, linear, quadratic distance coefficients |
| Ambient colour | (0.6,0.6,0.6) | Uniform base illumination |
| Specular colour | (1,1,1,1) | White highlight |
| Material shininess | 10 | Width/concentration of the Phong highlight |
| Vertex/material colour | Red | Base sphere colour |

The lecture's 0.3 ambient example and other attenuation coefficients are alternative tunings. The values above are the exact defaults in the uploaded Sphere.java.

### C5. Sphere.java — shader calculation

The vertex shader attempts to:

1. transform the vertex position;
2. obtain a direction to the light;
3. transform/normalise the surface normal;
4. calculate the eye direction;
5. reflect the negative light vector around the normal;
6. calculate the light distance;
7. evaluate polynomial attenuation;
8. calculate the diffuse dot product;
9. calculate the Phong specular exponent;
10. pass colour and weights to the fragment shader.

The fragment shader calculates diffuseColor = diffuseWeight × diffuseLightColour and specularColor = specularWeight × specularLightColour. It then adds them to the vertex colour multiplied by ambient intensity.

This is per-vertex lighting (Gouraud-style interpolation), because the illumination weights are calculated in the vertex shader and interpolated over the triangle. The corrected shader reference in shader-reference/ calculates the lighting at the fragment instead.

### C6. Sphere.java — per-frame draw

draw() calls glUseProgram, uploads MVP and all light/material uniforms, binds the position/colour/normal buffers and calls glDrawElements(GL_TRIANGLES, ...).

The uploaded draw method rebinds the colour attribute with three components even though it is declared as vec4 and initially bound with four. This is inconsistent; the corrected code should use COLOR_PER_VERTEX (4) whenever that buffer is rebound.

## D. Added touch extension

TouchRotationMyView.java is not copied from either ZIP. It is a new, self-contained extension of the lecture's drag-to-rotate idea:

- keeps the active pointer ID;
- initialises previous coordinates on ACTION_DOWN;
- maps horizontal drag to Y rotation and vertical drag to X rotation;
- handles pointer changes and cancel/up events;
- sends the new angle values to MyRenderer using queueEvent();
- requests a draw after the renderer state has been updated.

The extension uses an ES 3.0 context because the preserved mesh code uses 32-bit element indices. For an ES 2.0-only implementation, convert index arrays to ShortArray/ShortBuffer and use GL_UNSIGNED_SHORT.

## E. Corrected shader references and CPU equation tests

The shader-reference/ folder contains a distance-only point-light stage and a per-fragment Phong shader. Both keep the position, light and normal in eye space and reserve MVP for clip-space position.

The code-examples/ folder provides pure-Java lighting equations. LightingMathTest verifies the numerical behaviour without requiring Android, EGL or a GPU. It complements, rather than replaces, an Android build and visual inspection.


## F. Specular reflection added by the next lecture section

The specular lecture screenshots add a view-dependent lighting term. The important variables are the specular light colour, the light position, the viewer direction, the reflected direction and the shininess exponent.

At each surface point:

1. N is the unit surface normal.
2. L is the unit vector from the surface point toward the light.
3. R is the ideal reflection direction: reflect(-L, N).
4. V is the unit vector from the surface point toward the camera.
5. The alignment is max(dot(R,V),0).
6. Raise that alignment to the material shininess exponent alpha.
7. Multiply by the specular coefficient, light colour and point-light attenuation.

The source-level shader line is conceptually:

~~~glsl
float specularWeight =
    attenuation *
    pow(max(dot(reflectionDirection, viewDirection), 0.0),
        uMaterialShininess);
~~~

The Java program obtains program-specific uniform locations with glGetUniformLocation and uploads the specular colour, light position and shininess with glUniform4fv, glUniform3fv and glUniform1f.

The lecture screenshot uses a separate uSpecularLightLocation handle. The uploaded PhongReflection ZIP version uses its common uLightSourceLocation for both diffuse and specular light calculations. The dedicated lesson calls out this difference rather than treating the screenshot and archive as byte-for-byte identical.

## G. Full Phong model and multiple point lights

The final lecture screenshot combines:

- ambient material/light response;
- direct diffuse response from each point light;
- direct specular response from each point light.

The course equation places ambient outside the summation:

~~~text
I = ka La
    + sum over point lights m [
        attenuation(qm) *
        ( kd Ld,m max(N dot Lm, 0)
        + ks Ls,m max(Rm dot V, 0)^alpha )
      ]
~~~

The corresponding implementation references are:

- shader-reference/multi-light-phong.vert — passes eye-space position, normal and material colour to the fragment shader;
- shader-reference/multi-light-phong.frag — loops over two fixed point-light slots and accumulates attenuated diffuse and specular terms; global ambient is added once;
- code-examples/PhongLightingModel.java — CPU-side implementation of the same ambient + sum-of-direct-lights model;
- code-examples/MultiLightUniformData.java — packs light positions, diffuse colours, specular colours and attenuation vectors into contiguous arrays matching the GLSL vec3 uniform arrays.

The two-light shader cap is an OpenGL ES 2.0 portability choice. The number of uniform vectors available to a fragment shader is limited by the device. Query GL_MAX_FRAGMENT_UNIFORM_VECTORS and inspect link status before raising MAX_POINT_LIGHTS.

The new JUnit sources verify that the ambient term is not duplicated when another point light is added, that back-facing lights contribute no direct diffuse/specular term, and that the uniform arrays are packed in the expected order.
