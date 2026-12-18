# 08. OpenGL ES — Advanced 3D Characters, Indexed Meshes and Bézier Surfaces

This module moves beyond cubes, prisms and other regular solids. It applies the OpenGL ES pipeline to geometry that is designed around a letterform: a straight-edged 3D character A and a curved 3D character S. It then uses a 3D character V project as a second implementation to compare the same mesh principles in Java and Kotlin.

The core idea is that OpenGL does not understand a letter as a typographic character. It receives vertices, attributes, indices, matrices and primitive commands. The application must convert the desired silhouette into a mesh that the GPU can rasterize.

> **Visual diagrams:** [Character A mesh](assets/advanced-characters/character-a-vertices.svg) · [Inner-contour trigonometry](assets/advanced-characters/character-a-trigonometry.svg) · [Cubic Bézier construction](assets/advanced-characters/cubic-bezier-construction.svg) · [S-ribbon triangulation](assets/advanced-characters/bezier-s-ribbon.svg) · [S extrusion](assets/advanced-characters/s-surface-extrusion.svg)
>
> **Code and tests:** [Uploaded source snapshots](source-snapshots/README.md) · [Kotlin Bézier mesh builder](reference-implementation/BezierRibbonMesh.kt) · [Unit tests](reference-implementation/BezierRibbonMeshTest.kt)

This guide follows the uploaded course transcript, lecture screenshots and Android source archives. It separates three things so they are not accidentally conflated:

- **Lecture geometry:** Character A, Bézier S-curves and an extruded S-shaped surface.
- **Uploaded Java projects:** the original Character A project and the later Character V example.
- **Uploaded Kotlin project:** the newer interactive Character V implementation, integrated into the Test2 application.

> **Implementation distinction:** the supplied archives contain CharacterA and CharacterV source files. The S-shaped lesson is explained from the lecture's formulas, diagrams and code screenshots; the archives supplied here do not contain a CharacterS implementation. A separate Kotlin reference builder is added to make the curve-to-mesh process executable and testable.

## Module map

| Section | Topic | Main engineering question |
|---|---|---|
| 1 | Android/OpenGL application architecture | Which class owns the Activity, surface, renderer, mesh and shaders? |
| 2 | 3D Character A | How do we describe a complex glyph using a finite set of XYZ points? |
| 3 | Inner-opening geometry and trigonometry | How are the smaller inner-contour points derived rather than guessed? |
| 4 | Indexed mesh construction | How do triangle indices turn 22 positions into a closed mesh? |
| 5 | Vertex color and buffers | How are position and RGBA attributes stored and associated? |
| 6 | Cubic Bézier fundamentals | How do four control points generate a smooth curve? |
| 7 | Building an S from two cubic segments | How do seven control points define a connected two-segment curve? |
| 8 | Centering and curve sampling | Why sample with a deterministic parameter step and a shared translation? |
| 9 | From two curves to a surface | How do paired samples become front-surface triangles? |
| 10 | Extruding the S into 3D | How do front/back faces and boundary walls close the volume? |
| 11 | Character V source review | What does a second Java/Kotlin character teach about indexing and color? |
| 12 | Libraries, data structures and APIs | Why are these Android/OpenGL/NIO classes used? |
| 13 | Engineering review and debugging | Which source issues should be corrected before production use? |
| 14 | Practical implementation sequence | What should be coded, tested and inspected in what order? |

---

# 1. Application architecture: from Activity to GPU

The uploaded Java teaching application uses the familiar Android/OpenGL structure:

~~~text
MainActivity
   |
   | creates the drawing view and installs it as content
   v
MyView : GLSurfaceView
   |
   | owns the EGL surface/context and GL rendering thread
   | registers the renderer
   v
MyRenderer : GLSurfaceView.Renderer
   |
   +--> onSurfaceCreated()
   |       create the CharacterA / CharacterV mesh object
   |       compile and link shader programs
   |
   +--> onSurfaceChanged(width, height)
   |       set viewport
   |       calculate projection matrix
   |
   +--> onDrawFrame()
           clear color/depth buffers
           set depth-test state
           calculate Model, View, Projection
           calculate MVP
           call character.draw(MVP)
                    |
                    v
             CharacterA / CharacterV
                    |
                    +--> vertex buffer
                    +--> color buffer
                    +--> index buffer
                    +--> vertex and fragment shaders
                    +--> glDrawElements()
                              |
                              v
                         GPU pipeline
~~~ 

This separation is essential. The Activity should not calculate every triangle or issue drawing commands. The character class owns the geometry and its GPU-facing data. The renderer owns frame-level state: camera, matrices, depth testing and the frame loop. The GLSurfaceView owns the rendering surface and GL thread.

## 1.1 MainActivity

The original Java MainActivity performs the UI bootstrap:

~~~java
GLView = new MyView(this);
setContentView(GLView);
~~~

The Activity creates the custom GLSurfaceView and makes it the content view. It is not responsible for manually drawing the vertices.

The uploaded Kotlin application has a larger Activity because it also contains navigation, seek bars, reset controls and auto-spin controls. Its Character V section follows the same high-level ownership pattern: the Activity obtains the surface view from the layout, then changes renderer parameters in response to UI events.

## 1.2 MyView: why GLSurfaceView is used

The Java view extends Android's GLSurfaceView:

~~~java
public class MyView extends GLSurfaceView {
    private final MyRenderer mRenderer;

    public MyView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        mRenderer = new MyRenderer();
        setRenderer(mRenderer);
        setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
    }
}
~~~

The important calls are:

- **setEGLContextClientVersion(2):** requests an OpenGL ES 2.0 context. The number is a context-version request, not a shader-language version string.
- **setRenderer(mRenderer):** registers callbacks that will execute on the GL rendering thread.
- **RENDERMODE_WHEN_DIRTY:** renders when a frame is requested. This is suitable for a static character whose model changes only when the user or application changes it.

The newer Kotlin Character V view uses **RENDERMODE_CONTINUOUSLY**, which continually requests frames. This is useful for auto-rotation. It also means the renderer continues consuming frame time even when the object is not visibly changing. A production application can switch between continuous and dirty rendering according to whether animation is active.

## 1.3 MyRenderer: lifecycle responsibilities

The renderer implements three callbacks.

| Callback | Responsibility | Work belonging here |
|---|---|---|
| onSurfaceCreated | A GL context has become available | Compile shaders, link program, create GL-owned objects and buffers |
| onSurfaceChanged | Surface dimensions changed | Set viewport and recompute projection for the new aspect ratio |
| onDrawFrame | Render one frame | Clear buffers, update animation, build MVP and draw the object |

