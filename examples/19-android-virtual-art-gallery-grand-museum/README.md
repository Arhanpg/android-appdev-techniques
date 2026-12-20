# 19. From Virtual Art Gallery to Grand Art Museum — Canvas, OpenGL ES, Textures, Sensors, Mirrors and VR

This module documents the gallery assignments across **Course 1 — Introduction to Android Graphics**, **Course 2 — Android Graphics with OpenGL ES**, and **Course 3 — 3D Graphics in Android: Sensors and VR**, followed by the integrated **Grand Art Museum** creative showcase in the supplied Test2(8) project.

The key change in Test2(8) is not only a larger gallery scene. It also changes the app's information architecture: **Grand Art Museum is now the default home screen**, while the earlier gallery implementations remain available as separate destinations in the side navigation drawer.

The walkthrough is based on inspection of the supplied Test2(8) Android project, comparison with Test2(7), the three accompanying lesson videos and their subtitle transcripts, the Kotlin source, XML layouts, Gradle configuration and the saved unit-test report.

> **Scope note:** This is a course-level source walkthrough, not a claim that every optional extension in the assignment brief is fully implemented. The final section records which requested techniques are present in Test2(8), which are approximations, and what remains as a worthwhile engineering extension.

---

## 1. What Test2(8) adds

The project now presents four related gallery implementations and the earlier VR Campus example through one Android navigation shell.

| Screen | Course / stage | Rendering approach | What it demonstrates |
|---|---|---|---|
| Grand Art Museum | Final creative showcase | OpenGL ES 2.0 | First-person navigation, bird's-eye mode, side-by-side stereo, textured paintings, real-time mirror feed, glass display cases, custom artefacts and ceiling-light markers |
| Textured VR Gallery | Course 3 Capstone 3 | OpenGL ES 2.0 | Sensor-controlled overview, corridor walk, 2D texture tiling, wall/floor normals, paintings and a coloured Bezier vase |
| OpenGL ES Virtual Gallery | Course 2 Capstone 2 | OpenGL ES 2.0 | 2D plan, extruded 3D partitions, ECG wall art, Bezier vase, vertex-colour buffers and rotation |
| Virtual Art Gallery (Canvas) | Course 1 Capstone 1 | Android Canvas | 2D floor plan, projected 3D wireframe, ECG artwork, quaternion rotation and procedural wall decorations |
| VR Golden Gorilla Campus | Previous VR lesson example | OpenGL ES 2.0 | 360-degree campus panorama, transparent gorilla and avatar planes, Phong-style sphere, two eye targets and rotation-vector control |

The four gallery screens are intentionally separate. They are not four modes hidden inside one renderer: each screen has its own custom View or GLSurfaceView, geometry builder, renderer, controls and lifecycle handling.

### 1.1 Default screen and navigation structure

Test2(8) changes the launch destination from VR Golden Gorilla Campus to Grand Art Museum.

The layout inclusion order is deliberate:

1. The root FrameLayout includes the Grand Art Museum panel first and marks it visible.
2. The Textured VR Gallery, OpenGL ES Virtual Gallery, Canvas Virtual Art Gallery and VR Golden Gorilla Campus panels are included but start with visibility set to gone.
3. The side navigation drawer exposes each screen as a distinct menu item.
4. MainActivity calls showSection(layoutHomeFinalMuseum, "Grand Art Museum (Home)") after binding and setting up the screen controls.

The navigation entries added for the gallery family are:

- Grand Art Museum (Home)
- Textured VR Gallery
- OpenGL ES Virtual Gallery
- Virtual Art Gallery (Canvas)
- VR Golden Gorilla Campus

Earlier learning screens such as Binocular 3D Stereo View, cube/pyramid blending, textured pyramid, 3D logos, half cone, character V, pentagonal prism, ellipse, Canvas graphs and matrix/projection demonstrations remain in the drawer.

The key implementation locations are:

- MainActivity.kt — panel binding, initial route, sensor listener, drawer click routing and screen-specific controls.
- res/layout/activity_main.xml — FrameLayout containing the screen panels.
- res/menu/nav_menu.xml — drawer destinations and the checked home item.
- fragment_final_museum.xml and layout-land/fragment_final_museum.xml — the Grand Art Museum controls and responsive layouts.

The final museum panel owns its own OpenGLFinalMuseumSurfaceView. The earlier three gallery panels similarly own VirtualArtGalleryView, OpenGLGallerySurfaceView and OpenGLTexturedGallerySurfaceView.

### 1.2 Why the screen lifecycle matters

A multi-screen Android activity can retain views after the user navigates away. That does not mean every screen's animation timer or sensor-driven rendering should continue in the background.

The updated showSection method therefore:
- hides every gallery and course panel;
- reveals only the selected panel;
- updates the top app bar title;
- calls onResume on the selected GLSurfaceView;
- calls onPause on inactive GLSurfaceViews;
- starts the Canvas gallery timer only while the Canvas gallery is active;
- stops the Canvas timer when the user navigates elsewhere;
- resets sensor baseline state when entering a sensor-controlled gallery.

This keeps the app navigable without running every demonstration's timer at once.

---

# Part A — Course 1: Virtual Art Gallery with Android Canvas

## 2. Assignment objective

The first capstone asks for a virtual gallery built with Android Canvas drawing functions. It progresses from a two-dimensional floor plan to a three-dimensional-looking wireframe, an ECG painting mounted on a wall, quaternion animation and a decorated gallery.

The supplied Capstone 1 template is:

- https://github.com/bennyplo/Advanced-Android-MOOC-Capstone1

The implementation in Test2(8) is contained in VirtualArtGalleryView.kt and is hosted as a custom Android View in fragment_art_gallery.xml.

The Canvas solution is useful because it makes the geometric transformations visible without requiring a GPU shader. The program still stores gallery geometry in 3D-like coordinates, rotates those points and projects them into two-dimensional screen coordinates before asking Canvas to draw lines and filled paths.

## 3. Stage 1 — Build the 2D floor plan

### 3.1 Gallery topology

The Canvas gallery uses a 3 × 3 room arrangement with a central corridor. It has:

- four outer perimeter walls;
- four horizontal dividers across the left and right wings;
- six central corridor wall segments;
- deliberate gaps in the corridor walls to represent doorways.

The floor-plan builder returns 14 wall segments.

The model uses coordinates from -1.5 to +1.5 in both floor-plan axes. These are model coordinates, not pixels. The View scales them based on the smaller of the measured width and height, then places the plan around the view centre.

The key geometry data type is a pair of endpoints:

~~~kotlin
data class WallSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
)
~~~

The 2D mode uses a red anti-aliased Paint in stroke style. Each segment is sent to Canvas.drawLine, preserving the open door gaps in the layout.

### 3.2 Model-space to screen-space mapping

Let the view centre be (cx, cy), and let s be a scale selected from the available screen dimensions. The floor-plan projection is:

\[
x_{screen}=c_x+s x_{model}
\]

\[
y_{screen}=c_y+s y_{model}
\]

Android screen Y coordinates increase downward. This implementation's simple floor-plan layout therefore uses its own coordinate mapping rather than treating screen coordinates as a conventional Cartesian Y-up plane.

The 2D stage intentionally avoids depth, perspective and wall height. It gives the viewer a reliable top-down layout to compare against the later 3D view.

## 4. Stage 2 — Turn the floor plan into a 3D wireframe

### 4.1 Give the wall segments height

The Canvas implementation uses a wall half-height of 0.42 model units. For each segment, it constructs four corners:

\[
B_L=(x_1,y_1,-h)
\]

\[
B_R=(x_2,y_2,-h)
\]

\[
T_R=(x_2,y_2,+h)
\]

\[
T_L=(x_1,y_1,+h)
\]

The four points form a wall rectangle in the gallery's local 3D coordinate system.

