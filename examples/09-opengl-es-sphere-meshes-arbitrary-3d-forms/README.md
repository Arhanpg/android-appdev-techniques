# 09. OpenGL ES — Sphere Meshes and Arbitrary 3D Forms

This module advances from hand-designed character meshes and Bézier surfaces to geometry that is naturally described by angular coordinates. It develops two ideas from the lecture:

1. Generate a sphere by sampling latitude and longitude angles, converting each sample to XYZ coordinates, and connecting adjacent grid cells with triangles.
2. Construct a more complicated arbitrary object by positioning two spheres apart and joining selected circular sections with a polygonal connector surface.

The uploaded source archives also contain two implementations named \`HalfCone\`. They are valuable companion examples for circle/ring geometry, color buffers, triangle lists and triangle strips. They are **not** the latitude/longitude sphere implementation in the lecture, and they are not the two-sphere connector. The repository keeps these source snapshots separate and explains their differences.

> **Visual diagrams:** [Spherical coordinates](assets/sphere-geometry/spherical-coordinates.svg) · [Latitude/longitude mesh and indexing](assets/sphere-geometry/sphere-grid-and-indices.svg) · [Two-sphere bridge profile](assets/sphere-geometry/two-spheres-and-connector.svg) · [Mesh construction pipeline](assets/sphere-geometry/mesh-pipeline.svg)
>
> **Code:** [Pure Kotlin sphere/connector builder](reference-implementation/SphereConnectorMesh.kt) · [JVM tests](reference-implementation/SphereConnectorMeshTest.kt) · [GLES20 renderer](android-renderer/ArbitraryFormRenderer.kt) · [Touch-enabled SurfaceView](android-renderer/ArbitraryFormSurfaceView.kt) · [Uploaded Java/Kotlin HalfCone sources](source-snapshots/README.md)

## Learning outcomes

After completing this module, you should be able to:

- explain why a sphere is a sampled parametric surface rather than a single primitive;
- derive a sphere point from radius, latitude angle and longitude angle;
- convert degrees/radians correctly and understand the coordinate convention;
- choose latitude and longitude segment counts and predict the resulting memory and triangle counts;
- store sphere positions and per-vertex colors in parallel arrays;
- generate two triangles for every latitude/longitude grid cell;
- distinguish vertex-generation loop bounds from cell/index-generation loop bounds;
- explain seam duplication, pole degeneracy and their effect on mesh topology;
- create two translated spheres by changing their center positions;
- extract or regenerate circular cross-section rings at selected latitudes;
- connect adjacent rings into a polygonal surface;
- use colors to distinguish spheres and the bridge;
- understand the difference between \`GL_TRIANGLES\`, \`GL_TRIANGLE_STRIP\`, and indexed drawing;
- audit the supplied Java/Kotlin HalfCone implementations and identify their limitations.

---

# 1. The geometry problem: from a sphere to an arbitrary solid

The lecture starts with an object that looks like two spheres connected by a narrower, irregular polygonal section. Instead of attempting to define the entire object as one complicated shape, decompose it into simpler pieces:

~~~text
      upper sphere
          |
          | selected circular boundary ring
          v
     connector surface
     made from ring patches
          |
          | selected circular boundary ring
          v
      lower sphere
~~~

This is a modelling strategy, not a special OpenGL feature. The application defines the geometry of each component and submits all of them through the same rendering pipeline.

A sphere is a good first component because its coordinates have a compact mathematical definition. A connector can then be built from circular cross-sections. The connector's shape is controlled by the radii and vertical positions of those rings.

## 1.1 Why not model the whole object as one arbitrary list of points?

A monolithic list would make it difficult to reason about:

- the sphere curvature;
- the connector's width at each height;
- how the connector joins the spheres;
- how to change the sphere radius without manually editing every point;
- how to change the connector waist without changing the sphere geometry.

By splitting the object into surface patches, each component has a smaller, understandable rule:

| Component | Geometry rule |
|---|---|
| Sphere | Latitude/longitude parametric grid |
| Sphere copy | Same geometry, translated along Y |
| Connector | A sequence of circular rings with changing radius and Y |
| Surface cells | Two triangles per adjacent grid/ring cell |
| Color | An RGBA value associated with each vertex |

The final rendered object is still just triangles, positions, colors, matrices and draw calls.

---

# 2. Spherical coordinates: derive one point before writing a loop

A sphere with radius \(r\), centred at the origin, contains all points whose distance from the origin is \(r\):

\[
x^2+y^2+z^2=r^2
\]

The challenge is to generate many points satisfying this equation in a way that naturally covers the surface.

The lecture uses two angles:

- \(\theta\) (theta): latitude-like angle measured down from the positive Y axis;
- \(\phi\) (phi): longitude angle rotating around the Y axis in the XZ plane.

The parameter ranges are:

\[
0\leq\theta\leq\pi
\]

\[
0\leq\phi\leq2\pi
\]

The radius \(r\) is constant for every point on one sphere.

## 2.1 Derive the Y coordinate

The position vector has length \(r\). Its angle from the positive Y axis is \(\theta\). The projection onto the Y axis is the adjacent side of the right triangle:

\[
y=r\cos(\theta)
\]

At the north pole:

\[
\theta=0 \Rightarrow y=r
\]

At the equator:

\[
\theta=\frac{\pi}{2}\Rightarrow y=0
\]

At the south pole:

\[
\theta=\pi\Rightarrow y=-r
\]

This is why theta starts at zero and ends at pi: it sweeps from the top of the sphere to the bottom.

## 2.2 Derive the X and Z coordinates

The remaining component of the radius vector lies in the XZ plane. Its length is:

\[
\rho=r\sin(\theta)
\]

The longitude angle \(\phi\) resolves this horizontal component into X and Z:

\[
x=\rho\cos(\phi)
\]

\[
z=\rho\sin(\phi)
\]

Substitute \(\rho=r\sin(\theta)\):

\[
\boxed{x=r\cos(\phi)\sin(\theta)}
\]

\[
\boxed{y=r\cos(\theta)}
\]

\[
\boxed{z=r\sin(\phi)\sin(\theta)}
\]

These are exactly the lecture's three equations.

![Spherical coordinate system using theta from positive Y and phi around the Y axis](assets/sphere-geometry/spherical-coordinates.svg)

## 2.3 Prove that the generated point lies on the sphere

Substitute the three formulas into the sphere equation:

\[
\begin{aligned}
x^2+y^2+z^2
&=r^2\cos^2(\phi)\sin^2(\theta)\\
&\quad+r^2\cos^2(\theta)\\
&\quad+r^2\sin^2(\phi)\sin^2(\theta)
\end{aligned}
\]

Group the X and Z terms:

\[
=r^2\sin^2(\theta)
\left(\cos^2(\phi)+\sin^2(\phi)\right)
+r^2\cos^2(\theta)
\]

Use the trigonometric identity:

\[
\cos^2(\phi)+\sin^2(\phi)=1
\]

Then:

\[
=r^2\sin^2(\theta)+r^2\cos^2(\theta)
\]

Again use the identity:

\[
\sin^2(\theta)+\cos^2(\theta)=1
\]

Therefore:

\[
\boxed{x^2+y^2+z^2=r^2}
\]

This proves that every generated point lies on the sphere surface, apart from tiny floating-point rounding error.

## 2.4 Why angles must be in radians

Java/Kotlin's \`Math.sin()\`, \`Math.cos()\` and Kotlin's \`kotlin.math.sin/cos\` expect radians.

The lecture's code correctly uses:

\[
\theta=\frac{\text{row}\times\pi}{N_{\text{latitude}}}
\]

\[
\phi=\frac{\text{col}\times2\pi}{N_{\text{longitude}}}
\]

Do not pass a degree value such as 30 directly to \`sin()\`. Convert degrees to radians first:

\[
\text{radians}=\text{degrees}\times\frac{\pi}{180}
\]

For example:

\[
30^\circ=\frac{\pi}{6}\approx0.523599
\]

The loop parameters are angular coordinates; they are not pixel positions or vertex indices.

---

# 3. Turn latitude and longitude into a discrete grid

A GPU does not render a continuous mathematical surface directly. It renders a finite mesh approximation. We therefore sample the sphere at a fixed number of latitude and longitude divisions.

Let:

- \(L\) = number of latitude subdivisions;
- \(G\) = number of longitude subdivisions;
- \(r\) = sphere radius.

The lecture uses 30 latitude divisions and 30 longitude divisions, with radius 2.

## 3.1 Latitude loop

The lecture's structure is:

~~~java
for (int row = 0; row <= noLatitude; row++) {
    double theta = row * Math.PI / noLatitude;
    double sinTheta = Math.sin(theta);
    double cosTheta = Math.cos(theta);

    // loop through longitudes for this latitude
}
~~~

The row loop includes both endpoints:

- row 0 gives theta = 0, the north pole;
- row L gives theta = pi, the south pole.

There are \(L+1\) latitude rows, not L, because a subdivision count describes the intervals between samples.

For \(L=30\), the row indices are 0 through 30: 31 rows.

## 3.2 Longitude loop

For each latitude row:

~~~java
for (int col = 0; col <= noLongitude; col++) {
    double phi = col * 2.0 * Math.PI / noLongitude;
    double sinPhi = Math.sin(phi);
    double cosPhi = Math.cos(phi);

    // calculate x, y, z and append the vertex
}
~~~

The longitude loop also includes both endpoints:

- col 0 gives phi = 0;
- col G gives phi = 2pi.

These two endpoints occupy the same geometric location for a fixed latitude. Keeping both records duplicates the seam so the grid can be indexed as a rectangular array without wrapping the final column back to the first manually.

For \(G=30\), there are 31 columns.

## 3.3 Calculate the three coordinates

Inside the inner loop:

~~~java
double x = cosPhi * sinTheta;
double y = cosTheta;
double z = sinPhi * sinTheta;

vertices[vertexIndex++] = (float) (radius * x);
vertices[vertexIndex++] = (float) (radius * y);
vertices[vertexIndex++] = (float) (radius * z);
~~~

The lecture first calculates unit-sphere coordinates and then multiplies by the radius. This is a good design choice because the angular direction is independent of the sphere size.

To move the sphere away from the origin, add its centre to the coordinate:

~~~java
xWorld = centerX + radius * x;
yWorld = centerY + radius * y;
zWorld = centerZ + radius * z;
~~~

For the lecture's two spheres, only the Y coordinate changes:

~~~java
upperY = radius * y + distance;
lowerY = radius * y - distance;
~~~

The \`distance\` variable is the offset of each sphere centre, not the gap between their surfaces.

![Sphere grid showing latitude rows, longitude columns, seam duplication and a grid cell](assets/sphere-geometry/sphere-grid-and-indices.svg)

---

# 4. Data structures and exact sphere counts

The lecture stores the positions in a flat float array. This representation is simple and works directly with a FloatBuffer.

Each vertex is an XYZ triple:

\[
P_i=(x_i,y_i,z_i)
\]

The flat layout is:

~~~text
[x0, y0, z0,  x1, y1, z1,  x2, y2, z2, ...]
~~~

The first element of vertex \(i\) is at offset:

\[
3i
\]

So:

~~~java
vertices[vertexIndex++] = (float) (radius * x);
vertices[vertexIndex++] = (float) (radius * y);
vertices[vertexIndex++] = (float) (radius * z);
~~~

The post-increment is an append operation: write at the current offset, then move to the next float.

## 4.1 Number of generated vertex records

There are \(L+1\) rows and \(G+1\) columns:

\[
\boxed{V=(L+1)(G+1)}
\]

For 30 × 30:

\[
V=31\times31=961
\]

## 4.2 Number of position floats

Each record contains three coordinates:

\[
F_p=3V
\]

\[
F_p=3\times961=2883
\]

The number of bytes for a Java/Kotlin float array in a direct buffer is:

\[
B_p=4F_p
\]

\[
B_p=4\times2883=11,532\text{ bytes}
\]

## 4.3 Number of grid cells, triangles and indices

A cell exists between adjacent rows and adjacent columns. There are L row intervals and G column intervals:

\[
C=LG
\]

Every cell is a quadrilateral patch, split into two triangles:

\[
T=2LG
\]

Each triangle references three vertices:

\[
I=3T=6LG
\]

For 30 × 30:

| Quantity | Formula | Result |
|---|---:|---:|
| Latitude samples | L + 1 | 31 |
| Longitude samples | G + 1 | 31 |
| Vertex records | 31 × 31 | 961 |
| Grid cells | 30 × 30 | 900 |
| Triangles | 900 × 2 | 1,800 |
| Index values | 1,800 × 3 | 5,400 |

If 16-bit indices are used, the index buffer occupies:

\[
5,400\times2=10,800\text{ bytes}
\]

This is why indexed drawing is an efficient representation for a regular sphere grid: each sampled point is stored once and reused by neighbouring triangles.

## 4.4 Why use double for trigonometry and float for GPU arrays?

The lecture calculates theta, phi, sine and cosine as \`double\`, then casts the final coordinates to \`float\`.

This gives:

- double-precision intermediate angle calculations;
- float-sized position data for the GPU;
- a compact vertex buffer;
- less repeated storage than keeping the entire mesh in doubles.

OpenGL ES vertex attributes commonly use floating-point values, so FloatBuffer is appropriate for the position and color arrays.

---

# 5. Connect each grid cell with two triangles

Once the vertex array has been generated, each row/column pair can be converted into six indices.

The lecture's indexing pattern uses:

~~~java
int p0 = (row * (noLongitude + 1)) + col;
int p1 = p0 + noLongitude + 1;

index[indexIndex++] = p0;
index[indexIndex++] = p1;
index[indexIndex++] = p0 + 1;

index[indexIndex++] = p1;
index[indexIndex++] = p1 + 1;
index[indexIndex++] = p0 + 1;
~~~

Understand the position of each point:

- \(P_0\): current row, current column;
- \(P_0+1\): current row, next column;
- \(P_1\): next row, current column;
- \(P_1+1\): next row, next column.

These four grid corners form a quad:

~~~text
P0 -------- P0+1
 |          / |
 |        /   |
 |      /     |
P1 -------- P1+1

Triangle 1: P0, P1, P0+1
Triangle 2: P1, P1+1, P0+1
~~~

The exact winding matters when face culling is enabled. The coordinate convention in the lecture and the ordering above produce the opposite winding from an outward-facing counter-clockwise convention at a representative point on the sphere. The reference builder reverses the order for outward-facing triangles. If you copy the lecture's original order, do not enable back-face culling until you have checked the front-face convention.

## 5.1 A critical loop-boundary distinction

The lecture's vertex loops must use inclusive bounds:

~~~java
for (int row = 0; row <= noLatitude; row++)
for (int col = 0; col <= noLongitude; col++)
~~~

They create the final row and seam column.

The index loops must use exclusive upper bounds:

~~~java
for (int row = 0; row < noLatitude; row++) {
    for (int col = 0; col < noLongitude; col++) {
        // this row/column pair identifies a valid cell
    }
}
~~~

Why?

- When row = L, there is no next latitude row.
- When col = G, there is no next longitude column.
- The index formula accesses both the next row and next column.

If the index loops also use \`<=\`, the final iteration can calculate an index beyond the final vertex record. The screenshot's visible index-generation loop appears to use inclusive bounds; that should be corrected even though the vertex-generation loop legitimately uses them.

## 5.2 Pole degeneracy

At row 0:

\[
\sin(0)=0
\]

So all longitude positions collapse to the north pole.

At row L:

\[
\sin(\pi)=0
\]

So all longitude positions collapse to the south pole.

The grid therefore contains repeated positions at the poles, and some triangles in the first/last latitude bands have zero area. This is a common simple UV-sphere construction.

A more optimized sphere can use a single pole vertex and triangle fans for the top and bottom caps, but that requires a slightly different index-generation strategy. The lecture keeps a uniform grid because it is easier to understand and extend.

---

# 6. Per-vertex gradient color

The lecture wants the sphere to transition from red to yellow. An RGBA color is a four-component value:

\[
C=(R,G,B,A)
\]

Red is:

\[
C_{red}=(1,0,0,1)
\]

Yellow is:

\[
C_{yellow}=(1,1,0,1)
\]

Only the green channel needs to change from zero to one. The red and alpha channels stay at one, and blue stays zero.

## 6.1 Use the row to calculate a color parameter

The code can derive a normalized parameter from the current latitude:

~~~java
float tcolor = (float) row / (float) noLatitude;
~~~

At the top:

\[
t_{color}=0
\]

At the bottom:

\[
t_{color}=1
\]

Then:

~~~java
colors[colorIndex++] = 1.0f;       // red
colors[colorIndex++] = tcolor;    // green gradient
colors[colorIndex++] = 0.0f;       // blue
colors[colorIndex++] = 1.0f;       // alpha
~~~

This gives:

\[
C(t)=(1,t,0,1)
\]

At each triangle fragment, the rasterizer interpolates the vertex colors. The application does not calculate a separate color for every pixel.

## 6.2 Second sphere gradient

The second sphere can use a different color ramp. For example, it can start green and move toward a lighter green/yellow tone.

The important structural point is that the sphere's geometry algorithm does not need to change. Only the color endpoints change.

The reference implementation accepts \`colorStart\` and \`colorEnd\`, then interpolates between them using the global latitude row. This avoids duplicating the entire sphere generator for every color scheme.

## 6.3 Color buffer layout

Each vertex has four floats:

~~~text
[r0, g0, b0, a0,  r1, g1, b1, a1, ...]
~~~

The number of color floats is:

\[
F_c=4V
\]

For 961 vertices:

\[
F_c=3844
\]

The color buffer must have exactly the same number of vertex records as the position buffer. Record \(i\) in the position array and record \(i\) in the color array describe the same logical vertex.

---

# 7. Build two spheres by translating their centres

The lecture next duplicates the sphere and moves the copies along Y.

For the first sphere:

\[
(x_1,y_1,z_1)=(rx,\;ry+d,\;rz)
\]

For the second sphere:

\[
(x_2,y_2,z_2)=(rx,\;ry-d,\;rz)
\]

where:

- \(d\) is the centre offset;
- \(r\) is the sphere radius;
- \((x,y,z)\) is the unit-sphere sample.

The lecture screenshot uses:

\[
r=2,\qquad d=3
\]

The two sphere centres are at:

\[
C_1=(0,3,0)
\]

\[
C_2=(0,-3,0)
\]

The centre-to-centre distance is 6. Each sphere has diameter 4, so two complete spheres have a two-unit gap between their nearest points. This gap is where the connector is placed.

## 7.1 Do not confuse centre offset with sphere separation

The parameter \`dist=3\` is the displacement of each sphere from the origin. It is not the centre-to-centre distance.

The centre-to-centre distance is:

\[
D=3-(-3)=6
\]

For equal radii \(r=2\), the unfilled gap is:

\[
g=D-2r=6-4=2
\]

This check is useful before generating the bridge.

## 7.2 Why can the second sphere reuse the same angular coordinates?

The shape is identical. Only the centre changes. Therefore:

- theta samples remain the same;
- phi samples remain the same;
- radius remains the same;
- the X and Z coordinates remain the same;
- the Y coordinate receives a positive or negative offset.

This is a simple example of separating local geometry from world placement.

In a more general 3D engine, the same sphere mesh could be stored once and drawn twice with two different model matrices. The lecture instead demonstrates generating separate vertex arrays with the Y offset incorporated into the positions. Both methods are valid; sharing one mesh with transforms usually avoids duplicated CPU/GPU geometry.

---

# 8. Extract latitude rings to attach the connector

A latitude row is a circular cross-section of the sphere.

For a fixed theta:

\[
y_{local}=r\cos(\theta)
\]

\[
\rho=r\sin(\theta)
\]

The corresponding ring points are:

\[
x=\rho\cos(\phi)
\]

\[
z=\rho\sin(\phi)
\]

For the upper sphere centred at \(+d\):

\[
y_{upper}=d+r\cos(\theta)
\]

For the lower sphere centred at \(-d\):

\[
y_{lower}=-d+r\cos(\theta)
\]

The lecture screenshots use row numbers to select particular cross-sections and place them into a separate \`ring[]\` array. This is an efficient way to create a connector that meets the sphere at a circular boundary.

## 8.1 Calculate the attachment rings for the example

For 30 latitude divisions:

\[
\theta_{row}=\frac{row\pi}{30}
\]

The upper attachment row shown is row 20:

\[
\theta_{20}=\frac{20\pi}{30}=\frac{2\pi}{3}=120^\circ
\]

\[
y_{local}=2\cos(120^\circ)=-1
\]

The upper sphere centre is at +3, therefore:

\[
y_{upper}=3-1=2
\]

Its ring radius is:

\[
\rho=2\sin(120^\circ)=\sqrt{3}\approx1.732
\]

The lower attachment row is row 10:

\[
\theta_{10}=\frac{10\pi}{30}=\frac{\pi}{3}=60^\circ
\]

\[
y_{local}=2\cos(60^\circ)=1
\]

The lower sphere centre is at −3:

\[
y_{lower}=-3+1=-2
\]

Its ring radius is also:

\[
\rho=2\sin(60^\circ)=\sqrt{3}\approx1.732
\]

Thus the attachment rings are equal in radius and positioned at Y = +2 and Y = −2.

## 8.2 Important topology: remove the sphere caps at the join

If both complete spheres are drawn and the connector is simply placed between them, the connector may run through the sphere surfaces. The depth buffer can hide much of the bridge because the full sphere still occupies the same region.

A cleaner mesh construction is:

- upper sphere patch: rows 0 through 20;
- lower sphere patch: rows 10 through 30;
- connector surface: begins at the upper sphere's row-20 ring and ends at the lower sphere's row-10 ring.

The selected rings become open boundaries of the sphere patches, and the bridge closes those boundaries. This creates one connected outer surface without drawing hidden sphere caps inside the bridge.

For the chosen profile, each sphere patch has 21 rows × 31 columns = 651 vertices and 3,600 indices (1,200 triangles). The six-ring connector has 186 vertices and 900 indices (300 triangles). Drawing the three components separately therefore submits 2,700 triangles and 8,100 index values.\n\n![Two sphere patches connected by a narrowed ring-profile surface](assets/sphere-geometry/two-spheres-and-connector.svg)

The reference builder supports partial sphere patches through \`startRow\` and \`endRow\`. It uses the original global row number when calculating theta, so the geometry matches the corresponding rows of a complete sphere.

![Two sphere patches with their attachment rings and a connector that narrows at the waist](assets/sphere-geometry/two-spheres-and-connector.svg)

---

# 9. Construct the connector as a sequence of circular rings

The lecture's arbitrary object uses a polygonal bridge with a changing profile. A general way to describe this is a list of circular rings.

Each ring contains:

- a Y position;
- a radius.

For example:

~~~kotlin
val profile = listOf(
    ConnectorRing(centerY =  2.0f, radius = 1.732f), // upper sphere join
    ConnectorRing(centerY =  0.6f, radius = 1.000f),
    ConnectorRing(centerY =  0.2f, radius = 0.866f),
    ConnectorRing(centerY = -0.2f, radius = 0.866f),
    ConnectorRing(centerY = -0.6f, radius = 1.000f),
    ConnectorRing(centerY = -2.0f, radius = 1.732f)  // lower sphere join
)
~~~

These intermediate profile values are illustrative design controls following the lecture's idea of storing selected, scaled circular sections in a ring array. The screenshots do not provide a fully unambiguous complete six-ring table, so the reference implementation exposes the ring profile explicitly rather than claiming those values are a verbatim transcription of the instructor's entire source.

## 9.1 Generate one ring

For a ring of radius \(R_i\), at vertical position \(Y_i\):

\[
x=R_i\cos(\phi)
\]

\[
y=Y_i
\]

\[
z=R_i\sin(\phi)
\]

Use the same longitude sampling as the sphere:

\[
\phi=\frac{col\cdot2\pi}{G}
\]

The final column duplicates the first point to close the ring.

## 9.2 Join adjacent rings

Suppose ring i and ring i+1 each have G+1 samples. For one column j:

- \(P_0\): ring i, column j;
- \(P_0+1\): ring i, column j+1;
- \(P_1\): ring i+1, column j;
- \(P_1+1\): ring i+1, column j+1.

Again, each quad becomes two triangles.

With R profile rings:

\[
V_{connector}=R(G+1)
\]

\[
C_{connector}=(R-1)G
\]

\[
T_{connector}=2(R-1)G
\]

\[
I_{connector}=6(R-1)G
\]

For six profile rings and 30 longitude segments:

| Quantity | Calculation | Result |
|---|---:|---:|
| Profile rings | R | 6 |
| Samples per ring | G + 1 | 31 |
| Connector vertices | 6 × 31 | 186 |
| Connector cells | 5 × 30 | 150 |
| Connector triangles | 150 × 2 | 300 |
| Connector indices | 300 × 3 | 900 |

The connector is not a sphere. It is a separate ring-based polygonal surface designed to meet the selected sphere boundaries.

## 9.3 How the profile controls the shape

The profile can be changed without touching the ring sampling code:

- a smaller middle radius makes a narrow neck;
- a larger middle radius makes a bulge;
- more intermediate rings make a smoother transition;
- fewer rings create a more angular, low-poly connector;
- changing ring Y values changes the length of the bridge.

This is a simple parametric model: the topology remains fixed while the profile parameters change the geometry.

## 9.4 Build a matching attachment ring

The first connector ring must match the upper sphere's selected latitude ring:

- same number of longitude samples;
- same angular direction;
- same radius;
- same Y coordinate;
- same centre and axis convention.

The final connector ring must similarly match the lower sphere's selected boundary.

If the sphere uses a seam at phi = 0 and 2pi, the connector must use the same seam orientation. A mismatch can produce twisted triangles or a visible seam.

---

# 10. Colors for the spheres and connector

The lecture assigns different gradients to the spheres. It also allows the connector color to transition between them.

A robust implementation should treat color as an attribute parallel to position:

~~~text
Sphere 1 positions  <-> Sphere 1 colors
Sphere 2 positions  <-> Sphere 2 colors
Bridge positions    <-> Bridge colors
~~~

The reference builder linearly interpolates between start and end RGBA values:

\[
C(t)=C_{start}+(C_{end}-C_{start})t
\]

For the sphere, t is based on normalized latitude. For the connector, t is based on the profile-ring index.

This is not lighting. It is a color gradient encoded into vertex attributes and interpolated by the rasterizer. A physically shaded sphere would also need normals and a lighting calculation in the shader.

## 10.1 Add lighting in a later extension

A sphere with only vertex colors can look flat even though its geometry is curved. To add directional lighting, calculate or generate a normal for each sphere vertex.

For a sphere centred at C:

\[
N=\frac{P-C}{r}
\]

Because the vector from the centre to the sphere surface has length r, dividing it by r creates a unit normal.

Then a simple diffuse term is:

\[
I=\max(0,N\cdot L)
\]

where L is a normalized direction toward the light. The fragment shader can multiply the vertex/base color by an ambient plus diffuse term.

The current reference mesh generator intentionally focuses on geometry, indices and color interpolation. It does not add lighting or normal attributes so that its output remains aligned with the lecture's example.

---

# 11. Upload buffers and draw the sphere meshes

The lecture follows the same NIO buffer process from the pyramid, cube and character lessons.

## 11.1 Position buffer

~~~java
ByteBuffer bb = ByteBuffer.allocateDirect(vertices.length * 4);
bb.order(ByteOrder.nativeOrder());

FloatBuffer vertexBuffer = bb.asFloatBuffer();
vertexBuffer.put(vertices);
vertexBuffer.position(0);
~~~

The byte capacity is:

\[
4\times\text{number of float values}
\]

The position attribute has three components:

~~~java
GLES20.glVertexAttribPointer(
    positionHandle,
    3,
    GLES20.GL_FLOAT,
    false,
    0,
    vertexBuffer
);
~~~

Because the array is tightly packed, stride zero tells OpenGL that consecutive XYZ records follow one another with no extra padding.

## 11.2 Color buffer

~~~java
ByteBuffer cb = ByteBuffer.allocateDirect(colors.length * 4);
cb.order(ByteOrder.nativeOrder());

FloatBuffer colorBuffer = cb.asFloatBuffer();
colorBuffer.put(colors);
colorBuffer.position(0);
~~~

The color attribute has four components:

~~~java
GLES20.glVertexAttribPointer(
    colorHandle,
    4,
    GLES20.GL_FLOAT,
    false,
    0,
    colorBuffer
);
~~~

Both the position and color attributes must use the same logical vertex order.

## 11.3 Index buffer

A sphere with 961 vertices fits comfortably in 16-bit index range. Use a direct ShortBuffer:

~~~java
ByteBuffer ib = ByteBuffer.allocateDirect(indices.length * 2);
ib.order(ByteOrder.nativeOrder());

ShortBuffer indexBuffer = ib.asShortBuffer();
indexBuffer.put(indices);
indexBuffer.position(0);
~~~

Then draw:

~~~java
GLES20.glDrawElements(
    GLES20.GL_TRIANGLES,
    indexCount,
    GLES20.GL_UNSIGNED_SHORT,
    indexBuffer
);
~~~

The count is the number of index elements, not the number of triangles and not the number of vertex floats.

If you use \`IntBuffer\` and \`GL_UNSIGNED_INT\`, you need an OpenGL ES 3.x-compatible context or an appropriate extension. The source archive's MyView requests an ES 2.0 context, so the short-index route is the safer match for the shown project.

## 11.4 Wireframe first, solid triangles second

The transcript first draws the sphere as a wire mesh. This helps inspect the latitude/longitude structure.

For a true wireframe, use a line index pattern or draw line strips for latitude and longitude loops. A triangle index array passed with GL_LINES will simply interpret consecutive pairs of index values as edges; it does not necessarily produce the clean grid you intended.

After inspecting the mesh, use GL_TRIANGLES to render the solid surface.

![Sphere mesh data flow from angle loops to buffers, indices and triangles](assets/sphere-geometry/mesh-pipeline.svg)

---

# 12. The uploaded HalfCone examples: what they actually implement

Two archives were supplied alongside this lecture:

- \`Design-Graphics-with-OpenGL-HalfCone_rev1.zip\`: Java source.
- \`Test2(3).zip\`: Kotlin Android application with a HalfCone screen and UI controls.

Both are useful, but their geometry is different from the sphere lesson.

## 12.1 Java HalfCone: a hollow circular band assembled from triangle patches

The Java source defines:

~~~java
private float circle_radius = 1;
private float circle_linewidth = 0.3f;
private float circle_resolution = 5;
private final float[] inner_color = {1, 0, 0, 1};
private final float[] outer_color = {1, 0, 1, 0};
~~~

For each angle, it calculates an outer and inner point:

\[
P_{outer}=(r\cos a,\;r\sin a,\;z_{outer})
\]

\[
P_{inner}=((r-w)\cos a,\;(r-w)\sin a,\;z_{inner})
\]

where w is the ring width.

The helper \`initBuffer_Circle_Quadrant()\` emits six vertices per angular patch: two triangles forming one quadrilateral strip between the outer and inner circle positions.

The code calls the helper for four quadrants, changing signs to cover the full circle. It then fills position and color buffers and draws with:

~~~java
GLES32.glDrawArrays(GLES32.GL_TRIANGLES, 0, vertexCount);
~~~

This is a **non-indexed triangle-list representation**. The vertices are repeated for each patch rather than shared through an index array.

### Source-level count issue

The Java source allocates arrays for \`MAX_NO_VERTICES = 65536\`, but the actual generated vertex count is tracked in the local variable \`circle_index\`. The code later sets:

~~~java
vertexCount = circle_vertices.length / COORDS_PER_VERTEX;
~~~

That computes the allocated capacity (65,536 records), not the number of records actually written.

With a five-degree resolution, the four loops produce 74 angular helper calls; each helper emits six vertices. The intended populated count is therefore:

\[
74\times6=444\text{ vertices}
\]

The draw call instead receives 65,536. The remaining allocated positions/colors are zero-filled, so the renderer submits many degenerate trailing vertices. The correct fix is to retain the populated count and use that as the draw count (or trim the arrays to the populated length).

Another source detail: the outer color has alpha 0, but the fragment shader writes:

~~~glsl
gl_FragColor = vec4(vColor.xyz, 1);
~~~

This forces alpha to 1.0, so the uploaded outer alpha is not used and the shader is not producing transparency.

## 12.2 Kotlin HalfCone: an interleaved triangle strip

The Kotlin source uses:

~~~kotlin
val count = (segments + 1) * 2
~~~

For the default 72 segments:

\[
(72+1)\times2=146\text{ vertices}
\]

The loop stores two points for each angular sample:

~~~text
outer(0), inner(0),
outer(1), inner(1),
outer(2), inner(2),
...
outer(72), inner(72)
~~~

Each outer point uses radius \`rOuter\` and depth \`zOuter\`. Each inner point uses radius \`rInner\` and depth \`zInner\`.

The draw call is:

~~~kotlin
GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, vertexCount)
~~~

Adjacent pairs form triangles along the circular band. This is an **interleaved triangle strip**, not an indexed sphere mesh. It is a useful contrast with the lecture's regular triangle grid.

The Kotlin version creates direct FloatBuffers and uses three position components and four color components, which is consistent with its shader declarations.

## 12.3 Java and Kotlin implementations compared

| Property | Java HalfCone | Kotlin HalfCone |
|---|---|---|
| Geometry | Full circular band split into angular patches | Circular band between two rings at different radii/depths |
| Primitive | GL_TRIANGLES | GL_TRIANGLE_STRIP |
| Vertex storage | Repeated patch vertices | Interleaved outer/inner samples |
| Index buffer | None | None |
| Default angular resolution | 5 degrees | 72 segments |
| Intended populated vertices | 444 from loop arithmetic | 146 |
| Buffer strategy | Direct FloatBuffers | Direct FloatBuffers |
| Color | Per patch vertex, red/magenta | Outer magenta, inner red |
| Interactivity | Static Java renderer sample | Touch rotate, auto-rotate, reset, radius sliders |

Neither implementation stores latitude and longitude coordinates of a sphere. The lecture's sphere generator should therefore remain its own clearly named reference implementation.

---

# 13. Android architecture and libraries in the supplied project

The Kotlin HalfCone screen follows the same application structure used in the previous modules:

~~~text
MainActivity
   |
   +--> binds the HalfCone layout and controls
   |
   v
OpenGLHalfConeSurfaceView : GLSurfaceView
   |
   +--> requests an OpenGL ES 2.0 context
   +--> registers OpenGLHalfConeRenderer
   +--> receives touch events
   |
   v
OpenGLHalfConeRenderer
   |
   +--> compiles and links shaders
   +--> sets viewport and projection
   +--> updates model rotation and scale
   +--> draws HalfCone
   |
   v
HalfCone
   |
   +--> builds CPU-side position/color arrays
   +--> creates direct FloatBuffers
   +--> binds vertex attributes
   +--> glDrawArrays(GL_TRIANGLE_STRIP)
~~~

## 13.1 Libraries and classes

| API | Responsibility | Why the project uses it |
|---|---|---|
| GLSurfaceView | Android GL surface and rendering thread | Provides the EGL/OpenGL view lifecycle |
| GLSurfaceView.Renderer | Rendering callbacks | Separates resource setup, surface sizing and per-frame drawing |
| GLES20 | OpenGL ES 2.0 calls | Used by the Kotlin HalfCone renderer and draw class |
| GLES32 | OpenGL ES 3.2 API wrapper | Used by the original Java archive, even though the view requests ES 2.0 |
| Matrix | 4×4 transforms | Creates rotations, orthographic/frustum projection and camera view |
| ByteBuffer | Direct memory allocation | Allocates native-facing storage for FloatBuffer views |
| ByteOrder | Native byte order | Ensures typed buffer view uses the platform's native order |
| FloatBuffer | Position and color attributes | Stores XYZ and RGBA floats |
| Math / kotlin.math | Trigonometry | Generates points from angles using sine and cosine |
| MotionEvent | Touch input | Tracks finger movement to update rotations |
| SeekBar | Parameter controls | Adjusts radii, rotation and scale |
| JUnit | JVM unit testing | Checks limited math and parameter assumptions in the supplied app |

No external 3D engine is required. This is intentional: the course is teaching the geometry and the OpenGL pipeline directly.

## 13.2 Renderer responsibilities

In the Kotlin renderer:

- \`onSurfaceCreated()\` sets the clear color, enables the depth test, compiles/links the program and rebuilds the CPU buffers.
- \`onSurfaceChanged()\` sets the viewport, calculates an orthographic projection and positions the camera.
- \`onDrawFrame()\` clears the color/depth buffers, updates auto-rotation, builds the model/view/projection matrix and draws the geometry.

The renderer queries attribute and uniform locations every frame in the uploaded code. These handles are tied to the linked program and can be cached once after a successful link.

## 13.3 Touch controls and UI-to-GL-thread handoff

The SurfaceView updates rotation from touch deltas:

~~~kotlin
val dx = event.x - lastTouchX
val dy = event.y - lastTouchY

renderer.rotY = (renderer.rotY + dx * 0.5f) % 360f
renderer.rotX = (renderer.rotX + dy * 0.5f) % 360f
~~~

The Activity's seek bars update the outer radius, inner radius, Y/Z rotation and scale. The radius sliders call \`rebuildBuffers()\` after changing the mesh parameters.

The renderer executes on the GL thread, while touch events and Activity callbacks normally execute on the UI thread. A robust version should queue buffer rebuilding and renderer-state changes onto the GL thread:

~~~kotlin
openGLHalfConeSurfaceView.queueEvent {
    renderer.halfCone.rOuter = newRadius
    renderer.halfCone.rebuildBuffers()
}
~~~

Do not make GLES calls from the UI thread. For mutable state shared across threads, use a safe handoff rather than assuming ordinary property writes are automatically synchronized.

---

# 14. Engineering review and recommended corrections

The uploaded examples are useful teaching artifacts, but several details should be improved before using them as reusable production code. One distinction matters: importing the GLES32 Java wrapper while requesting an ES2 context is a configuration smell, but it is not by itself proof that every call fails. The actual API functions used and the capabilities of the current EGL context determine compatibility.

| Finding | Why it matters | Recommended correction |
|---|---|---|
| Java HalfCone uses allocated capacity as vertexCount | Draws 65,536 records although only 444 were populated | Retain \`circle_index / 3\` as the actual vertex count |
| Java fragment shader forces alpha to 1 | The outer color's alpha=0 is ignored | Pass \`vColor\` directly or explicitly configure blending and alpha |
| Java source imports GLES32 while MyView requests ES 2.0 | API wrapper import does not upgrade the EGL context | Use GLES20 calls or request/check a compatible ES 3.x context |
| Kotlin HalfCone does not validate segments | Zero segments divides by zero; negative values create invalid buffers | Require \`segments >= 3\` and validate radii/colors |
| Kotlin renderer recompiles shader without checking status | Shader errors may appear only as a blank frame | Check compile/link status and log info logs |
| Kotlin renderer queries locations every frame | Repeats work for values that do not change | Cache handles immediately after successful linking |
| Activity rebuilds CPU buffers from UI callbacks | UI and GL threads can race on mutable buffer fields | Use \`queueEvent { ... }\` for updates and rebuilds |
| Lecture's visible index-loop bounds appear inclusive | Final row/column has no following cell; indices can exceed the grid | Use \`row < noLatitude\` and \`col < noLongitude\` for index generation |
| Regular latitude/longitude grid duplicates the poles | Creates zero-area triangles | Accept for a simple teaching mesh or optimize with pole fans |
| Full spheres are drawn beneath connector surface | Connector may be hidden where geometry overlaps | Use sphere patches ending at the attachment latitude rings |
| Connector seam or ring sampling differs from sphere | Adjacent surfaces may not share identical boundary points | Reuse the exact same angular samples, row positions and radius |
| No normal attribute or lighting calculation | Vertex colors alone do not create directional shading | Add normalized sphere normals and a lighting shader as a later extension |

## 14.1 Correct sphere index loop

The valid version is:

~~~java
for (int row = 0; row < noLatitude; row++) {
    for (int col = 0; col < noLongitude; col++) {
        int p0 = row * (noLongitude + 1) + col;
        int p1 = p0 + noLongitude + 1;

        // Two triangles for this one quad cell.
        index[indexIndex++] = p0;
        index[indexIndex++] = p0 + 1;
        index[indexIndex++] = p1;

        index[indexIndex++] = p0 + 1;
        index[indexIndex++] = p1 + 1;
        index[indexIndex++] = p1;
    }
}
~~~

This version uses the outward-facing winding for the lecture's coordinate convention. If back-face culling is enabled, keep the winding consistent for the sphere and bridge.

## 14.2 Validate a sphere before uploading

For every generated vertex, compute:

\[
d=\sqrt{x^2+(y-centerY)^2+z^2}
\]

Then verify:

\[
|d-r|<\epsilon
\]

where epsilon is a small tolerance such as 0.0001 for this scale.

Also check:

- the position float count is divisible by three;
- the color float count is divisible by four;
- position and color record counts match;
- the index count is divisible by three;
- every decoded unsigned-short index is within the vertex array;
- the first and final longitude seam positions agree;
- upper/lower connector endpoint rings coincide with the corresponding sphere boundary rings.

These checks catch geometry bookkeeping errors before they become hard-to-debug GPU rendering artifacts.

---

# 15. Reference implementation: SphereConnectorMeshBuilder

The accompanying [SphereConnectorMesh.kt](reference-implementation/SphereConnectorMesh.kt) is a pure Kotlin geometry module. It has no Android or OpenGL imports, so its mathematics can be tested on the JVM. The companion [ArbitraryFormRenderer.kt](android-renderer/ArbitraryFormRenderer.kt) demonstrates how to upload and draw the upper sphere patch, lower sphere patch and connector with OpenGL ES 2.0. [ArbitraryFormSurfaceView.kt](android-renderer/ArbitraryFormSurfaceView.kt) hosts that renderer and forwards touch rotation through `queueEvent()`.

It provides:

- \`buildSphere()\`: generate a full sphere or a latitude patch;
- \`buildConnector()\`: connect a list of circular rings;
- \`lectureStyleConnectorProfile()\`: create a sample neck profile using the lecture's radius-2, distance-3 and latitude-30 setup;
- \`IndexedColorMesh\`: keep positions, colors and indices together with validation.

The builder stores indices as 16-bit values represented by Kotlin Short. When decoding a Short for validation, use:

~~~kotlin
val unsignedIndex = index.toInt() and 0xFFFF
~~~

A Short is signed in Kotlin/JVM. OpenGL's \`GL_UNSIGNED_SHORT\` interprets the same 16 bits as an unsigned value. Do not compare the signed Short directly with a positive vertex index above 32767.

## 15.1 Example: create the full red-to-yellow sphere

~~~kotlin
val upperColorStart = floatArrayOf(1f, 0f, 0f, 1f) // red
val upperColorEnd = floatArrayOf(1f, 1f, 0f, 1f)   // yellow

val sphere = SphereConnectorMeshBuilder.buildSphere(
    radius = 2f,
    latitudeSegments = 30,
    longitudeSegments = 30,
    centerY = 0f,
    colorStart = upperColorStart,
    colorEnd = upperColorEnd
)
~~~

This produces 961 vertex records and 5,400 index values.

## 15.2 Example: construct the two open sphere patches

~~~kotlin
val upperSphere = SphereConnectorMeshBuilder.buildSphere(
    radius = 2f,
    latitudeSegments = 30,
    longitudeSegments = 30,
    centerY = 3f,
    startRow = 0,
    endRow = 20,
    colorStart = floatArrayOf(1f, 0f, 0f, 1f),
    colorEnd = floatArrayOf(1f, 0.8f, 0f, 1f)
)

val lowerSphere = SphereConnectorMeshBuilder.buildSphere(
    radius = 2f,
    latitudeSegments = 30,
    longitudeSegments = 30,
    centerY = -3f,
    startRow = 10,
    endRow = 30,
    colorStart = floatArrayOf(0f, 0.7f, 0f, 1f),
    colorEnd = floatArrayOf(0.5f, 1f, 0f, 1f)
)
~~~

These patches leave circular openings at Y = +2 and Y = −2, each of radius approximately 1.732.

## 15.3 Example: generate the connector

~~~kotlin
val connectorProfile =
    SphereConnectorMeshBuilder.lectureStyleConnectorProfile(
        sphereRadius = 2f,
        centerDistance = 3f,
        latitudeSegments = 30
    )

val connector = SphereConnectorMeshBuilder.buildConnector(
    rings = connectorProfile,
    longitudeSegments = 30,
    colorStart = floatArrayOf(0f, 1f, 0f, 1f),
    colorEnd = floatArrayOf(1f, 0f, 0f, 1f)
)
~~~

Draw the three meshes with the same shader program and MVP matrix. If the connector's endpoints were calculated from the same sphere rows and the same longitude convention, the surfaces share their boundary rings. The complete Android example is in [ArbitraryFormRenderer.kt](android-renderer/ArbitraryFormRenderer.kt); it checks shader compile/link status, caches attribute/uniform handles, uses a direct ShortBuffer index path and draws each mesh with `GL_TRIANGLES`.

## 15.4 Upload one mesh

~~~kotlin
val positionBuffer = ByteBuffer.allocateDirect(mesh.positions.size * 4).run {
    order(ByteOrder.nativeOrder())
    asFloatBuffer().apply {
        put(mesh.positions)
        position(0)
    }
}

val colorBuffer = ByteBuffer.allocateDirect(mesh.colors.size * 4).run {
    order(ByteOrder.nativeOrder())
    asFloatBuffer().apply {
        put(mesh.colors)
        position(0)
    }
}

val indexBuffer = ByteBuffer.allocateDirect(mesh.indices.size * 2).run {
    order(ByteOrder.nativeOrder())
    asShortBuffer().apply {
        put(mesh.indices)
        position(0)
    }
}
~~~

Then bind attributes and issue:

~~~kotlin
GLES20.glDrawElements(
    GLES20.GL_TRIANGLES,
    mesh.indexCount,
    GLES20.GL_UNSIGNED_SHORT,
    indexBuffer
)
~~~

The NIO buffers and their associated GL resources should be created, uploaded or consumed from the GL rendering thread. The pure data arrays may be calculated on a worker thread, then handed to the renderer for safe upload.\n\n![Pipeline from sphere angle sampling and connector rings to OpenGL buffers and triangles](assets/sphere-geometry/mesh-pipeline.svg)

---

# 16. Tests and expected results

The companion [SphereConnectorMeshTest.kt](reference-implementation/SphereConnectorMeshTest.kt) checks:

1. expected vertex, triangle and index counts for a 30 × 30 sphere;
2. every sampled vertex lies on the requested radius;
3. the first and final longitude samples duplicate the seam position;
4. the latitude gradient reaches the selected endpoint colors;
5. upper/lower sphere patches leave matching connector boundaries;
6. the connector creates two triangles per ring cell;
7. all index values point to valid vertex records.

For a full 30 × 30 sphere:

| Test quantity | Expected |
|---|---:|
| Vertices | 961 |
| Position floats | 2,883 |
| Color floats | 3,844 |
| Grid cells | 900 |
| Triangles | 1,800 |
| Index values | 5,400 |
| Unsigned-short index bytes | 10,800 |

For the six-ring bridge with 30 longitude subdivisions:

| Test quantity | Expected |
|---|---:|
| Connector vertices | 186 |
| Connector cells | 150 |
| Connector triangles | 300 |
| Connector index values | 900 |

These are topology/mathematics checks. They do not replace a full Android emulator test, GL shader validation, or a visual check of winding, depth and seams.

---

# 17. Recommended implementation sequence

## Phase A — Generate one sphere

1. Define radius, latitude subdivisions and longitude subdivisions.
2. Generate theta and phi from row and column.
3. Calculate X, Y and Z using the derived equations.
4. Store the positions as XYZ triples.
5. Generate a red-to-yellow RGBA gradient.
6. Create a direct FloatBuffer for positions and another for colors.
7. Generate two triangles per grid cell.
8. Validate counts and index ranges.
9. Draw the mesh first as a wireframe, then as solid triangles.
10. Rotate it around X and Y so that the 3D curvature is visible.

**Checkpoint:** a complete sphere appears, with no missing bands, invalid indices or obvious seam cracks.

## Phase B — Duplicate and translate the spheres

1. Generate the upper sphere with centerY = +3.
2. Generate the lower sphere with centerY = −3.
3. Give the upper and lower spheres distinct gradients.
4. Draw both with the same shader program.
5. Check the gap and relative scale.

**Checkpoint:** two distinct spheres appear at the intended positions and do not overlap unexpectedly.

## Phase C — Extract the connector boundaries

1. Calculate the upper sphere's selected latitude row.
2. Calculate the lower sphere's selected latitude row.
3. Confirm their world-space Y values.
4. Confirm the two ring radii.
5. Reuse the exact longitude angle samples.
6. Leave the selected sphere caps out of the sphere patches.

**Checkpoint:** the sphere boundaries are circular and the connector endpoints can match them exactly.

## Phase D — Generate the connector surface

1. Define a list of profile rings.
2. Generate one circular set of points per ring.
3. Connect adjacent rings with two triangles per quad.
4. Interpolate the connector color along the profile.
5. Validate ring seam closure and index bounds.
6. Draw the bridge between the sphere patches.

**Checkpoint:** the object has no visible cracks at the two attachments and the bridge has the intended waist/profile.

## Phase E — Final rendering checks

1. Enable depth testing and clear the depth buffer every frame.
2. Verify an EGL depth buffer is actually available.
3. Check shader compile and program link status.
4. Check GL errors after buffer binding and draw calls.
5. Inspect the mesh with face culling disabled first.
6. Verify winding, then enable culling if desired.
7. Move renderer state changes onto the GL thread.
8. Test the object at multiple rotations and scales.

**Checkpoint:** all three meshes render together without z-fighting, gaps or thread-related buffer races.

---

# 18. Exercises

### Exercise 1 — Derive the sphere coordinates

Starting from the radius vector and the two angles, derive X, Y and Z. Then prove that the generated point satisfies the sphere equation.

### Exercise 2 — Change resolution

Generate a sphere with 12 latitude and 24 longitude divisions. Calculate its vertex count, triangle count, index count and FloatBuffer byte requirements before running the code.

### Exercise 3 — Fix the index loop

Explain why vertex-generation loops use \`<=\` while cell-generation loops use \`<\`. Give an example of an out-of-range index produced by an inclusive cell loop.

### Exercise 4 — Remove pole degeneracy

Design an optimized top cap using one north-pole vertex and a triangle fan. Repeat for the south pole. Compare its vertex/index count with the regular grid.

### Exercise 5 — Build the second sphere

Generate the same radius-2 sphere at centerY = −3. Confirm which rows produce the connector attachment ring.

### Exercise 6 — Change the connector profile

Make a narrow neck, a broad neck and a straight tube by changing only the ConnectorRing radius values. Keep the ring count and longitude sample count constant.

### Exercise 7 — Check the seam

Compare the first and last longitude vertices for each ring. Explain why a repeated seam record is useful even though the geometric point is duplicated.

### Exercise 8 — Audit the uploaded Java HalfCone

Find the difference between allocated capacity and the number of generated records. Calculate the expected populated vertex count for five-degree resolution and propose a safe fix.

### Exercise 9 — Compare triangle primitives

Explain why the Kotlin HalfCone uses GL_TRIANGLE_STRIP while the sphere reference uses GL_TRIANGLES with an index buffer. Discuss how the triangle ordering differs.

### Exercise 10 — Add lighting

Generate normals for the sphere and implement ambient plus diffuse lighting in the vertex or fragment shader. Compare the appearance with the original vertex-color-only sphere.

---

# 19. Key engineering ideas to retain

- A sphere is a parametric surface sampled in two angular dimensions.
- Theta moves from the north pole to the south pole; phi sweeps around the Y axis.
- The spherical coordinate convention used here is:
  \(x=r\cos(\phi)\sin(\theta)\),
  \(y=r\cos(\theta)\),
  \(z=r\sin(\phi)\sin(\theta)\).
- Inclusive loops create all sample rows and columns; exclusive loops create only valid cells between samples.
- Every sphere grid cell becomes two triangles and six index values.
- A duplicated longitude seam simplifies rectangular-grid indexing.
- The uniform grid repeats pole positions, creating degenerate triangles that can be optimized later.
- Vertex colors are parallel attributes; the rasterizer interpolates them over triangles.
- Translating the sphere centre changes its world position without changing the angular sampling.
- A selected latitude row is a circular ring that can serve as a connector attachment boundary.
- A ring profile defines an arbitrary connector surface by changing radius and Y from one ring to the next.
- The connector must reuse the exact attachment ring samples to avoid cracks.
- The Java and Kotlin HalfCone archives are separate circular-band examples, not sphere generators.
- Buffer type, index type and GL draw enum must agree.
- Geometry tests should validate both mathematical positions and mesh topology before GPU rendering.

## Related modules

- [06 — OpenGL ES 2D Shapes](../06-opengl-es-2d-shapes/README.md)
- [07 — 3D Pyramids, Per-Vertex Color, Indexed Cubes and Rotation](../07-opengl-es-3d-pyramid-indexed-cube-rotation/README.md)
- [08 — Advanced 3D Characters and Bézier Surfaces](../08-opengl-es-advanced-3d-characters-bezier-surfaces/README.md)
- [04 — 3D Camera Projections](../04-3d-camera-projections/README.md)
- [05 — 3D Dancing Robot and Quaternion Animation](../05-3d-dancing-robot-quaternion-simulation/README.md)