A context can be destroyed and recreated, for example after a lifecycle or EGL event. OpenGL program and buffer handles belong to a context. Rebuild context-owned resources in **onSurfaceCreated()** rather than assuming a handle remains valid forever.

---

# 2. Designing the 3D letter A

A character is not a primitive provided by OpenGL. The application must define its shape as a mesh. The lecture models the capital letter A as a set of planar regions with thickness.

The instructor describes the character using 22 vertices and a collection of surfaces. The supplied Java CharacterA source defines exactly 22 position records. The positions are stored as XYZ triples.

## 2.1 Start with a design coordinate system

The character is centred around the origin. Its main extents are approximately:

- top at y = 1;
- bottom at y = −1;
- front/back around z = ±0.3 to ±0.5;
- left and right legs approximately symmetric about x = 0.

The initial four upper vertices define the top band:

| Vertex | Coordinate | Purpose |
|---|---|---|
| V0 | (−0.2, 1.0, −0.3) | upper-left, back |
| V1 | (−0.2, 1.0, 0.3) | upper-left, front |
| V2 | (0.2, 1.0, −0.3) | upper-right, back |
| V3 | (0.2, 1.0, 0.3) | upper-right, front |

The bottom outer and inner leg points are:

| Vertex | Coordinate | Purpose |
|---|---|---|
| V4 | (−1.0, −1.0, −0.5) | left outer foot, back |
| V5 | (−1.0, −1.0, 0.5) | left outer foot, front |
| V6 | (−0.6, −1.0, −0.5) | left inner foot, back |
| V7 | (−0.6, −1.0, 0.5) | left inner foot, front |
| V8 | (0.6, −1.0, 0.5) | right inner foot, front |
| V9 | (0.6, −1.0, −0.5) | right inner foot, back |
| V10 | (1.0, −1.0, 0.5) | right outer foot, front |
| V11 | (1.0, −1.0, −0.5) | right outer foot, back |

The next two positions define the upper inner region:

| Vertex | Coordinate |
|---|---|
| V12 | (0.0, 0.8, 0.3) |
| V13 | (0.0, 0.8, −0.3) |

The remaining eight records define the inner opening and its thickness transitions:

| Vertex | Coordinate | Symmetric partner |
|---|---|---|
| V14 | (0.25, 0.1, 0.382) | V16 |
| V15 | (0.25, 0.1, −0.382) | V17 |
| V16 | (−0.25, 0.1, 0.382) | V14 |
| V17 | (−0.25, 0.1, −0.382) | V15 |
| V18 | (0.32, −0.1, 0.41) | V20 |
| V19 | (0.32, −0.1, −0.41) | V21 |
| V20 | (−0.32, −0.1, 0.41) | V18 |
| V21 | (−0.32, −0.1, −0.41) | V19 |

![Character A coordinate layout with the inner-opening vertices highlighted](assets/advanced-characters/character-a-vertices.svg)

### Why define front and back points separately?

A flat 2D silhouette would need only X and Y. A solid with thickness must also represent different depth planes. For a simple extrusion, corresponding front/back points share X and Y but differ in Z.

This makes the surface construction systematic:

- front surface vertices are one set;
- back surface vertices are a corresponding set;
- side surfaces connect boundary edges between the two sets.

The Character A geometry is a little more specialised because the front profile contains an inner opening. The inner contour must be represented too, otherwise the opening would be filled in or its wall would be missing.

## 2.2 Understand the letterform as regions, not as a font glyph

The geometry is deliberately hand-designed. The upper bar, left diagonal, right diagonal, lower inner boundaries and central opening are all represented by straight edges between the supplied points.

A mesh does not retain semantic information such as “this is a letter A”. Once constructed, the GPU sees only:

- a list of numerical positions;
- a list of per-vertex attributes;
- a list of index references;
- a primitive type.

The application author decides which vertices form which triangles. This is why the index array is as important as the coordinates.

---

# 3. Deriving the inner opening with trigonometry

The highlighted V14–V21 points are not arbitrary decorations. They place the inner contour inside the sloping sides of the A so that the inner opening fits the overall character.

The lecture uses a 2D projection of the relevant geometry to calculate offsets. The screenshot gives the following sequence.

## 3.1 Find the diagonal distance k

The diagram uses horizontal/vertical components 0.2 and 0.6:

$$
k = \\sqrt{0.2^2 + 0.6^2}
  = \\sqrt{0.04 + 0.36}
  = \\sqrt{0.40}
  \\approx 0.632
$$

The value k is the length of the right-triangle diagonal formed by those two components.

## 3.2 Calculate the angle theta

The lecture uses:

$$
\\sin(\\theta)=\\frac{k}{1.8}
$$

Therefore:

$$
\\theta=\\sin^{-1}(0.632/1.8)\\approx20.57^\\circ
$$

The value 1.8 comes from the full vertical separation shown in the projection diagram. It is a geometric distance, not a generic OpenGL constant.

## 3.3 Calculate alpha

The second angle comes from the ratio between the 0.6 and 0.2 components:

$$
\\tan(\\alpha)=\\frac{0.6}{0.2}=3
$$

$$
\\alpha=\\tan^{-1}(3)\\approx71.57^\\circ
$$

This angle resolves a small projected offset into X and Z components.

## 3.4 Resolve the inner offsets into X and Z

The slide then gives two projected distances:

$$
i=0.7\\tan(\\theta)\\approx0.26
$$

and a second distance:

$$
j\\approx0.34
$$

Using alpha, the components are resolved as:

$$
x_0=i\\sin(\\alpha)\\approx0.25
$$

$$
z_0=i\\cos(\\alpha)\\approx0.082
$$

$$
x_1=j\\sin(\\alpha)\\approx0.32
$$

$$
z_1=j\\cos(\\alpha)\\approx0.11
$$

The result is rounded to three decimal places in the vertex array. The character's existing front-depth reference is 0.3, so the final Z values are approximately:

$$
0.3+z_0=0.382
$$

$$
0.3+z_1=0.410
$$

That is how the source reaches the V14/V16 depth magnitude of 0.382 and the V18/V20 depth magnitude of 0.41. The negative-Z partners mirror these values behind the front plane.

![Trigonometric construction of the Character A inner-contour offsets](assets/advanced-characters/character-a-trigonometry.svg)

### Engineering interpretation

This is a small but important example of geometry-first programming. The code should not be the first place where a designer invents the coordinates. First derive the geometry, check symmetry and clearances, and only then encode the resulting points.

For a more general character generator, these values should become named parameters such as leg width, extrusion depth, crossbar height and inner-contour inset. Then the points can be derived from those parameters rather than hard-coded independently.

---

# 4. Convert the Character A surfaces into triangles