The implementation projects each corner independently and draws the wall edges:
- a dark lower edge;
- a green upper edge;
- vertical green pillars joining top and bottom corners.

The result is a wireframe-like architectural view rather than a filled polygonal 3D renderer.

### 4.2 Rotate first, then project

Canvas cannot directly draw a 3D point. The view first rotates the point using a quaternion, then applies a perspective projection.

For a rotated point \(p'=(x',y',z')\), the implementation uses a camera-distance term \(D\) and a perspective factor:

\[
f=\frac{D}{\max(D-z',z_{min})}
\]

The projected screen point is:

\[
x_s=c_x+x'sf
\]

\[
y_s=c_y+y'sf
\]

The clamp on the denominator prevents the perspective factor from becoming unstable when geometry approaches or passes the camera plane.

The depth value is also returned from the projection helper. It is used by the next stage to order wall and artwork drawing.

### 4.3 Painter's algorithm for Canvas

Canvas does not provide a hardware depth buffer for these custom polygons. The implementation therefore uses a painter-style ordering:

1. Rotate and project each wall's four corners.
2. Average the four rotated Z values.
3. Create a renderable item containing that depth and the corresponding draw operation.
4. Do the same for wall artwork.
5. Sort renderables from back to front.
6. Draw the farthest geometry first and the nearest geometry last.

This is a practical solution for this simple gallery. It is not a replacement for a full Z-buffer: intersecting or deeply overlapping geometry can still require polygon splitting or a more accurate visibility solution.

## 5. Stage 3 — Mount the ECG signal on a gallery wall

### 5.1 The supplied data

The implementation includes the 122 integer samples from the Capstone 1 template's ECG dataset. The samples are converted to floating-point values in the range [0, 1].

Let the dataset be \(d_0,\dots,d_{n-1}\). The minimum and maximum are:

\[
d_{min}=\min_i d_i
\]

\[
d_{max}=\max_i d_i
\]

The normalized sample is:

\[
e_i=\frac{d_i-d_{min}}{\max(d_{max}-d_{min},1)}
\]

The max-min denominator guard avoids division by zero if all source values happen to be identical.

### 5.2 Convert the signal into a framed wall painting

The ECG is not drawn in the view's screen coordinates directly. It is defined on a local painting plane attached to a gallery wall.

The painting stores:
- a 3D centre;
- a horizontal unit axis along the wall;
- a vertical unit axis;
- half-width and half-height;
- background, foreground and frame colours.

A normalized local point \((u,v)\) on that artwork maps to the gallery as:

\[
P(u,v)=C+uW\hat{u}+vH\hat{v}
\]

where C is the painting centre, W/H are the half extents and the two unit axes define the painting plane.

The ECG samples are mapped across the horizontal range and normalized vertically. Each 3D point is then rotated and perspective-projected. A Path connects the projected samples, producing a continuous blue ECG trace on a white backing rectangle.

### 5.3 Why the painting must sit slightly in front of the wall

If a painting and the wall occupy exactly the same plane, their projected lines can overlap and flicker. In a hardware depth-buffer renderer this is called z-fighting. The Canvas implementation does not have a GPU depth buffer, but a small normal-direction offset is still a useful geometric convention and becomes important in the OpenGL stages.

The OpenGL versions place painting quads slightly in front of the corresponding wall surfaces and provide explicit normals for the chosen visible face.

## 6. Stage 4 — Animate rotation with a timer

The Canvas View owns a daemon Timer. It schedules updates roughly every 40 ms, giving an intended update cadence of about 25 frames per second.

The animation runs only in the quaternion-spin and decorated-gallery display modes. Each tick increments the spin angle using the configured spin speed, then calls postInvalidate so the Android UI thread redraws the custom View.

The timer is started when the View attaches or when the Canvas panel becomes active. It is cancelled when the View detaches or when the user navigates away.

This division is important:
- TimerTask updates the animation parameter.
- postInvalidate requests a redraw safely from the worker thread.
- onDraw performs all Canvas operations on the view's drawing thread.

## 7. Stage 5 — Quaternion rotation around (0.8, 0.5, 0.7)

### 7.1 Normalize the axis

The assignment vector is:

\[
a=(0.8,0.5,0.7)
\]

Its magnitude is:

\[
\|a\|=\sqrt{0.8^2+0.5^2+0.7^2}
=\sqrt{1.38}
\]

The Quaternion.fromAxisAngle helper normalizes the axis before constructing the quaternion:

\[
\hat{a}=\frac{a}{\|a\|}
\]

### 7.2 Construct the quaternion

For an angle \(\theta\) in radians, define:

\[
q=
\left(
\cos\frac{\theta}{2},
\hat{a}_x\sin\frac{\theta}{2},
\hat{a}_y\sin\frac{\theta}{2},
\hat{a}_z\sin\frac{\theta}{2}
\right)
\]

The first value is the scalar component; the remaining three values form the vector component.

The implementation uses the quaternion to rotate a 3D point through:

\[
p'=q(0,p_x,p_y,p_z)q^{-1}
\]

For unit quaternions, the inverse is the conjugate. Quaternion rotation preserves vector length, so it rotates the scene without scaling or shearing its geometry.

### 7.3 Compose user drag and assignment rotation

The base rotation is the assignment's diagonal-axis quaternion. Touch-drag yaw and pitch are converted into their own axis-angle quaternions and composed with the base orientation.

The composition order matters. Quaternion multiplication is not commutative:

\[
q_aq_b\ne q_bq_a
\]

Changing the order changes which coordinate frame the second rotation is applied in.

### 7.4 Fit the spinning gallery on screen

The Canvas implementation selects its projection scale from the measured View dimensions. The perspective denominator is bounded, and the camera distance is chosen to keep the rotated 3D wall structure on-screen.

The OpenGL course-2 implementation performs a related fit using its projection frustum and camera distance. Both implementations are solving the same practical problem: a rotating object must keep enough margin to avoid clipping at the screen edges.

## 8. Stage 6 — Decorate the Canvas gallery

The decorated mode defines multiple artwork placements in each room and on selected corridor faces. The artwork styles are generated programmatically rather than loaded as image textures.

The styles include:
- ECG waveform;
- diamond over rectangle;
- oval over rectangle;
- three vertical colour bands;
- Mondrian-like blocks;
- sunburst;
- concentric rings;
- stylised mountains;
- checker blocks;
- wave stripes.

Each artwork uses the local wall coordinate system, so the same projection and quaternion rotation are applied consistently to frames, backgrounds and foreground shapes.

The decorated mode also uses a translucent wall tint to distinguish wall planes from the artwork and to improve the perception of depth.

### Canvas module summary

The Canvas capstone demonstrates that a 3D scene can be represented as model-space points, transformed mathematically and projected into 2D paths. It is especially useful for learning coordinate systems, quaternion rotation and drawing order before moving to the OpenGL pipeline.

---

# Part B — Course 2: Virtual Gallery with OpenGL ES

## 9. Assignment objective and template

Course 2 replaces Canvas-based projection with the GPU graphics pipeline. The capstone asks for a 2D floor plan, a 3D floor plan with walls, an ECG painting, a Bezier vase, vertex-colour gradients and a decorated gallery.

The supplied Capstone 2 template is:

- https://github.com/bennyplo/Advanced-Android-MOOC-Capstone2

The implementation uses:
- GLGalleryGeometry.kt
- OpenGLGalleryRenderer.kt
- OpenGLGallerySurfaceView.kt
- BezierVase3D.kt

The surface view requests an OpenGL ES 2.0 context, sets its renderer and continuously renders frames. A Timer drives gallery rotation.

## 10. OpenGL ES renderer architecture

The Android view and GPU renderer are separated:

~~~text
MainActivity
   |
   +-- fragment_opengl_gallery.xml
   |      +-- mode buttons
   |      +-- play / pause / reset
   |      +-- rotation-speed SeekBar
   |
   v
OpenGLGallerySurfaceView
   |
   +-- EGL / GLES context
   +-- touch drag
   +-- rotation Timer
   |
   v
OpenGLGalleryRenderer
   |
   +-- GLGalleryBuilder
   |      +-- 2D floor-plan mesh
   |      +-- 3D wall + floor mesh
   |      +-- ECG frame and line meshes
   |      +-- pedestal meshes
   |      +-- decorative mesh
   |
   +-- BezierVase3D
   |
   +-- view / projection / model matrices
   |
   v
Vertex buffers + colour buffers + index buffers
   |
   v
Vertex shader -> primitive assembly -> rasterization -> fragment shader
~~~

The surface view creates an ES 2.0 context with an RGBA8 colour configuration and a 16-bit depth buffer. The Renderer callbacks create the scene data when the surface is available, adjust viewport/projection after the surface changes, and draw the selected gallery mode.

## 11. Stage 1 — Build the 2D floor plan with coloured geometry

The GLGalleryBuilder uses the same 14-segment room/corridor topology as the Canvas capstone, but maps it into the OpenGL XZ floor plane.

The 2D mode is implemented as flat quads positioned in a single plane. Each wall segment has a thickness value. Its perpendicular offset is derived from the normalized perpendicular direction to the segment:

\[
d=(\Delta x,\Delta z)
\]

\[
\hat{n}=\frac{(-\Delta z,\Delta x)}{\sqrt{\Delta x^2+\Delta z^2}}
\]

The two side boundaries of the thin wall strip are formed by offsetting the segment endpoints in opposite directions along \(\hat n\). Each rectangle is split into two triangles.

The mesh stores:
- three position floats per vertex;
- four colour floats (RGBA) per vertex.

The vertex shader multiplies the incoming position by uMVPMatrix and forwards the per-vertex colour to the fragment shader. The fragment shader outputs the interpolated colour.

This is a direct implementation of a colour buffer: the colour is data attached to vertices rather than a single fixed colour uniform for the entire object.

## 12. Stage 2 — Extrude walls and add the floor

The course-2 room plan uses:
- gallery half-size 2.6 world units;
- floor at Y = -0.55;
- wall height 1.15;
- wall top at Y = 0.60.

A wall segment becomes a solid box. The box builder computes its minimum and maximum X/Y/Z coordinates and emits:
- top face;
- bottom face;
- front face;
- back face;
- left face;
- right face.

Each face is a quad split into two triangles. The helper assigns different RGB values to top and side faces. This makes the wall thickness and orientation visible even without a real lighting shader.

The gallery floor is a dark charcoal quad, with an optional purple accent wing. The renderer can show the plain or decorated version of the wall mesh.

### 12.1 Why separate meshes?

The implementation stores the floor plan, walls, ECG backing, ECG line, pedestals and decorations as independently drawable meshes. This keeps the render sequence understandable and allows the same scene to be reused across multiple assignment stages.

The renderer's GalleryMode enum contains:
- FLOOR_PLAN_2D
- WALLS_3D
- ECG_WALL
- VASE_ONLY
- FULL_GALLERY

Each button selects one mode rather than maintaining separate Activity instances.

## 13. Stage 3 — Mount the ECG signal in the OpenGL gallery

The ECG line uses the same 122 integer samples from the template. The samples are normalized to [0, 1], mapped to the desired width and height of the wall painting and converted to a GL_LINE_STRIP mesh.

The wall frame uses a light backing rectangle, with the ECG trace drawn on top. It is positioned a small distance in front of the wall to avoid depth overlap.

A line strip is not a triangle surface. It is a continuous sequence of connected line segments, which is appropriate for the ECG trace. The backing rectangle is drawn as triangles.

## 14. Stage 4 — Construct the Bezier vase

This is one of the main geometry exercises in Course 2.

### 14.1 Bezier profile

The vase cross-section uses 16 control points in the XZ plane, defining five cubic Bezier segments. Each segment uses four control points and is evaluated at ten sample values in the supplied configuration.

For a cubic Bezier curve with control points \(P_0,P_1,P_2,P_3\):

\[
B(t)=(1-t)^3P_0
+3(1-t)^2tP_1
+3(1-t)t^2P_2
+t^3P_3
\]

where \(0\le t\le 1\).

The code samples each segment and collects the 2D profile points. The profile centroid is calculated and subtracted so the vase rotates around its own centre instead of orbiting around an arbitrary origin.

With five segments and ten samples per segment, the generated profile contains 50 ring points.

### 14.2 Generate layers along Y

The 2D Bezier profile is repeated across 21 vertical layers. The layer parameter is normalized:

\[
v=\frac{l}{20}
\]

\[
y_{param}=2v-1
\]

The assignment's radial wave is:

\[
r(y)=\sin(2y)+1.8
\]

For each point on the profile, the radius wave scales the X and Z coordinates. The Y coordinate is scaled by the vase's vertical scale.

The sinusoidal radial factor produces the vase's fluted silhouette while the Bezier profile controls the overall outline.

### 14.3 Vertex-colour gradient

Each layer receives an interpolated colour:

\[
C(v)=(1-v)C_{bottom}+vC_{top}
\]

The default capstone vase blends red at the bottom to yellow at the top. A small side-dependent lobe shade differentiates the Bezier lobes visually.

This is vertex-colour shading, not texture mapping. The GPU interpolates the per-vertex RGBA colour across each triangle.

### 14.4 Mesh count and index buffer

The side surface has:

\[
21\times50=1050
\]

ring vertices. One additional vertex closes the bottom centre, giving 1051 vertices.

Each adjacent pair of layers is joined around the ring. There are 20 layer intervals and 50 profile edges. Each cell is triangulated into two triangles:

\[
20\times50\times2=2000\text{ triangles}
\]

\[
2000\times3=6000\text{ side indices}
\]

The bottom cap adds 50 triangles:

\[
50\times3=150\text{ indices}
\]

Total:

\[
6000+150=6150\text{ indices}
\]

The renderer uses a 16-bit index buffer and GLES20.glDrawElements with GL_TRIANGLES. The maximum generated index remains below the 1051-vertex count, so it is within the unsigned-short index range.

### 14.5 Vase and cube placement

The gallery renderer builds a dark pedestal cube and translates the vase above it. It also adds a second, smaller vase in a side area with a magenta-to-cyan gradient.

The vase itself is built in local coordinates. The renderer applies a model transform to place it in the gallery, then combines the model with view and projection matrices:

\[
MVP=PVM
\]

### 14.6 Important distinction: colour geometry versus lit geometry

The Course 2 vase renderer passes vertex colours to a simple colour fragment shader. The vase's shape and gradient are therefore visible, but this particular BezierVase3D class does not carry a normal buffer or evaluate the Phong diffuse/specular equations.

The later Grand Art Museum does use a separate normal-and-colour mesh path for its procedural artefacts. Do not treat the two lighting implementations as identical.

## 15. Stage 5 — Decorate the OpenGL gallery

The full-gallery mode adds wall-mounted colour decorations, multiple pedestals and vases. The renderer combines the base wall mesh, ECG frame/line, vase meshes and decoration mesh.

The animation timer advances the gallery Y rotation when animation is enabled. Touch dragging adjusts yaw and pitch. The screen includes:
- 2D plan;
- 3D walls;
- ECG wall;
- vase-only;
- full gallery;
- play, pause, reset;
- rotation-speed SeekBar.

### Course 2 module summary

This capstone introduces indexed triangle meshes, vertex-colour buffers, 3D extrusion, model/view/projection matrices, line rendering, Bezier sampling and a custom procedural surface of revolution/fluted mesh.

---

# Part C — Course 3, Capstone 3 Part 1: Textured and Sensor-Controlled Gallery

## 16. Assignment objective and template

The first part of Course 3 extends the OpenGL gallery with rotation-vector sensor control, texture-mapped paintings, textured floor and walls, and a more realistic corridor architecture.

The supplied Capstone 3 template is:

- https://github.com/bennyplo/Advanced-Android-MOOC-Capstone3

The Test2(8) implementation uses:
- TexturedGalleryGeometry.kt
- OpenGLTexturedGalleryRenderer.kt
- OpenGLTexturedGallerySurfaceView.kt
- MainActivity sensor callbacks
- portrait and landscape XML layouts
- drawable texture and painting assets

The renderer uses OpenGL ES 2.0. The course brief sometimes mentions GLES32 in its pseudocode, but the submitted project uses GLES20 APIs and shaders, which are sufficient for this texture-mapping example.

## 17. Stage 1 — Texture mapping the floor and walls

### 17.1 Separate texture slots

TexturedGalleryBuilder defines eight texture slots:

| Slot | Texture | Purpose |
|---:|---|---|
| 0 | cap3_tex_floor | Floor surface |
| 1 | cap3_tex_interior | Interior partition walls |
| 2 | cap3_tex_exterior | Outer perimeter walls |
| 3 | cap3_tex_wood | Wooden display pedestal |
| 4 | cap3_painting_geometric | Geometric painting |
| 5 | cap3_painting_stars | Spiky-star painting |
| 6 | cap3_painting_moon | Moon/comet painting |
| 7 | cap3_painting_wave | Wave/flame painting |

The builder generates one texture handle per image and uses the slot number consistently in the renderer.

### 17.2 A mesh carries three attributes

TexturedGalleryMesh stores:
- vertex positions (XYZ);
- texture coordinates (UV);
- vertex normals (XYZ).

The three arrays are converted into direct native-order FloatBuffers. The draw function binds each buffer to its matching vertex attribute location.

The triangle list is non-indexed in these mesh builders. Each quad is expanded into six vertices, representing two triangles.

### 17.3 Repeating floor tiles

The assignment requests a 4 × 4 tile layout for the floor. The floor's UV coordinates therefore span from 0 to 4 rather than from 0 to 1:

\[
(u,v)\in[0,4]\times[0,4]
\]

The floor mesh covers the entire floor rectangle. OpenGL repeats the texture four times across U and four times across V.

### 17.4 Repeating interior wall texture

Interior walls use the requested 2 × 4 repeat pattern:

\[
(u,v)\in[0,2]\times[0,4]
\]

This produces two texture repeats horizontally and four vertically on each wall face.

### 17.5 Exterior wall texture

The exterior wall uses one texture tile:

\[
(u,v)\in[0,1]\times[0,1]
\]

### 17.6 Texture wrap mode

For the tiled floor and interior/exterior surfaces, the loader configures GL_TEXTURE_WRAP_S and GL_TEXTURE_WRAP_T to GL_REPEAT. This allows UV values greater than 1 to repeat the original image.

Painting images use GL_CLAMP_TO_EDGE so the painting edge does not tile around its borders.

The loader also disables Android bitmap density scaling by setting BitmapFactory.Options.inScaled to false. This avoids Android density conversion changing the intended image pixel dimensions during texture upload.

The Capstone 3 assignment notes say not to recycle the decoded bitmap inside its texture-load method. The implementation follows that instruction. A production implementation should still manage CPU bitmap lifetime deliberately after the upload has been completed and verified.

## 18. Stage 2 — Build thick 3D walls and preserve doorway openings

The textured builder does not use a single flat quad for each wall segment. It constructs a wall box with thickness and separate faces:
- front;
- back;
- left cap;
- right cap;
- top.

The wall builder gives every face its own normal direction. For example:

| Face | Normal |
|---|---|
| Front | (0, 0, +1) |
| Back | (0, 0, -1) |
| Left | (-1, 0, 0) |
| Right | (+1, 0, 0) |
| Top | (0, +1, 0) |

The floor normal points upward. Each wall uses its own geometry buffer, UV buffer and normal buffer. This is exactly why the implementation builds the floor, interior walls and exterior walls separately: each group has a different texture, tiling pattern and face layout.

The inner partition wall segments leave gaps in the central corridor. These are genuine absent wall geometry, not black rectangles painted over a continuous wall.

## 19. Stage 3 — Hang textured paintings

Each painting is a textured quad defined by four 3D corners and one normal vector. It is positioned slightly in front of the corresponding wall.

The painting builder places the geometric abstract, stars, moon/comet and wave/flame pictures on selected corridor and outer wall faces.

A painting quad is expanded into two triangles:
- triangle 1: corners 0, 1, 2;
- triangle 2: corners 0, 2, 3.

The same UV order is assigned to the vertices so the painting image does not flip or stretch unexpectedly.

The renderer binds the selected texture slot, enables the position/UV/normal attributes, supplies the two matrices and draws six vertices.

## 20. Stage 4 — Sensor control, overview and walk-in camera

The Textured VR Gallery exposes three viewing modes:

1. OVERVIEW_3D — an elevated, orbitable architectural view.
2. CORRIDOR_WALK — an eye-level camera inside the corridor, looking down the gallery.
3. BINOCULAR_VR — two side-by-side eye views.

The surface view can also respond to touch drag. In the overview, drag changes model rotation; in walk-in mode, sensor yaw and pitch control the camera direction.

The renderer has a Timer for automatic vase and gallery rotation. Play enables it, Pause stops it, Reset restores the initial view. A checkbox toggles sensor control.

## 21. Sensor pipeline

MainActivity registers a SensorEventListener for TYPE_ROTATION_VECTOR while the Activity is resumed.

The core conversion sequence is:

~~~kotlin
val rotationMatrix = FloatArray(9)
SensorManager.getRotationMatrixFromVector(
    rotationMatrix,
    event.values
)

val orientation = FloatArray(3)
SensorManager.getOrientation(
    rotationMatrix,
    orientation
)
~~~

The three orientation values are converted from radians to degrees. They are then compared to a baseline captured after the sensor settles.

### 21.1 Baseline stabilization

On resume or when sensor control is re-enabled, the Activity:
- records the resume timestamp;
- waits at least 250 ms;
- compares consecutive yaw, pitch and roll values;
- requires each normalized angular difference to stay below 0.8 degrees;
- locks the current stable orientation as the new baseline.

The actual change passed to the renderer is the current orientation minus that baseline. Angle deltas are normalized into the range -180° to +180°, so a wrap from 179° to -179° is treated as a small two-degree change.

This avoids a sudden camera jump after the Activity returns from the background.

### 21.2 Lifecycle handling

The sensor listener is registered in onResume and unregistered in onPause. The corresponding GLSurfaceView timer is also started/stopped according to the active panel.

A device may not have a rotation-vector sensor. A robust production UI should check whether the sensor is available and expose a graceful manual-touch fallback rather than leaving a checkbox that appears active but has no sensor source.

### 21.3 Display orientation limitation

The supplied integration extracts orientation directly from the rotation-vector matrix. It does not remap the sensor coordinate system based on the current display rotation. In landscape, pitch and yaw may therefore feel rotated relative to the screen.

A production version should use SensorManager.remapCoordinateSystem with the current display rotation before deriving the orientation angles, and test portrait, landscape-left, landscape-right and reverse portrait.

## 22. Important distinction: the submitted stereo mode

The Textured VR Gallery's binocular mode renders the left and right eye views in separate screen viewports using small horizontal eye offsets. It does not allocate two dedicated off-screen eye framebuffers in this renderer.

This is a side-by-side stereo viewport demonstration, not the two-FBO pipeline described in the Course 3 binocular assignment or in Module 18. The Grand Art Museum repeats the side-by-side viewport approach. The mirror uses its own independent framebuffer, but that mirror framebuffer is not the same thing as a left-eye/right-eye framebuffer pair.

This distinction matters when explaining or extending the source: a framebuffer for a mirror texture does not automatically satisfy a two-eye off-screen stereo-render requirement.

---

# Part D — Test2(8) Grand Art Museum: The New Home Screen

## 23. What the final creative showcase adds

The Grand Art Museum consolidates the gallery techniques and adds the final-creative-assignment-style features:

- first-person gallery navigation;
- bird's-eye architectural overview;
- sensor-based view rotation;
- touch-drag view adjustment;
- D-pad movement;
- a live mirror texture rendered through an FBO;
- multiple framed wall paintings;
- a Bezier vase on a wooden display plinth;
- four additional procedural artefacts;
- transparent glass display cases;
- visible overhead light orbs;
- ambient/diffuse-like multi-light shading;
- a side-by-side binocular presentation mode.

The final museum screen is the default home destination in Test2(8). The earlier Canvas, Course 2 OpenGL and Course 3 textured galleries are still accessible in the drawer.

## 24. FinalMuseumBuilder geometry

FinalMuseumBuilder uses:
- gallery half-size 3.1 units;
- floor Y = -0.60;
- wall height 1.38;
- an explicit mirror plane offset near the north wall.

The builder creates:
- a textured floor mesh;
- thick textured interior and exterior walls;
- all dark-wood pedestals;
- coloured frames and wall-top caps;
- seven textured painting quads;
- one mirror display quad;
- five glass display cases;
- a set of procedural artefact meshes.

### 24.1 Seven paintings

The final builder includes seven placements:
- geometric abstract;
- multicolour mosaic dots;
- moon/comet;
- spiky stars;
- wave/flame;
- additional stars in one central alcove;
- additional moon/comet in the opposite alcove.

The new cap4_painting_dots texture is the extra painting texture introduced by the final museum. The artwork quads use a separate frame/cap mesh so the painting image and its physical-looking frame can be adjusted independently.

### 24.2 Pedestals and architectural trim

The central atrium has a stepped plinth and a taller wooden pedestal. Four other smaller pedestals sit in the side alcoves. The wall caps and metallic picture-frame geometry are generated separately and drawn as per-vertex colour meshes.

Keeping the trim and paintings separate makes it easier to update the wall material or artwork without rebuilding the frame data.

## 25. Five display artefacts

The Grand Art Museum uses a central vase and four additional generated objects.

| Artefact | Geometry | Visual role |
|---|---|---|
| Bezier vase | Five-segment Bezier profile expanded into layered rings | Main atrium sculpture |
| Silver sphere | Parametric sphere triangles with metallic banding | Chrome-like orb |
| Ruby crystal | Faceted octahedral/crystal triangles | Crimson side sculpture |
| Sapphire globe | Parametric sphere with blue procedural colour variation | Blue side artefact |
| Twisted prism | Eight vertical levels, five sides and progressive angular twist | Emerald/violet/gold geometric sculpture |

The four non-vase objects are generated using procedural geometry. They do not require imported model files.

The sphere builder evaluates latitude/longitude bands and expands each cell into two triangles. The ruby crystal uses upper and lower triangles around a ring. The twisted prism creates one ring at each vertical level and offsets its angular position as height increases.

Every colour mesh has:
- vertex positions;
- RGBA colours;
- vertex normals.

The final museum's colour shader receives all three attributes. It calculates a diffuse factor and a specular term using a reflected light vector. The textured-surface shader uses its own position, UV and normal attributes.

## 26. Textured walls and paintings in the final museum

The final museum reuses the Capstone 3 texture family and adds the mosaic-dots painting. It creates nine texture handles:

| Texture slot | Resource |
|---:|---|
| 0 | cap3_tex_floor |
| 1 | cap3_tex_interior |
| 2 | cap3_tex_exterior |
| 3 | cap3_tex_wood |
| 4 | cap3_painting_geometric |
| 5 | cap3_painting_stars |
| 6 | cap3_painting_moon |
| 7 | cap3_painting_wave |
| 8 | cap4_painting_dots |

The first three materials use repeating texture coordinates. Painting textures use edge clamping. The textured meshes are sent to a shader that calculates world position and transformed normal before evaluating lighting.

The shader's model position comes from:

\[
P_{world}=M P_{local}
\]

The view/projection position comes from:

\[
P_{clip}=P V M P_{local}
\]

This distinction is central to correct lighting: the light should be evaluated in a consistent coordinate space rather than accidentally rotating with the viewer's camera.

## 27. Lighting: what the final renderer really does

The final museum fragment shaders implement ambient plus multiple diffuse-like point-light contributions. The textured shader evaluates three positions:
- (0, 2.2, 0);
- (-1.8, 1.9, -1.8);
- (+1.8, 1.9, +1.8).

Each light direction is computed from the fragment's world position to the light position. The diffuse factor uses the Lambert term:

\[
D=\max(N\cdot L,0)
\]

The shader combines the three weighted diffuse contributions with a material-specific ambient factor and clamps the result before multiplying the texture RGB.

The coloured-artefact shader adds a specular reflection term:

\[
R=reflect(-L,N)
\]

\[
S=\max(R\cdot V,0)^{18}
\]

This creates a highlight on the coloured procedural artefacts.

### 27.1 Nine light orbs are visual markers

The renderer also creates nine small white sphere meshes at ceiling positions. These are visible light markers. They are not nine independently evaluated light sources in the textured fragment shader.

### 27.2 Difference from the four-spotlight assignment

The final assignment brief asks for at least four spotlights, a 30-degree cutoff and a direction vector for each spotlight. The supplied Test2(8) fragment shader does not currently implement the spotlight cone test. It implements ambient and three diffuse-like point-light contributions, while the nine white orbs are visual markers.

A full spotlight implementation would add, per light:
- light position;
- normalized spotlight direction;
- cutoff angle or cosine cutoff;
- optional smooth penumbra/exponent;
- distance attenuation;
- cone attenuation based on the dot product between the spotlight axis and the light-to-fragment direction.

For a spotlight direction \(\hat{s}\) and vector \(\hat{d}\) from the light toward the surface:

\[
\cos\theta=\hat{s}\cdot\hat{d}
\]

A fragment is outside the cone when:

\[
\cos\theta < \cos(\phi)
\]

where \(\phi\) is the cutoff angle. Comparing the cosine avoids calling acos for every fragment. The current implementation has not yet added this cone calculation; the README records it as a next-step requirement rather than claiming it is complete.

## 28. Live mirror using a framebuffer object

The Grand Art Museum creates a 256 × 256 framebuffer target for its mirror.

The mirror resource consists of:
- a framebuffer object;
- an RGBA colour texture;
- a depth renderbuffer.

The colour texture uses linear filtering and clamp-to-edge wrapping. The depth renderbuffer uses a 16-bit depth format.

Each frame is rendered in two phases.

### 28.1 Reflection-camera pass

The renderer:
1. Binds the mirror framebuffer.
2. Sets a 256 × 256 viewport.
3. Clears its colour and depth buffers.
4. Creates a projection matrix for the mirror camera.
5. Positions that camera at the mirror's location and points it back into the gallery.
6. Draws the gallery scene without drawing the mirror surface itself.

Excluding the mirror quad prevents the mirror from sampling its own previous image and creating a feedback loop.

### 28.2 Main scene pass

The renderer binds the default framebuffer, clears the display and draws the active camera mode. The mirror quad binds the mirror texture and displays the off-screen image on the wall.

This is a render-to-texture mirror feed. It demonstrates the framebuffer pipeline from Module 16, but it uses a fixed mirror-view camera rather than calculating a mathematically exact reflected camera transform from the viewer position and mirror plane.

### 28.3 Mirror limitations

The supplied renderer does not check the mirror framebuffer's completeness status after attachment. It should do so before using the target. A robust implementation should also handle resize/context recreation, delete the old texture/renderbuffer/framebuffer on the GL thread and ensure the mirror pass uses an appropriate reflected camera and clipping strategy.

## 29. Transparent glass display cases

The museum creates five transparent display-case meshes:
- one tall centre vitrine over the vase;
- four smaller cases around the side artefacts.

The renderer enables source-alpha blending and draws the cases with depth writes disabled. The blend equation is:

\[
C_{out}=\alpha_s C_s+(1-\alpha_s)C_d
\]

Disabling depth writes during the transparent pass reduces the risk that a transparent front face blocks later transparent faces. Depth testing remains relevant, so object ordering and geometry design still matter.

The current cases are translucent coloured geometry. They do not simulate physically based refraction, Fresnel reflection, thickness, roughness or environment reflections.

## 30. Museum camera modes and navigation

The final renderer exposes three modes.

### FIRST_PERSON

- Camera position follows playerX/playerZ.
- The camera height is floor Y plus 0.74.
- Yaw and pitch determine the look direction.
- The D-pad calls movePlayer with forward/backward and strafe amounts.
- Player coordinates are clamped to a safe bounding box inside the museum extents.

The movement calculation uses yaw to form horizontal forward and right vectors. The position update is then constrained by gallery bounds.

This provides a first-person gallery walkthrough. It is a bounded movement model, not full collision detection against every wall segment. A next version can add room-aware collision tests and door passage checks.

### BIRDS_EYE

- Uses an elevated camera and wider view framing.
- Applies overviewRotX and overviewRotY to the model.
- Supports touch drag and sensor rotation.
- Displays the room structure, paintings, central vase, mirror and display cases from above.

### VR_BINOCULAR

- Divides the display width into left and right halves.
- Computes a small horizontal eye offset for each pass.
- Draws the first-person scene into each viewport.

This is a side-by-side stereo preview using two camera offsets. It is not a dedicated pair of off-screen left/right eye FBOs. The mirror FBO is independent and is used in each main eye pass.

## 31. Sensor and touch controls in the Grand Art Museum

The final museum provides:
- First-Person button;
- Bird's-Eye button;
- VR Stereo button;
- left/forward/back/right D-pad;
- reset button;
- rotation-vector sensor checkbox.

The sensor listener is shared across Grand Art Museum, Textured VR Gallery and VR Campus. It only forwards orientation updates to the renderer whose panel is currently visible and whose sensor checkbox is enabled.

Touch dragging is implemented by the OpenGLFinalMuseumSurfaceView. In bird's-eye mode, it rotates the overview camera. In first-person and stereo modes, it changes yaw and pitch.

The D-pad moves the player by a small world-space step. Reset returns player position, yaw/pitch/roll and bird's-eye angles to their starting values.

---

# Part E — 3D File Import Lessons: STL, OBJ and MTL

## 32. Why the supplied lesson videos matter

The three accompanying lesson videos/subtitle files cover importing externally created 3D models. These lessons complement the procedural geometry used by the art-gallery project.

A procedural vase, sphere, crystal or prism is generated from code. A model imported from a DCC tool such as Blender or another 3D authoring package arrives as a file that must be parsed into the renderer's vertex, normal, index and texture buffers.

The distinction is:

| Workflow | Geometry source | Typical use |
|---|---|---|
| Procedural geometry | Kotlin functions and equations | Bezier vase, sphere, crystal, prism |
| STL import | Triangle-facet file | Simple CAD/3D-printable shape, usually no standard material/texture |
| OBJ import | Indexed vertices/faces plus optional UV/normals | Reusable coloured/textured objects |
| MTL import | Material library linked by OBJ | Ambient/diffuse/specular values, opacity and diffuse texture filename |

**Important source-audit finding:** The Test2(8) source tree inspected for this module contains the procedural gallery geometry and texture-loading classes described above. It does not contain a complete STL/OBJ/MTL parser implementation. The uploaded subtitle transcripts explain those file-import lessons; they should not be mistaken for code already integrated into the current Grand Art Museum.

## 33. STL: triangle-facet mesh import

STL is a triangle-based surface representation. Each facet describes a normal and three vertices. STL does not provide the same standard material/UV workflow as OBJ/MTL.

### 33.1 ASCII STL

The ASCII representation uses structured text:
- solid / endsolid;
- facet normal;
- outer loop;
- three vertex lines;
- endloop;
- endfacet.

The parser reads each facet and stores its triangle positions and normal.

### 33.2 Binary STL

A binary STL file has:
- an 80-byte header;
- a 4-byte unsigned triangle count;
- a sequence of 50-byte triangle records.

Each triangle record contains:
- 12 bytes for the normal (three 32-bit floats);
- 36 bytes for the three vertices (nine 32-bit floats);
- 2 bytes for the attribute field.

The lesson describes reading 32-bit values and converting their raw IEEE-754 bit pattern to floats.

### 33.3 Deduplicate vertices and create an index buffer

If the file repeats the same coordinates in multiple triangles, the parser can search previously seen vertices and reuse their index. Unique positions are stored once, while each triangle adds indices into the shared array.

If normals are absent or unusable, calculate a face normal:

\[
N=(B-A)\times(C-A)
\]

Then normalize:

\[
\hat{N}=\frac{N}{\|N\|}
\]

This produces a flat-shaded face normal. Smooth shading requires normal averaging or a more deliberate vertex-normal strategy.

### 33.4 Centre and scale the imported model

The lesson calculates the model's centroid and maximum extent. It then subtracts the centroid and scales the model to fit the renderer's target size.

This is a useful normalization step because models downloaded from different sources can have radically different unit scales and origins.

## 34. OBJ: vertices, UVs, normals and faces

OBJ is a text-based geometry format. Common records include:

| Record | Meaning |
|---|---|
| v | Vertex position |
| vt | Texture coordinate |
| vn | Normal vector |
| f | Face indices |
| o | Object name |
| mtllib | Material library filename |
| usemtl | Active material name |

### 34.1 OBJ indices are one-based

OBJ face indices begin at 1. Kotlin arrays and OpenGL vertex buffers use zero-based indexing. Each parsed position index must therefore be converted:

\[
index_{buffer}=index_{obj}-1
\]

OBJ face references can include:
- vertex only: v;
- vertex/texture: v/vt;
- vertex//normal: v//vn;
- vertex/texture/normal: v/vt/vn.

The parser must distinguish the format before reading optional fields.

### 34.2 Triangulate polygon faces

OpenGL ES 2.0 draws triangles, not arbitrary polygons. A quad with vertices 1, 2, 3 and 4 can be split into:

\[
(1,2,3)
\]

\[
(1,3,4)
\]

For a convex n-gon, a triangle fan is a common simple triangulation. Concave polygons require a more robust triangulator.

### 34.3 Rebuild per-vertex attributes correctly

OBJ position, UV and normal indices are independent. One logical rendered vertex is therefore the combination of a position index, UV index and normal index.

A parser that deduplicates only by position can accidentally merge vertices that require different UV seams or normals. A robust implementation keys vertices by the full attribute tuple and emits aligned buffers.

### 34.4 Missing normals

If an OBJ file contains no normals, derive triangle normals from the face vertices. For smooth shading, accumulate normals across adjacent faces that share the intended smoothing group, then normalize.

## 35. MTL: material libraries

An OBJ file can refer to an MTL material library through mtllib. The usemtl record selects a named material for subsequent faces.

The video subtitles cover these common MTL fields:

| MTL token | Meaning |
|---|---|
| newmtl | Starts a named material definition |
| Ka | Ambient reflectance colour |
| Kd | Diffuse reflectance colour |
| Ks | Specular reflectance colour |
| Ns | Specular exponent / shininess |
| d | Opacity (1 opaque, 0 transparent) |
| illum | Illumination-model identifier |
| map_Kd | Diffuse texture map filename |

An ObjMaterial-style Kotlin data class can hold these values. The OBJ loader can parse the MTL file, resolve the material name used for each face, load the diffuse texture and build per-vertex/per-face buffers that pass material parameters to the shader.

### 35.1 Material texture resolution

MTL texture paths are normally relative to the MTL file's location. A robust loader must resolve the path relative to the selected document or imported asset directory, rather than assuming that the app has a direct file-system path.

If the MTL file references multiple images, the importer must retain the relationship between material names and texture handles.

## 36. Modern Android file-picker recommendation

The lesson subtitles describe asking for broad external-storage read permission. That was common in older Android projects, but a new app targeting recent Android versions should prefer the Storage Access Framework for user-selected model and material files.

A modern flow is:
1. Launch Intent.ACTION_OPEN_DOCUMENT.
2. Add Intent.CATEGORY_OPENABLE.
3. Set an appropriate MIME type or use */* with EXTRA_MIME_TYPES.
4. Receive the selected content URI.
5. Open it through ContentResolver rather than converting it to a hard-coded filesystem path.
6. Take persistable URI permission if the app needs access after a reboot.
7. Resolve related OBJ/MTL/texture resources with a deliberate import strategy.

This avoids requesting broad access to every file on the device merely to open one user-selected model. Android's official file-picker guidance explains the URI permission model and document-provider workflow.

References:
- https://developer.android.com/guide/components/intents-common.html
- https://developer.android.com/training/data-storage/shared/documents-files

---

# Part F — Source Audit and Engineering Notes

## 37. What is implemented in Test2(8)

| Assignment feature | Evidence in Test2(8) | Status |
|---|---|---|
| Canvas 2D floor plan | 14 line segments, 3×3 room/corridor layout | Implemented |
| Canvas projected 3D wireframe | Rotated wall corners and perspective projection | Implemented |
| ECG wall artwork | 122-sample dataset, normalized and projected on wall | Implemented |
| Canvas timer animation | TimerTask, speed setting and redraw | Implemented |
| Quaternion axis (0.8,0.5,0.7) | Unit quaternion from normalized axis-angle | Implemented |
| Canvas decorations | Multiple procedural artwork styles and framed placements | Implemented |
| OpenGL 2D floor plan | Vertex positions and per-vertex colour buffer | Implemented |
| OpenGL 3D walls and floor | Extruded boxes, doorway gaps and floor quad | Implemented |
| OpenGL ECG artwork | Frame backing and line strip mesh | Implemented |
| Bezier vase | Five cubic Bezier segments, 21 layers, sine radius, colour gradient, index buffer | Implemented |
| Course 3 tiled floor/walls | 4×4 floor, 2×4 interior, 1×1 exterior texture coordinates | Implemented |
| Textured paintings | Seven quads in final museum, wall-mounted and framed | Implemented |
| Rotation-vector control | TYPE_ROTATION_VECTOR, baseline and active-screen dispatch | Implemented |
| Textured gallery overview/walk/stereo | Three view modes | Implemented |
| Museum first-person and bird's-eye | Camera modes and player movement | Implemented |
| Mirror feed | One 256×256 colour/depth FBO rendered from mirror camera | Implemented as a rendered mirror view |
| Glass display cases | Five translucent colour meshes | Implemented as transparent geometry |
| Custom artefacts | Sphere, crystal and twisted prism | Implemented procedurally |
| Stereo FBO pair for museum | Final museum uses side-by-side viewports and eye offsets, not two eye FBOs | Not implemented in this renderer |
| Four spotlights with 30° cone | Current final shader has three diffuse-like point-light terms; nine white orbs are visual markers | Not implemented as specified |
| OBJ/MTL/STL import | Explained in lesson transcripts, but no parser class in Test2(8) source tree inspected | Not implemented in this project snapshot |

This status table is deliberately explicit. It separates the actual source from the additional requirements described in the assignment brief.

## 38. Engineering improvements worth doing next

### 38.1 Upgrade the museum's VR path to real eye framebuffers

For a fully off-screen binocular pipeline:
- allocate one colour/depth FBO per eye;
- use each eye's own viewport dimensions and aspect ratio;
- render the complete museum scene into the left FBO;
- render the complete museum scene into the right FBO;
- bind the default framebuffer;
- composite the two FBO textures to their respective screen halves.

The mirror render target should remain separate from the eye targets. A mirror FBO and a stereo-eye FBO pair serve different purposes.

### 38.2 Implement actual spotlights

The existing white ceiling spheres are visual indicators, not the light computation. Add at least four independently parameterized spotlights with position, direction, cutoff, colour and attenuation. Prefer cosine threshold comparisons to per-fragment acos calls.

### 38.3 Improve the live mirror

Check the mirror FBO with glCheckFramebufferStatus after its attachments are configured. Handle failure by disabling the mirror or showing a static fallback. Recreate the texture and depth renderbuffer after EGL context loss. Add an explicit resource release method.

For physically correct mirror behaviour, derive the reflected camera from the viewer camera and mirror plane, and consider an oblique clipping plane so geometry behind the mirror is not drawn into the reflection.

### 38.4 Add collision-aware first-person navigation

The current player movement clamps X/Z to the overall gallery bounds. That does not test each interior wall segment. A better controller should:
- represent each wall as a collision segment or axis-aligned box;
- test the player's capsule/circle against nearby walls;
- allow passage through doorway intervals;
- prevent movement through closed wall segments;
- keep the camera above the floor and below the ceiling.

### 38.5 Correct normal transformation under non-uniform scale

The current shaders multiply normals by mat3(modelMatrix). This is acceptable for transforms that contain rotation and uniform scale. For arbitrary non-uniform model scaling, use the inverse-transpose normal matrix:

\[
N_{world}=\operatorname{normalize}((M^{-1})^T N_{local})
\]

### 38.6 Strengthen transparency sorting

Glass cases are drawn after opaque geometry with blending enabled and depth writes disabled. This is a useful starting approach. More complex transparency needs explicit back-to-front sorting, correct face ordering and careful state restoration.

### 38.7 Make sensor axes display-aware

Add display rotation remapping before calling SensorManager.getOrientation. This should be tested on multiple display orientations. Keep touch controls available if no rotation-vector sensor is present.

### 38.8 Add shader and GPU failure checks

For every shader and program:
- check GL_COMPILE_STATUS;
- save the shader info log;
- check GL_LINK_STATUS;
- save the program info log;
- delete failed shader/program objects;
- do not continue drawing with a failed program.

For every framebuffer:
- check status immediately after attachment;
- report dimensions and status in logs;
- avoid rendering to an incomplete FBO.

### 38.9 Handle OpenGL context loss explicitly

All texture, shader, buffer, renderbuffer and framebuffer IDs belong to one EGL context. Recreate them when the context changes. Avoid deleting stale IDs from a newly created context. Keep all GLES creation/deletion on the GL thread.

---

# Part G — Build, Validation and Tests

## 39. Android project configuration

The supplied Test2(8) project uses:
- Android Gradle Plugin 9.2.1;
- Kotlin 2.0.21;
- Gradle wrapper 9.4.1;
- compileSdk 35;
- minSdk 24;
- targetSdk 35;
- Java and Kotlin target 11;
- AppCompat, Core KTX and Material Components;
- JUnit 4.13.2;
- AndroidX JUnit and Espresso dependencies.

The application namespace and ID are com.example.test.

These values describe the supplied archive's project configuration. They are not a universal recommendation to upgrade every existing Android project to these exact versions.

## 40. Unit-test coverage

The uploaded Test2(8) archive includes a saved Gradle HTML report for testDebugUnitTest.

<badge color="success">Saved archive report: 58 / 58 passed</badge>

The report records:
- 58 tests;
- 0 failures;
- 0 skipped;
- 4.266 seconds reported test duration;
- 100% successful.

This is an existing report packaged in Test2(8). It is not a claim that the full Gradle build was freshly rerun during this GitHub documentation update.

### 40.1 Gallery-specific tests

The capstone tests cover several of the important equations and buffer invariants:

**VirtualArtGalleryMathTest**
- verifies the supplied ECG dataset has 122 samples;
- checks the first and last samples;
- verifies normalization reaches 0 and 1;
- checks the 14 floor-plan wall segments;
- verifies the required quaternion axis;
- checks that the axis direction is unchanged by a rotation around itself;
- checks Euclidean vector length preservation.

**OpenGLGalleryMathTest**
- verifies 16 Bezier control points per X/Z coordinate array;
- checks 50 ring points and 21 layers;
- checks 1051 vertex positions and colour values;
- checks the 6150 index count;
- checks index bounds;
- checks the red-to-yellow colour gradient;
- checks the sine-wave radius behaviour;
- checks 14 wall segments.

**TexturedGalleryMathTest**
- checks the floor uses 4×4 texture coordinate range;
- checks interior walls use 2×4 texture coordinate range;
- checks exterior walls use 1×1 texture coordinates;
- checks the wall meshes are expanded into the expected vertex counts;
- checks the painting builder produces valid six-vertex quads and texture slots.

**FinalMuseumMathTest**
- checks floor, interior/exterior wall and painting geometry counts;
- checks the final museum has seven painting placements;
- checks five transparent glass display cases;
- checks generated sphere, crystal and twisted-prism artefacts;
- checks the mirror quad is positioned in front of the mirror wall plane.

**QuaternionMathTest**
- verifies identity rotation;
- checks 90-degree rotations around X and Y;
- verifies a diagonal-axis rotation preserves vector magnitude.

These tests validate data generation and mathematical properties. They do not replace on-device rendering verification.

## 41. Manual validation checklist

The following is a practical test plan for the supplied app.

### Navigation and screen selection
1. Launch the app from a cold start.
2. Confirm Grand Art Museum is the visible home panel.
3. Confirm the top app bar title reads Grand Art Museum (Home).
4. Open the side drawer.
5. Confirm Canvas Gallery, OpenGL ES Gallery, Textured VR Gallery and VR Golden Gorilla Campus are separate destinations.
6. Select each destination and verify only the selected panel is visible.
7. Return to Grand Art Museum and confirm its controls still work.
8. Navigate repeatedly between animated panels and check that timers do not accelerate or continue when screens are hidden.

### Canvas capstone
1. Select Virtual Art Gallery (Canvas).
2. Inspect the 2D room plan and check doorway openings.
3. Select the 3D wireframe mode.
4. Select the ECG-on-wall mode and inspect the 122-point waveform.
5. Enable quaternion spin.
6. Verify the (0.8, 0.5, 0.7) axis caption and drag-to-inspect behaviour.
7. Select decorated mode and inspect every wall's artwork.
8. Test play, pause, reset and speed controls.

### OpenGL ES capstone
1. Select OpenGL ES Virtual Gallery.
2. Switch between 2D floor plan and 3D walls.
3. Inspect the wall thickness and the dark floor surface.
4. Display the ECG panel.
5. Select vase-only mode and inspect the shape/gradient.
6. Select full gallery and inspect pedestals and wall decorations.
7. Test rotation timer and touch drag.
8. Rotate in portrait and landscape and confirm the gallery remains framed.

### Textured gallery
1. Select Textured VR Gallery.
2. Inspect the 4×4 floor tiling.
3. Inspect the 2×4 interior wall tiling.
4. Inspect the single exterior wall tile.
5. Inspect all seven paintings in their positions in the final museum and the five in the Capstone 3 gallery.
6. Check the face normals by rotating the gallery through the light.
7. Try overview, walk-in and stereo viewport modes.
8. Enable/disable the rotation-vector sensor.
9. Pause and reset the automatic animation.

### Grand Art Museum
1. Select First-Person mode.
2. Walk forward/backward and strafe left/right.
3. Rotate the device slowly with sensor control enabled.
4. Disable sensor control and use touch drag.
5. Select Bird's-Eye mode and inspect the architecture.
6. Inspect the central vase and four side artefacts.
7. Inspect the wall paintings and separate frames.
8. Check the mirror quad displays a current render of the gallery view.
9. Inspect the transparent display cases.
10. Select VR Stereo mode and verify the side-by-side camera offset.
11. Test reset and screen orientation changes.

### Device/GPU checks
1. Test on at least one physical Android device and one emulator.
2. Check logs for shader compile/link messages.
3. Verify framebuffer status after allocation.
4. Test context recreation after locking/unlocking the device or backgrounding the app.
5. Check texture orientation, UV seams and wall normal directions.
6. Test on hardware without a rotation-vector sensor.
7. Confirm the scene remains responsive at the target resolution.

---

# 42. Source map

The key application files in the supplied Test2(8) project are:

| Feature | Source file |
|---|---|
| Gallery navigation and sensor dispatch | MainActivity.kt |
| Canvas gallery | VirtualArtGalleryView.kt |
| Quaternion math | Quaternion.kt |
| Course 2 mesh construction | GLGalleryGeometry.kt |
| Course 2 render pipeline | OpenGLGalleryRenderer.kt |
| Course 2 surface, touch and timer | OpenGLGallerySurfaceView.kt |
| Bezier vase geometry and shader | BezierVase3D.kt |
| Course 3 textured mesh construction | TexturedGalleryGeometry.kt |
| Course 3 textured render pipeline | OpenGLTexturedGalleryRenderer.kt |
| Course 3 surface, touch and timer | OpenGLTexturedGallerySurfaceView.kt |
| Final museum architecture and artefact geometry | FinalMuseumGeometry.kt |
| Final museum render pipeline and mirror FBO | OpenGLFinalMuseumRenderer.kt |
| Final museum touch and timer | OpenGLFinalMuseumSurfaceView.kt |
| Home screen / menu | res/layout/activity_main.xml, res/menu/nav_menu.xml |
| Gallery controls | fragment_art_gallery.xml, fragment_opengl_gallery.xml, fragment_textured_gallery.xml, fragment_final_museum.xml |
| Tests | VirtualArtGalleryMathTest.kt, OpenGLGalleryMathTest.kt, TexturedGalleryMathTest.kt, FinalMuseumMathTest.kt, QuaternionMathTest.kt |

The uploaded project also includes portrait and landscape layout variants for each gallery screen.

---

# 43. Further reading and official references

### Android Canvas and Views
- https://developer.android.com/develop/ui/views/layout/custom-views/custom-drawing
- https://developer.android.com/reference/android/graphics/Canvas
- https://developer.android.com/reference/android/graphics/Paint
- https://developer.android.com/reference/android/graphics/Path

### OpenGL ES on Android
- https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl
- https://developer.android.com/reference/android/opengl/GLSurfaceView
- https://developer.android.com/reference/android/opengl/Matrix
- https://registry.khronos.org/OpenGL/index_es.php

### Android sensors
- https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion
- https://developer.android.com/reference/android/hardware/SensorManager
- https://developer.android.com/reference/android/hardware/SensorEvent

### Files and 3D asset import
- https://developer.android.com/guide/components/intents-common.html
- https://developer.android.com/training/data-storage/shared/documents-files
- https://developer.android.com/reference/android/content/Intent#ACTION_OPEN_DOCUMENT

### Original assignment templates
- https://github.com/bennyplo/Advanced-Android-MOOC-Capstone1
- https://github.com/bennyplo/Advanced-Android-MOOC-Capstone2
- https://github.com/bennyplo/Advanced-Android-MOOC-Capstone3

---

## Related modules

- [16 — OpenGL ES Framebuffers, Mirrors and Fading Reflections](../16-opengl-es-framebuffers-mirrors-fading-reflections/README.md)
- [17 — Binocular Vision and Off-axis Stereo Rendering](../17-opengl-es-binocular-vision-off-axis-stereo/README.md)
- [18 — VR Golden Gorilla Campus](../18-opengl-es-vr-campus-panorama-phong-animation/README.md)