OpenGL's triangle pipeline does not draw arbitrary filled polygons directly. A quad is represented as two triangles. A surface made from four corner positions A, B, C and D can be split as:

~~~text
A -------- B
|        / |
|      /   |
|    /     |
D -------- C

Triangle 1: A, B, C
Triangle 2: A, C, D
~~~

The actual diagonal depends on the chosen vertex order and desired winding. A consistent winding order becomes particularly important when face culling or lighting is enabled.

## 4.1 Read the uploaded CharIndex array

The Java source contains 90 integer indices arranged into fifteen groups of six:

~~~java
static int CharIndex[] = {
    0,1,2,  2,3,1,
    0,4,5,  5,1,0,
    4,5,6,  6,7,5,
    1,5,7,  7,3,1,
    0,4,6,  6,2,0,
    3,10,11, 11,3,2,
    8,9,10, 10,11,9,
    3,10,8,  8,3,1,
    2,11,9,  9,2,0,
    12,13,6, 6,7,12,
    12,8,9,  9,13,12,
    14,15,16, 16,17,15,
    19,18,20, 20,21,19,
    14,18,20, 20,16,14,
    15,19,21, 21,17,15
};
~~~

Each group of six indices defines two triangles. Therefore:

$$
15\\text{ patches}\\times2=30\\text{ triangles}
$$

$$
90\\text{ indices}/3=30\\text{ triangles}
$$

The transcript describes 13 surfaces and then explains that 15 polygons are needed to draw the model. The source array is the unambiguous implementation record: it contains fifteen six-index groups, i.e. thirty triangles. The lecture's “13 surfaces” is a higher-level description or count of conceptual regions; it should not be substituted for the actual index count.

## 4.2 Understand each index

The integer 0 does not mean “the first float” or “byte zero”. It means “the first vertex record”.

Each vertex record has three position floats. So index 5 means:

- read the sixth XYZ triple from the position array;
- read the sixth RGBA quadruple from the color array;
- use both as the same logical vertex.

This relationship is central to indexed meshes. Position and color arrays are parallel attribute arrays, and an index selects the corresponding record from both.

## 4.3 Mesh counts and storage sizes

The Java Character A source has:

| Quantity | Calculation | Result |
|---|---:|---:|
| Unique position records | Given by the source | 22 |
| Position components | 22 × 3 | 66 floats |
| Position bytes | 66 × 4 | 264 bytes |
| Color components | 22 × 4 | 88 floats |
| Color bytes | 88 × 4 | 352 bytes |
| Index values | 15 × 6 | 90 integers |
| Triangles | 90 ÷ 3 | 30 |
| Maximum index | From the source | 21 |

The valid index range is 0 through 21 because the position array contains 22 records. Any index larger than 21 would read beyond the logical vertex array.

### Why use indices instead of expanding every triangle?

If every one of the thirty triangles stored three full vertex records, there would be 90 submitted vertex records. But the design has only 22 distinct records. The index array reuses those records and makes shared edges explicit.

The benefit becomes more significant when meshes contain thousands of faces. Reusing vertices also creates a common place for attributes such as positions, colors, normals and texture coordinates.

However, a shared index means all attributes are shared together. If two neighbouring faces require different normals or a hard color boundary at the same geometric position, separate vertex records may be needed even when their XYZ values are identical.

---

# 5. Vertex colors and NIO buffers

The Character A source uses blue and green RGBA values. The top vertices and inner upper region are blue; most lower/leg vertices are green.

The source associates one RGBA value with each vertex:

~~~text
Vertex 0  -> RGBA record 0
Vertex 1  -> RGBA record 1
...
Vertex 21 -> RGBA record 21
~~~

The shader passes this color from the vertex stage to the fragment stage:

~~~glsl
attribute vec3 aVertexPosition;
attribute vec4 aVertexColor;
uniform mat4 uMVPMatrix;
varying vec4 vColor;

void main() {
    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);
    vColor = aVertexColor;
}
~~~

The fragment shader writes the interpolated color:

~~~glsl
precision mediump float;
varying vec4 vColor;

void main() {
    gl_FragColor = vColor;
}
~~~

When all vertices of a face have the same color, the interpolated result is visually constant. When they differ, the rasterizer interpolates the values across the triangle.

## 5.1 Why three position values and four color values?

A position in this mesh is XYZ:

$$
P=(x,y,z)
$$

A color is RGBA:

$$
C=(r,g,b,a)
$$

That gives different attribute record widths:

- position: 3 floats × 4 bytes = 12 bytes;
- color: 4 floats × 4 bytes = 16 bytes.

The Java source names these widths:

~~~java
static final int COORDS_PER_VERTEX = 3;
static final int COLOR_PER_VERTEX = 4;

private final int vertexStride = COORDS_PER_VERTEX * 4;
private final int colorStride = COLOR_PER_VERTEX * 4;
~~~

The code is using separate arrays (also called a structure-of-arrays layout): all positions are in one buffer and all colors are in another.

## 5.2 Why ByteBuffer, ByteOrder and FloatBuffer?

The source uses Java NIO:

~~~java
ByteBuffer bb =
    ByteBuffer.allocateDirect(CharAVertex.length * 4);

bb.order(ByteOrder.nativeOrder());

FloatBuffer vertexBuffer = bb.asFloatBuffer();
vertexBuffer.put(CharAVertex);
vertexBuffer.position(0);
~~~

Each class has a distinct purpose:

| API | Role | Why this choice matters |
|---|---|---|
| ByteBuffer | Allocates and exposes raw bytes | The direct allocation is suitable for native/GPU-facing APIs |
| allocateDirect | Allocates direct memory | Avoids relying on a normal heap array when passing data to native OpenGL bindings |
| ByteOrder.nativeOrder | Sets byte order | Makes the byte representation match the native platform order |
| asFloatBuffer | Creates a float view | Lets the application read/write float elements rather than manually indexing bytes |
| FloatBuffer.put | Copies the float array | Fills the buffer in the same order as the source array |
| position(0) | Resets the cursor | Ensures the next read starts at the first element |

The capacity is calculated in bytes, not float elements. A float is four bytes, so the multiplication by four is intentional.

## 5.3 The index buffer

The Java Character A snapshot creates its index buffer with:

~~~java
IntBuffer ib = IntBuffer.allocate(CharIndex.length);
indexBuffer = ib;
indexBuffer.put(CharIndex);
indexBuffer.position(0);
~~~

This is one of the areas where the source needs engineering attention. The allocated IntBuffer is a heap buffer rather than a direct buffer. Android's OpenGL buffer overloads expect a direct NIO buffer for native access. A safer allocation for 32-bit indices is:

~~~java
ByteBuffer ib = ByteBuffer.allocateDirect(CharIndex.length * 4);
ib.order(ByteOrder.nativeOrder());

IntBuffer indexBuffer = ib.asIntBuffer();
indexBuffer.put(CharIndex);
indexBuffer.position(0);
~~~

The index element width must also match the OpenGL type passed to glDrawElements. The source uses an IntBuffer and GL_UNSIGNED_INT. That combination requires an OpenGL ES 3.0-capable context (or an applicable extension), not a plain OpenGL ES 2.0 context.

For a mesh with 22 vertices, 16-bit indices are more than sufficient. A direct ShortBuffer with GL_UNSIGNED_SHORT is also a suitable OpenGL ES 2.0-compatible approach:

~~~java
ByteBuffer ib = ByteBuffer.allocateDirect(CharIndex.length * 2);
ib.order(ByteOrder.nativeOrder());

ShortBuffer indexBuffer = ib.asShortBuffer();
for (int index : CharIndex) {
    indexBuffer.put((short) index);
}
indexBuffer.position(0);
~~~

Do not change only the buffer type or only the GL enum. The Java element width, NIO view and GL index type must agree.

---

# 6. Drawing the Character A

The main draw operation is indexed triangle rendering:

~~~java
GLES32.glDrawElements(
    GLES32.GL_TRIANGLES,
    CharIndex.length,
    GLES32.GL_UNSIGNED_INT,
    indexBuffer
);
~~~

Parameter interpretation:

1. **GL_TRIANGLES:** every three index values define one independent triangle.
2. **CharIndex.length:** the number of indices to consume, not the number of vertices or floats.
3. **GL_UNSIGNED_INT:** interpret each index as a 32-bit unsigned integer.
4. **indexBuffer:** the buffer containing the index sequence.

Before this call, the draw method must configure both attribute pointers:

~~~java
GLES32.glVertexAttribPointer(
    mPositionHandle,
    COORDS_PER_VERTEX,
    GLES32.GL_FLOAT,
    false,
    vertexStride,
    vertexBuffer
);

GLES32.glVertexAttribPointer(
    mColorHandle,
    COLOR_PER_VERTEX,
    GLES32.GL_FLOAT,
    false,
    colorStride,
    colorBuffer
);
~~~

The shader program must be current, the MVP uniform must be uploaded, and the two vertex attributes must be enabled.

## 6.1 A source bug: color attribute width changes in draw()

The uploaded CharacterA constructor initially configures the color attribute with four components. However, the draw method later calls glVertexAttribPointer for that same color handle with **COORDS_PER_VERTEX**, which equals three.

That second call replaces the earlier pointer configuration. It tells OpenGL that each color record has three components, even though the shader declares a vec4 and the source color buffer contains four values per record.

Because the fourth component of a three-component floating-point attribute defaults to 1, the object may still look opaque and appear mostly correct when every stored alpha is 1.0. But the attribute layout no longer matches the source data and it silently discards the uploaded alpha values.

Use **COLOR_PER_VERTEX** in the color pointer call, not **COORDS_PER_VERTEX**.

---

# 7. Cubic Bézier curves: the mathematical foundation

The letter A is mostly made from straight segments. Curved glyphs need another representation. OpenGL ES does not provide a built-in “draw a Bézier curve” primitive. The application calculates points along the curve, then connects those points with line segments or triangles.

A cubic Bézier curve is controlled by four points:

- P0: start point;
- P1: first handle/control point;
- P2: second handle/control point;
- P3: end point.

For a parameter t in [0,1], the curve point is:

$$
Q(t)=P_0(1-t)^3
+3P_1t(1-t)^2
+3P_2t^2(1-t)
+P_3t^3
$$

Each Pi is a 2D vector for a planar curve, or can be extended to 3D if needed.

## 7.1 Intuition: the four Bernstein weights

The four weights are:

$$
w_0=(1-t)^3
$$
$$
w_1=3t(1-t)^2
$$
$$
w_2=3t^2(1-t)
$$
$$
w_3=t^3
$$

They are all non-negative in the interval [0,1] and sum to one:

$$
w_0+w_1+w_2+w_3=1
$$

So Q(t) is a weighted blend of the four control points.

At t = 0:

$$
Q(0)=P_0
$$

At t = 1:

$$
Q(1)=P_3
$$

The curve begins and ends at the first and fourth points. P1 and P2 pull the curve in particular directions but are not generally points the curve passes through.

![Cubic Bézier control polygon and sampled curve](assets/advanced-characters/cubic-bezier-construction.svg)

![Cubic Bézier curve, four control points and the control polygon](assets/advanced-characters/cubic-bezier-construction.svg)

## 7.2 Numerical example from the lecture

The lecture uses:

- P0 = (0,0)
- P1 = (0,10)
- P2 = (10,15)
- P3 = (30,15)

At t = 0.1:

$$
Q_x(0.1)=0.3
$$

$$
Q_y(0.1)=2.85
$$

Therefore:

$$
Q(0.1)=(0.3,2.85)
$$

The next sample shown in the lecture is:

$$
Q(0.2)=(1.2,5.4)
$$

And at the end:

$$
Q(1)=(30,15)
$$

This is a useful debugging example: if a curve evaluator does not return P0 at t=0 and P3 at t=1, the implementation or control-point ordering is wrong.

## 7.3 Matrix form

The lecture also shows the polynomial in matrix form:

$$
Q(t)=
\\begin{bmatrix}t^3&t^2&t&1\\end{bmatrix}
\\begin{bmatrix}
-1&3&-3&1\\\\
3&-6&3&0\\\\
-3&3&0&0\\\\
1&0&0&0
\\end{bmatrix}
\\begin{bmatrix}P_0\\\\P_1\\\\P_2\\\\P_3\\end{bmatrix}
$$

The matrix form is the same cubic equation written as a matrix product. It is useful because curve evaluation can be expressed as polynomial basis evaluation multiplied by a control-point vector. It is not a different kind of curve.

## 7.4 Evaluate X and Y independently

For 2D control points, evaluate the same expression once for X and once for Y:

~~~java
float oneMinusT = 1.0f - t;

float x =
    p[0] * oneMinusT * oneMinusT * oneMinusT
  + 3.0f * p[2] * t * oneMinusT * oneMinusT
  + 3.0f * p[4] * t * t * oneMinusT
  + p[6] * t * t * t;

float y =
    p[1] * oneMinusT * oneMinusT * oneMinusT
  + 3.0f * p[3] * t * oneMinusT * oneMinusT
  + 3.0f * p[5] * t * t * oneMinusT
  + p[7] * t * t * t;
~~~

Here p contains four coordinate pairs, so:

- p[0], p[2], p[4], p[6] are the four X values;
- p[1], p[3], p[5], p[7] are the four Y values.

The implementation stores the sampled curve point as XYZ, with a fixed Z value for the planar front curve.

---

# 8. Create the S shape from two cubic segments

A single cubic curve is not sufficient to form the full S shape used in the lecture. The instructor uses seven control points for each boundary curve. Two cubic segments share one endpoint:

~~~text
Segment 1: P0, P1, P2, P3
Segment 2: P3, P4, P5, P6
                         ^
                  shared point
~~~

The common P3 gives positional continuity: the first curve ends exactly where the second begins.

## 8.1 The first control-point sequence shown

The screenshot's first control-point array is:

~~~java
static float p[] = {
    2, 0,
    3.2f, 0,
    4, 0.8f,
    2.8f, 1.3f,
    2, 1.5f,
    2, 2,
    3.2f, 2
};
~~~

As point pairs:

| Point | Coordinate | Role |
|---|---|---|
| P0 | (2, 0) | start |
| P1 | (3.2, 0) | first handle |
| P2 | (4, 0.8) | second handle |
| P3 | (2.8, 1.3) | shared join |
| P4 | (2, 1.5) | next segment handle |
| P5 | (2, 2) | next segment handle |
| P6 | (3.2, 2) | final endpoint |

The first cubic uses P0–P3. The second uses P3–P6.

## 8.2 The second, offset curve

A second S-shaped boundary is built using another set of seven points. The screenshot shows the second sequence as:

~~~java
static float q[] = {
    2, 0.2f,
    2.2f, 0.2f,
    3.6f, 0.4f,
    2.8f, 1.0f,
    1.5f, 1.5f,
    1.6f, 2.2f,
    3.2f, 2.2f
};
~~~

The purpose of this second curve is not simply to draw another decorative S. It defines the other boundary of the letter's thickness in the 2D front plane. The region between the two sampled curves becomes the front surface of the 3D character.

The point correspondence matters. Sample 0 on curve p should be paired with sample 0 on curve q; sample 1 with sample 1; and so forth. Both sequences must use the same subdivision count and parameterization so that index pairs refer to matching locations along the two boundaries.

![Paired S-shaped boundaries with matching sample connectors](assets/advanced-characters/bezier-s-ribbon.svg)

![Two S-shaped Bézier boundaries with their sampled points](assets/advanced-characters/bezier-s-ribbon.svg)

## 8.3 Continuity at the shared point

Sharing P3 guarantees C0 positional continuity:

$$
C_1(1)=C_2(0)=P_3
$$

It does not automatically guarantee a visually smooth tangent. For first-derivative or C1 continuity, the handles around the join must be aligned:

$$
P_3-P_2
\\quad\\text{and}\\quad
P_4-P_3
$$

must point along the same line and in the same direction. If they are not collinear, the two curve segments meet but may form a subtle kink.

This distinction is useful when editing glyph shapes: a join can be connected without being smoothly blended.

---

# 9. Center the curve before creating the mesh

The lecture calculates centroidX and centroidY by averaging the coordinate pairs in the control-point array:

~~~java
float centroidx = 0.0f;
float centroidy = 0.0f;

for (int i = 0; i < p.length; i += 2) {
    centroidx += p[i];
    centroidy += p[i + 1];
}

centroidx /= (float)(p.length / 2.0f);
centroidy /= (float)(p.length / 2.0f);
~~~

Then each sampled point is translated:

~~~java
vertices[vi++] = (float)x - centroidx;
vertices[vi++] = (float)y - centroidy;
vertices[vi++] = z;
~~~

## 9.1 What this centroid calculation actually computes

The code calculates the arithmetic mean of the control points. It is a convenient reference point for translating the curve toward the origin.

It is **not** the exact area centroid of the filled S-shaped region. The area centroid would require integrating over the filled shape or computing an equivalent polygon approximation. For this lesson, the control-point mean is a simple centring heuristic.

## 9.2 Important paired-curve correction

The screenshots show a centroid loop for each control-point array. When two curves are intended to define one ribbon surface, independently translating each curve by a different mean changes their relative offset.

For a paired surface, a safer approach is:

1. calculate one common centre from both control-point sets together;
2. subtract that same centre from samples on both curves;
3. preserve the original correspondence and distance between the two boundaries.

If the design intentionally wants independent centring, then the curves are no longer a direct pair and must be re-aligned before triangulation. A surface indexer cannot repair mismatched geometric registration.

## 9.3 Sampling strategy: use integer steps

The lecture screenshot increments a floating-point parameter by 0.1:

~~~java
for (float t = 0.0f; t < 1.0f; t += 0.1f) {
    // evaluate curve
}
~~~

This is easy to understand, but it has two practical limitations:

- floating-point repeated addition does not guarantee exact values such as 0.3 or 0.9;
- the loop excludes t = 1.0, so the endpoint is not emitted by that loop.

A robust version uses an integer sample index:

~~~java
int subdivisions = 10;

for (int sample = 0; sample <= subdivisions; sample++) {
    float t = sample / (float) subdivisions;
    // evaluate curve exactly at t = 0.0, 0.1, ... 1.0
}
~~~

For two connected segments, include every sample of the first segment and skip the duplicated first sample of the second segment. This keeps the shared join once, not twice.

If the desired subdivision count is N per segment, the connected curve has:

$$
(N+1)+N=2N+1
$$

unique samples.

---

# 10. Turn the two curves into a triangulated front surface

After sampling, each boundary has the same number of points:

~~~text
Curve P: P0 -------- P1 -------- P2 -------- P3 ...
Curve Q: Q0 -------- Q1 -------- Q2 -------- Q3 ...
             |             |             |
             +-------------+-------------+
                 connected surface strips
~~~

For each consecutive sample pair, one quadrilateral patch is formed from:

- P_i: point i on curve P;
- Q_i: corresponding point i on curve Q;
- P_(i+1): next point on curve P;
- Q_(i+1): next point on curve Q.

Split the patch into two triangles:

~~~text
P_i -------- P_(i+1)
 |          / |
 |        /   |
 |      /     |
Q_i -------- Q_(i+1)

Triangle 1: P_i, Q_i, P_(i+1)
Triangle 2: Q_i, P_(i+1), Q_(i+1)
~~~

This is the same topology shown in the lecture's index-generation screenshot.

The ready-to-run educational implementation is in [BezierRibbonMesh.kt](reference-implementation/BezierRibbonMesh.kt). Its tests are in [BezierRibbonMeshTest.kt](reference-implementation/BezierRibbonMeshTest.kt).

## 10.1 Index generation in the lecture

The lecture keeps the two curve samples interleaved in the vertex array:

~~~text
index 0 -> P0
index 1 -> Q0
index 2 -> P1
index 3 -> Q1
index 4 -> P2
index 5 -> Q2
...
~~~

Then a running index loop emits two triangles for every strip. Its variables can be understood as:

- v0: current P sample index;
- v1: current Q sample index;
- v2: next P sample index;
- v3: next Q sample index.

The two triangles are:

~~~java
index[idx++] = v0;
index[idx++] = v1;
index[idx++] = v2;

index[idx++] = v1;
index[idx++] = v2;
index[idx++] = v3;
~~~

The loop advances the four index variables to the next pair of samples. The exact implementation must derive the number of pairs from the final number of generated vertex records, not from an unrelated float count.

For N paired samples, there are N−1 strips. Each strip has two triangles:

$$
T_{front}=2(N-1)
$$

The index count is:

$$
I_{front}=6(N-1)
$$

This count is an excellent assertion in a mesh builder.

## 10.2 Why the lesson first draws lines

The transcript first changes the draw command to a line mode so the connections between the two curves can be inspected. This is a debugging technique: a wireframe reveals whether the vertex correspondence and triangle diagonals are correct.

After checking the topology, switch to triangle rendering:

~~~java
GLES20.glDrawElements(
    GLES20.GL_TRIANGLES,
    indexCount,
    GLES20.GL_UNSIGNED_SHORT,
    indexBuffer
);
~~~

The specific GL enum used for a line visualization depends on the line topology you build. If the index list contains isolated edge pairs, use GL_LINES. If it contains a connected sequence, GL_LINE_STRIP is more appropriate. Do not reuse a triangle index list with a line primitive and assume it will outline the intended surface.

![Two sampled S boundaries connected as a triangulated front surface](assets/advanced-characters/surface-triangulation.svg)

---

# 11. Extrude the S surface into a 3D solid

At this point the mesh describes a flat S-shaped front surface. It becomes a 3D character by adding thickness in the Z direction.

The lecture uses a fixed front depth (for example z = +0.3) and duplicates the front vertices at a negative depth for the back surface.

## 11.1 Duplicate the front positions

For every front point:

$$
P_{front}=(x,y,+d)
$$

create a matching back point:

$$
P_{back}=(x,y,-d)
$$

The XY coordinates stay the same; only Z changes.

This is an extrusion. It moves a 2D region along an axis to create a volume. It is not a perspective transformation and it does not change the shape's front-plane outline.

## 11.2 Build the back surface

The back face uses the same geometric triangles but should use the opposite winding direction. If the front triangle indices are:

~~~text
(A, B, C)
~~~

the corresponding back triangle should reverse the order, for example:

~~~text
(A_back, C_back, B_back)
~~~

Reversing winding makes the normal point outward on the opposite side. This matters when face culling or lighting is enabled.

The lecture chooses a contrasting red color for the back surface and a yellow color for the front surface. With a per-vertex color attribute, this can be implemented by assigning one color to all front records and another to all back records.

## 11.3 Build the boundary side walls

A closed solid also needs walls around the boundary of the S-shaped outline. Each front boundary segment must be connected to its matching back segment.

For one boundary edge from A to B:

~~~text
A_front -------- B_front
   |                 |
   |                 |
A_back  -------- B_back
~~~

This quad is split into two triangles. Repeat this for:

- the outer S boundary;
- the inner S boundary;
- the start cap joining the two curve endpoints;
- the end cap joining the two curve endpoints.

The transcript calls these the top and bottom surfaces in its step-by-step explanation. Geometrically, these are the side-wall patches that join the front and back contours and close the extruded volume.

A mesh that draws only the front and back S surfaces is still an open shell. The boundary walls are what make it a closed solid.

## 11.4 Color interpolation across the thickness

If front vertices all have yellow RGBA and back vertices all have red RGBA, the front and back faces are each flat-colored. On side walls, triangles contain both front and back color records, so the rasterizer interpolates between yellow and red along the depth direction.

This is a useful illustration of a general principle: vertex colors are data attached to vertices. The final fragment color depends on the values at the three corners of the triangle and the interpolation performed over the triangle.

![Front and back surfaces connected by extruded boundary walls](assets/advanced-characters/s-surface-extrusion.svg)

![Front face, duplicated back face and side-wall extrusion of the S](assets/advanced-characters/s-surface-extrusion.svg)

---

# 12. A tested-by-design Kotlin reference builder for the Bézier ribbon

The uploaded lesson archive does not include a CharacterS.java file. To make the described algorithm concrete, this module includes a separate, self-contained Kotlin geometry builder:

- [BezierRibbonMesh.kt](reference-implementation/BezierRibbonMesh.kt)
- [BezierRibbonMeshTest.kt](reference-implementation/BezierRibbonMeshTest.kt)

This is an educational reference implementation derived from the lecture's two-curve strip idea. It is not represented as the original lecturer's source.

The builder uses a common centre for both curves, deterministic integer sample steps, paired samples and an extruded front/back mesh. It returns three arrays:

| Array | Contents |
|---|---|
| positions | XYZ floats |
| colors | RGBA floats |
| indices | 16-bit unsigned index values stored in Kotlin Short values |

For S samples on each final connected boundary, it stores four vertex records per sample: front P, front Q, back P and back Q.

The mesh builder emits:

- front surface triangles;
- back surface triangles with reversed winding;
- side-wall triangles along both boundaries;
- start and end closing caps.

The test file checks curve endpoints, sample pairing, attribute-array sizes, triangle-index bounds and the expected index count. These tests validate geometry bookkeeping; they do not replace visual inspection in an emulator or a GPU-level GL error check.

---

# 13. Character V: compare a second actual implementation

The uploaded archives contain two Character V examples:

1. a Java/GLES32 teaching version;
2. a newer Kotlin/GLES20 version integrated into the Test2 app.

The V is a useful comparison because its topology is simpler than the A and S, but it still requires front/back faces, side walls, colors, indices and rotation.

## 13.1 The V geometry

The Kotlin source defines six front positions:

| Index | Coordinate |
|---|---|
| 0 | (−2, 2, 1) |
| 1 | (−1, 2, 1) |
| 2 | (0, 0, 1) |
| 3 | (1, 2, 1) |
| 4 | (2, 2, 1) |
| 5 | (0, −2, 1) |

The back surface duplicates the six XY locations at z = −1, giving vertices 6 through 11.

Therefore:

- 12 position records;
- 36 position floats;
- 12 RGBA records;
- 48 color floats.

The front V face is split into four triangles. The back is split into four triangles. The remaining index groups build the top/side closure surfaces.

The Kotlin CharIndex array has 60 values:

$
60/3=20\\text{ triangles}
$

The groups comprise four front triangles, four back triangles, eight side-wall triangles and four top/cap triangles. Every index is in the valid range 0–11.

## 13.2 Color design

The front six vertices are blue:

$$
(0,0,1,1)
$$

The back six are cyan:

$$
(0,1,1,1)
$$

The front and back faces are therefore solid-colored. Side-wall triangles use both front and back vertices, so their interpolated colors transition between blue and cyan.

## 13.3 Why the Kotlin buffer implementation is a good comparison

The Kotlin CharacterV class creates its index buffer with a direct ByteBuffer and a ShortBuffer view:

~~~kotlin
indexBuffer = ByteBuffer.allocateDirect(CharIndex.size * 2).run {
    order(ByteOrder.nativeOrder())
    asShortBuffer().apply {
        put(CharIndex)
        position(0)
    }
}
~~~

Its draw call uses the matching unsigned-short index type:

~~~kotlin
GLES20.glDrawElements(
    GLES20.GL_TRIANGLES,
    CharIndex.size,
    GLES20.GL_UNSIGNED_SHORT,
    indexBuffer
)
~~~

This pairing is consistent with the requested OpenGL ES 2.0 context:

- ShortBuffer stores 16-bit values;
- GL_UNSIGNED_SHORT interprets them as unsigned 16-bit indices;
- the buffer is direct;
- the index values 0–11 fit comfortably in the range.

The Java CharacterV snapshot, in contrast, uses an IntBuffer/GL_UNSIGNED_INT path while its GLSurfaceView requests a version-2 context. The Kotlin version avoids that particular compatibility mismatch.

---

# 14. Library and API choices

The graphics work relies mostly on platform APIs. The source does not need a third-party 3D engine.

| Library / class | Used for | Why it is present |
|---|---|---|
| android.opengl.GLSurfaceView | Android surface and render thread | Integrates an EGL/OpenGL surface into an Android View |
| android.opengl.GLES20 | OpenGL ES 2.0 function calls | Shader, attribute, uniform, buffer and draw APIs |
| android.opengl.GLES32 | OpenGL ES 3.2 API wrapper | Used by the original Java snapshot; requires a compatible context for 3.x functionality |
| android.opengl.Matrix | Matrix operations | Provides identity, rotation, translation, scale, view and projection helpers |
| java.nio.ByteBuffer | Direct byte allocation | Allocates storage used to create typed NIO views |
| java.nio.ByteOrder | Byte ordering | Matches native memory representation |
| java.nio.FloatBuffer | XYZ/RGBA attributes | Stores floating-point vertex data |
| java.nio.IntBuffer | 32-bit indices | Used by the original Java snapshot; requires a compatible GL index type and direct memory |
| java.nio.ShortBuffer | 16-bit indices | Used by the Kotlin Character V project with GL_UNSIGNED_SHORT |
| EGLConfig | EGL surface/context configuration metadata | Passed to the renderer lifecycle callback |
| GL10 | Renderer callback compatibility interface | Android's Renderer callback still exposes this legacy parameter type |
| android.util.Log | Error reporting | The Java renderer reports OpenGL errors |
| kotlin.math / java.lang.Math | Trigonometry and curve calculations | Provides sin, cos, square roots and powers; no 3D framework is needed |

## 14.1 Do we need a 3D engine?

No. The course deliberately teaches the underlying mesh and pipeline work. A larger application could use a higher-level engine or a 3D asset library, but that would hide much of the learning objective here: how the application creates vertices, indices, attributes, buffers and transforms.

## 14.2 GLES20 versus GLES32

The uploaded projects illustrate an important compatibility rule.

- The Kotlin Character V view calls setEGLContextClientVersion(2) and uses GLES20 with ShortBuffer/GL_UNSIGNED_SHORT. This is a coherent ES 2.0 path.
- The Java Character A/V teaching source imports GLES32, uses GL_UNSIGNED_INT indices, but its MyView still requests setEGLContextClientVersion(2).

The Java project mixes API wrapper classes and context assumptions. Importing GLES32 does not automatically create a GLES 3.2 context. A project using GL_UNSIGNED_INT indices should request and verify an ES 3.x context, or use a 16-bit direct ShortBuffer and GL_UNSIGNED_SHORT if ES 2.0 compatibility is required.

The source snapshot is preserved for learning, but the guide does not label the original Java configuration as production-correct.

---

# 15. Engineering review: issues to understand before extending the code

The uploaded code is valuable as a teaching example, but several details should be corrected or improved before using it as a reusable production renderer.

| Finding | Why it matters | Recommended direction |
|---|---|---|
| Java MyView requests ES 2.0 while the character source uses GLES32 and GL_UNSIGNED_INT | API wrapper and actual context capability are not the same thing | Request and verify ES 3.x, or use ES 2.0-compatible unsigned-short indices |
| Java index buffer uses IntBuffer.allocate | The buffer is heap-backed rather than direct | Allocate direct bytes and create an IntBuffer/ShortBuffer view |
| CharacterA draw configures a vec4 color attribute using a size of 3 | The pointer no longer matches the color buffer and shader declaration | Pass COLOR_PER_VERTEX (4) |
| Shader compile status is not checked | Invalid GLSL can leave the object blank without a useful explanation | Query GL_COMPILE_STATUS and report the shader info log |
| Program link status is not checked | A failed link leaves invalid attribute/uniform locations | Query GL_LINK_STATUS and report the program info log |
| Attribute/uniform handles are not always validated | A missing or optimized-away shader variable can return −1 | Validate locations after linking |
| Depth state and depth-buffer availability are assumed | Correct overlap requires both a depth test and an actual depth buffer | Request an EGL depth configuration and clear the depth buffer every frame |
| UI thread writes renderer rotation properties directly | The renderer runs on the GL thread; shared mutable state needs a safe handoff | Use queueEvent or an explicitly synchronized/volatile state model |
| Bézier sampling excludes t = 1 in the shown float loop | Endpoints can be missing and adjacent segments can leave a gap | Use integer sample indices and include the final endpoint |
| Each curve may be centred independently | The two boundaries can lose their intended spacing/alignment | Use one common translation for a paired surface |
| Culling is not part of the basic lesson | Incorrect winding can become invisible when culling is later enabled | Keep winding consistent and enable culling only after validating every surface |

## 15.1 Shader compilation and linking checklist

For every shader:

1. create the shader object;
2. upload shader source;
3. compile;
4. query compile status;
5. read and log the info log if compilation failed.

For the program:

1. create program;
2. attach compiled shader objects;
3. link;
4. query link status;
5. read the program info log if linking failed;
6. retrieve and validate attribute/uniform locations only after a successful link.

A returned shader or program ID is not proof of successful compilation or linking.

## 15.2 GL thread and Android UI thread

The renderer callbacks run on GLSurfaceView's GL thread. Touch events and Activity callbacks normally run on Android's UI thread.

Do not perform GL calls from the Activity or touch handler. For state updates, queue a small operation onto the GL thread:

~~~kotlin
queueEvent {
    renderer.rotY = newAngle
}
~~~

If the surface is using RENDERMODE_WHEN_DIRTY, request a frame after the state change. If it is continuously rendering, the next frame will consume the updated state, but synchronization still matters.

## 15.3 Depth testing

For a closed 3D character, front/back and side surfaces overlap in screen space. The depth test allows the nearer fragment to win.

Typical frame setup:

~~~java
GLES20.glEnable(GLES20.GL_DEPTH_TEST);
GLES20.glDepthFunc(GLES20.GL_LEQUAL);
GLES20.glClear(
    GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT
);
~~~

This code is only half of the requirement. The EGL configuration must provide a depth buffer. Verify the chosen EGL config rather than assuming the default surface has sufficient depth storage.

---

# 16. Step-by-step implementation workflow

This is the recommended build order for the lesson. It isolates geometry bugs from shader, buffer and matrix bugs.

## Phase A — Make the straight-edged Character A

1. Create the 22 XYZ position records.
2. Confirm symmetry about x = 0.
3. Derive the inner opening with the trigonometric calculations.
4. Create the 15 groups of six indices.
5. Verify the index count is 90 and the maximum index is 21.
6. Create a position buffer and a color buffer.
7. Create the shader program and validate compile/link status.
8. Configure the two attributes with sizes 3 and 4 respectively.
9. Upload MVP and call glDrawElements with a matching index-buffer type.
10. Enable depth testing and rotate the object to inspect every side.

**Checkpoint:** the letter A must be visible as a closed solid, not merely a flat front polygon.

## Phase B — Validate the curve function in 2D

1. Implement one cubic Bézier evaluator.
2. Test t = 0 and t = 1.
3. Reproduce the lecture's Q(0.1) = (0.3, 2.85) example.
4. Sample with an integer loop.
5. Implement two segments that share the middle endpoint.
6. Draw control polygons and sample points before attempting a 3D surface.

**Checkpoint:** both segments join at exactly one shared point and the expected S outline is visible.

## Phase C — Build the front surface

1. Define the second boundary curve.
2. Use the same number of samples on each boundary.
3. Apply one common centring translation.
4. Interleave the P/Q samples.
5. Generate six indices per strip.
6. Draw the mesh as lines to inspect the connectivity.
7. Switch to GL_TRIANGLES after checking the strip pattern.

**Checkpoint:** no gaps, crossed strips or unexpected index values.

## Phase D — Extrude the character

1. Duplicate all front positions at negative Z.
2. Generate back-face triangles with reversed winding.
3. Connect outer boundary edges to the back boundary.
4. Connect inner boundary edges to the back boundary.
5. Close the start and end cross-sections.
6. Assign yellow front and red back colors.
7. Inspect the mesh with depth testing and rotation.

**Checkpoint:** the object is a closed 3D volume, with no open seams around the boundary.

## Phase E — Add interaction

1. Add X/Y/Z rotation state to the renderer.
2. Add a scale factor.
3. Add drag-to-rotate updates through the GL thread.
4. Add reset and auto-rotation controls.
5. Confirm that the render loop can pause or switch to dirty mode when animation is off.

**Checkpoint:** rotating the model reveals front, back and side surfaces without depth-order flicker.

---

# 17. Practical exercises and verification questions

### Exercise 1 — Audit the Character A arrays

Calculate the number of XYZ floats, RGBA floats, index values and triangles. Check the minimum and maximum index.

Expected counts: 66 position floats, 88 color floats, 90 index values and 30 triangles.

### Exercise 2 — Fix the Java buffer/index path

Choose one compatible solution:

- ES 3.x + direct IntBuffer + GL_UNSIGNED_INT;
- ES 2.0 + direct ShortBuffer + GL_UNSIGNED_SHORT.

Update the view context request, typed buffer and draw enum together.

### Exercise 3 — Validate the inner opening

Recalculate k, theta, alpha, i and j. Then derive x0, x1, z0 and z1. Explain why the final Z values include the 0.3 reference depth.

### Exercise 4 — Test the Bézier basis

Evaluate the lecture's control points at t = 0, 0.1, 0.2 and 1.0. Compare with the expected coordinates in Section 7.

### Exercise 5 — Check continuity

Verify that the first segment ends at the same point where the second begins. Then inspect the derivatives at the shared point. Explain why positional continuity does not automatically guarantee tangent continuity.

### Exercise 6 — Verify index topology

For N paired samples, prove that the front strip contains N−1 quads, 2(N−1) triangles and 6(N−1) indices.

### Exercise 7 — Close the extrusion

Remove the side-wall triangles and observe the open shell. Add outer, inner, start and end walls. Explain which boundary edges each wall closes.

### Exercise 8 — Compare Character A and Character V

The A source has 22 position records and 90 indices. The Kotlin V source has 12 position records and 60 indices. Explain how the geometry complexity and the number of triangles differ.

---

# 18. Key engineering ideas to retain

- A complex letterform is still a mesh: vertices define positions, indices define topology, and attributes define per-vertex data.
- Character A uses 22 source position records and 15 two-triangle patches.
- The inner A contour is calculated with trigonometry and mirrored across the centre line.
- A cubic Bézier curve uses four control points and a parameter t from 0 to 1.
- Two cubic segments can form one longer S curve when they share an endpoint.
- Sampling the same two boundaries with matching parameter values creates correspondence for surface construction.
- A pair of corresponding samples forms a quad strip, which is triangulated into two triangles.
- The back face must use reversed winding if outward-facing orientation is required.
- Side walls connect front and back boundary edges; without them, the extrusion is an open shell.
- The index element type, NIO buffer type and GL draw enum must agree.
- OpenGL ES capability comes from the EGL context actually created, not merely the imported GLES class.
- All GL calls belong on the GL thread; UI state should be handed to that thread safely.

## Related repository modules

- [06 — OpenGL ES 2D Shapes](../06-opengl-es-2d-shapes/README.md)
- [07 — 3D Pyramids, Per-Vertex Color, Indexed Cubes and Rotation](../07-opengl-es-3d-pyramid-indexed-cube-rotation/README.md)
- [04 — 3D Camera Projections](../04-3d-camera-projections/README.md)
- [05 — 3D Dancing Robot and Quaternion Animation](../05-3d-dancing-robot-quaternion-simulation/README.md)
