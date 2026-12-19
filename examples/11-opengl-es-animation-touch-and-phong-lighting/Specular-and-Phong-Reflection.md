# Specular Reflection and the Complete Phong Illumination Model

This companion lesson continues Module 11 after ambient and diffuse reflection. It explains the lecture material on shiny surfaces, the specular coefficient, reflection/view vectors, the shininess exponent, attenuation, and the combined multi-light Phong model.

**Visual guides:** [Specular highlight and shininess](assets/animation-lighting/specular-highlight-shininess.svg) · [Multi-light Phong accumulation](assets/animation-lighting/multi-light-phong-sum.svg) · [Ambient/diffuse/specular overview](assets/animation-lighting/phong-lighting-model.svg).

A surface point can receive three conceptually different contributions:

1. **Ambient:** a simple approximation of background/environment illumination.
2. **Diffuse:** broad matte response controlled by the angle between the normal and incoming light.
3. **Specular:** a view-dependent highlight concentrated around the ideal reflected-light direction.

The model is empirical, but it is foundational because it maps geometry, material parameters, light properties and camera position into a real-time shading equation.

---

## 1. Why a shiny surface needs a specular term

Diffuse reflection alone makes a sphere look matte. Its brightness changes with the surface normal and light direction, but it does not produce a concentrated highlight that follows the viewer.

A shiny surface reflects a strong portion of incoming light into a relatively narrow set of viewing directions. When the camera lies close to the ideal reflection direction, the surface appears bright. When the camera moves away from that direction, the highlight weakens.

Examples:

- Chalk, unpolished wood and matte paint: broad diffuse response, relatively weak specular response.
- Polished plastic, varnished wood and glazed ceramic: visible specular highlight.
- Polished metal: strong, often coloured specular response. A simple classic Phong model can approximate the appearance, but it does not reproduce the wavelength-dependent conductor reflectance of a physically based metal material.

A highlight is not a second painted colour on the object. It is a lighting contribution that depends on the light, surface normal and viewer position.

## 2. The four vectors at a surface point

At a point P on a surface, define four directions:

- N: unit surface normal pointing outward from the surface.
- L: unit direction from the surface point toward the light.
- R: unit direction of ideal mirror reflection of the incoming light about N.
- V: unit direction from the surface point toward the viewer/camera.

All four vectors must be expressed in the same coordinate space. The reference shader uses eye/view space.

### 2.1 Direction conventions

The course diagram names the light vector l as the direction from the surface toward the light. That is the convention used in this lesson.

The GLSL reflect(I, N) function expects I to be the incident ray direction pointing toward the surface. Therefore, if L points from the surface toward the light, the incident ray is -L:

~~~glsl
vec3 R = reflect(-L, N);
~~~

This sign is important. reflect(L, N) would reflect the opposite direction and generally place the highlight incorrectly.

### 2.2 The reflection law

The ideal reflection direction is symmetric around the normal. The angle made by the incoming ray with the normal equals the angle made by the reflected ray with the normal.

For a unit normal N and incident direction I:

\[
R=I-2(I\cdot N)N
\]

Since I = -L:

\[
R=-L+2(L\cdot N)N
\]

In GLSL, use the built-in function rather than manually reproducing the equation:

~~~glsl
vec3 reflectionDirection = reflect(-lightDirection, transformedNormal);
~~~

The normal and incident direction should be normalised before calling reflect. The result then has unit length, subject to floating-point precision.

## 3. The angle between reflection and view directions

Let phi be the angle between R and V.

For unit vectors:

\[
R\cdot V=\cos(\phi)
\]

The strongest specular highlight occurs when the viewer looks along the ideal reflected direction:

\[
\phi=0^\circ,\quad R\cdot V=1
\]

As the viewer moves away from that direction, the dot product decreases. It can also become negative when the angle exceeds 90 degrees. A negative value must not create a negative highlight, so clamp it to zero:

\[
s=\max(R\cdot V,0)
\]

This scalar s is the alignment between the reflected ray and the view ray.

## 4. Specular reflection coefficient ks

The lecture constrains the specular reflection coefficient to:

\[
0\le k_s\le 1
\]

It determines how strongly the material responds to the specular component.

- ks = 0: no specular highlight.
- A small ks: weak highlight.
- A larger ks: stronger highlight.

In a colour renderer, ks is often represented by an RGB vector rather than one scalar. This permits a coloured highlight. The lecture sets the specular light colour to white:

~~~java
specularcolor[0] = 1f;
specularcolor[1] = 1f;
specularcolor[2] = 1f;
specularcolor[3] = 1f;
~~~

A white specular-light colour means that the light can contribute equally to all RGB channels. The final result still depends on the material specular coefficient and the light intensity.

Do not confuse the following quantities:

| Symbol | Meaning |
|---|---|
| ks | Material's specular reflection coefficient |
| Ls | Specular component/intensity/colour of the light |
| R | Ideal reflected-light direction |
| V | Direction toward the viewer |
| phi | Angle between R and V |
| alpha | Material shininess exponent |

ks controls the amplitude of the highlight. alpha controls its angular concentration. They are independent controls.

## 5. From cosine falloff to the Phong shininess exponent

The lecture first introduces a simple cosine relationship:

\[
I_s=k_sL_s\cos(\phi)
\]

A single cosine creates a broad highlight. To represent materials with different degrees of glossiness, Phong raises the cosine term to a shininess exponent alpha:

\[
I_s=k_sL_s\cos^\alpha(\phi)
\]

Using the unit-vector dot product:

\[
\boxed{I_s=k_sL_s\max(R\cdot V,0)^\alpha}
\]

The clamp is applied before exponentiation. This ensures a back-facing reflected direction cannot produce a negative specular term.

### 5.1 What does alpha do?

The exponent alpha controls highlight width:

- Low alpha: the highlight spreads over a large angular region; it appears broad and soft.
- High alpha: the highlight is concentrated near R = V; it appears narrow and sharp.

The course screenshots illustrate values such as 20, 40 and 60. The uploaded Sphere.java archive sets:

~~~java
static float MaterialShininess = 10f;
~~~

That is the archive's example value, not a universal constant.

For example, if the reflected/view alignment is 0.8:

| Shininess alpha | 0.8 raised to alpha | Interpretation |
|---:|---:|---|
| 2 | 0.6400 | broad response |
| 8 | 0.1678 | reduced off-axis intensity |
| 20 | 0.0115 | narrow highlight |
| 40 | 0.000133 | very narrow highlight |
| 60 | 0.0000015 | extremely concentrated highlight |

At perfect alignment, R dot V = 1, so 1 raised to any alpha remains 1. Increasing alpha mainly suppresses values away from the centre of the highlight; it does not increase the peak by itself.

### 5.2 A numerical interpretation of highlight width

For a half-intensity highlight, solve:

\[
\cos^\alpha(\phi_{1/2})=0.5
\]

Thus:

\[
\phi_{1/2}=\cos^{-1}(0.5^{1/\alpha})
\]

As alpha rises, the half-intensity angle becomes smaller. This gives a precise explanation for why the highlight narrows.

## 6. Specular lighting with distance attenuation

A point light has a finite position. Its contribution fades as the surface point moves away from it.

The course uses polynomial attenuation:

\[
A(q)=\frac{1}{a+bq+cq^2}
\]

where q is the distance from the light to the surface point; a is the constant coefficient; b is the linear coefficient; and c is the quadratic coefficient.

The attenuated specular contribution is:

\[
\boxed{
I_s=A(q)k_sL_s\max(R\cdot V,0)^\alpha
}
\]

The same distance attenuation used by the diffuse point-light term is applied to the specular point-light term.

The denominator should stay positive. In production shader code, protect it from zero and near-zero values:

~~~glsl
float denominator =
    a + b * distanceToLight + c * distanceToLight * distanceToLight;

float attenuation = 1.0 / max(denominator, 0.0001);
~~~

For a directional light, there is no finite point-light distance in this model, so the point-light attenuation expression is not applied.

## 7. A critical visibility condition: light must illuminate the front side

The specular alignment alone is not sufficient. A reflected vector can mathematically line up with the viewer even when the light is behind the surface.

The diffuse facing term is N dot L. Direct illumination is meaningful only when:

\[
N\cdot L>0
\]

Therefore, use the same front-facing condition for diffuse and specular point-light terms:

~~~glsl
float nDotL = max(dot(N, L), 0.0);

if (nDotL > 0.0) {
    // Evaluate direct diffuse and specular terms.
}
~~~

This avoids highlights appearing on the unlit/back side of a surface.

## 8. The lecture's Java-to-shader data flow

The screenshots introduce these specular shader variables:

~~~glsl
uniform vec4 uSpecularColor;
varying vec4 vSpecularColor;
varying float vSpecularLightWeighting;
uniform vec3 uSpecularLightLocation;
uniform float uMaterialShininess;
~~~

Their responsibilities are:

| Variable | Shader role |
|---|---|
| uSpecularColor | Uniform containing the specular light colour |
| vSpecularColor | Colour passed from vertex shader to fragment shader |
| vSpecularLightWeighting | Scalar specular intensity passed/interpolated to the fragment shader |
| uSpecularLightLocation | Point-light position used for specular direction/distance |
| uMaterialShininess | Exponent that controls highlight width |

### 8.1 Vertex shader calculation shown in the lecture

The lecture computes the view direction:

~~~glsl
vec3 viewDirection = normalize(-mvPosition.xyz);
~~~

This assumes the camera is at the origin of eye/view space. If the camera is elsewhere, use the vector from the eye-space surface point to the eye-space camera position.

It then computes the light direction:

~~~glsl
vec3 specularLightDirection =
    normalize(uSpecularLightLocation - mvPosition.xyz);
~~~

Then the ideal reflected direction:

~~~glsl
vec3 reflectionDirection =
    reflect(-specularLightDirection, transformedNormal);
~~~

Finally, the specular weight:

~~~glsl
vSpecularLightWeighting =
    attenuation *
    pow(
        max(dot(reflectionDirection, viewDirection), 0.0),
        uMaterialShininess
    );
~~~

A robust implementation also checks dot(transformedNormal, specularLightDirection) > 0.0 before accepting the specular result.

### 8.2 Fragment shader combination

The screenshot shows the specular contribution being multiplied by its colour:

~~~glsl
vec4 specularColor =
    vSpecularLightWeighting * vSpecularColor;
~~~

It is then added to the other lighting components:

~~~glsl
gl_FragColor =
    vColor * vAmbientColor
    + diffuseColor
    + specularColor;
~~~

This is the essential idea: the shader produces separate ambient, diffuse and specular terms, then adds the terms to obtain the surface colour.

### 8.3 Application-side uniform handles

The lecture adds handles:

~~~java
private int specularColorHandle;
private int specularLightLocationHandle;
private int materialShininessHandle;
~~~

The locations are queried after the shader program has linked:

~~~java
specularColorHandle =
    GLES32.glGetUniformLocation(mProgram, "uSpecularColor");

specularLightLocationHandle =
    GLES32.glGetUniformLocation(mProgram, "uSpecularLightLocation");

materialShininessHandle =
    GLES32.glGetUniformLocation(mProgram, "uMaterialShininess");
~~~

The material/light values are stored in arrays or scalar fields and uploaded before drawing:

~~~java
GLES32.glUniform4fv(specularColorHandle, 1, specularcolor, 0);
GLES32.glUniform3fv(specularLightLocationHandle, 1, specularlightlocation, 0);
GLES32.glUniform1f(materialShininessHandle, MaterialShininess);
~~~

glGetUniformLocation returns a program-specific location. Query it after linking and use it with the same linked program. If the shader does not use a uniform, a driver may optimise it away and return -1.

### 8.4 Difference between lecture screenshot and uploaded ZIP

The lecture screenshot shows a distinct uSpecularLightLocation uniform and matching handle. In the uploaded PhongReflection ZIP's Sphere.java, the source uses uLightSourceLocation for the point-light position and uses that same light direction for both diffuse and specular calculations.

These are compatible design choices when diffuse and specular components come from the same point light. The separate uniform is only necessary when the specular source is intentionally positioned independently. This module does not silently rewrite the archived source; the original snapshot remains intact and the reference implementation makes the shared-light assumption explicit.

---

## 9. Combining ambient, diffuse and specular: the Phong reflection model

The screenshots name the light components:

- La: ambient component of the light;
- Ld: diffuse component of the light;
- Ls: specular component of the light.

The corresponding material coefficients are ka, kd and ks for ambient, diffuse and specular reflection respectively. The lecture presents the conventional normalised coefficient range as 0 ≤ ka,kd,ks ≤ 1 (per RGB channel when coefficients are colours). These coefficients control the material response; they are not the same quantities as the light-source colours La, Ld and Ls. The shininess exponent alpha is a separate positive parameter and is not restricted to this interval.

The ambient intensity is:

\[
I_a=k_aL_a
\]

The diffuse contribution from one point light m is:

\[
I_{d,m}=A(q_m)k_dL_{d,m}\max(N\cdot L_m,0)
\]

The specular contribution from one point light m is:

\[
I_{s,m}=A(q_m)k_sL_{s,m}\max(R_m\cdot V,0)^\alpha
\]

The total classic Phong illumination for one ambient environment and M point lights is:

\[
\boxed{
I=
k_aL_a+
\sum_{m=1}^{M}
A(q_m)
\left[
k_dL_{d,m}\max(N\cdot L_m,0)
+
k_sL_{s,m}\max(R_m\cdot V,0)^\alpha
\right]
}
\]

where:

\[
A(q_m)=\frac{1}{a+bq_m+cq_m^2}
\]

This matches the lecture's summation structure: each point light contributes its own attenuated diffuse and specular terms, and ambient illumination is added as a separate base term.

### 9.1 Why do we use a summation?

If a scene contains multiple point lights, each one has its own position, direction at the shaded point, distance, diffuse colour, specular colour and potentially attenuation coefficients.

The final direct illumination is the sum of the contributions. One light may strongly illuminate one side of the object, while a second light creates a highlight elsewhere.

The shader should iterate over the active lights and accumulate their terms. It should not average the light directions and treat them as if there were one light.

### 9.2 Ambient term: once or per-light?

The lecture's displayed formula places ka La outside the sum. This means ambient is one scene/environment contribution, not re-added once for every point light.

Some older teaching formulations assign an ambient component to each light and sum it. That is a different convention and can make the scene brighter as lights are added. The implementation here follows the screenshot's model: global ambient once, then direct diffuse/specular contributions summed over point lights.

### 9.3 RGB is component-wise

The equations are often written using scalar symbols for clarity. In code, colours and material coefficients are RGB vectors.

\[
C_{ambient}=K_a\odot L_a
\]

\[
C_{diffuse}=K_d\odot C_{material}\odot L_d
\]

\[
C_{specular}=K_s\odot L_s
\]

The shader adds these RGB vectors. Alpha is handled separately and commonly comes from the material colour or opacity.

## 10. Multi-light GLSL ES reference

The multi-light Phong shader in shader-reference/ is a corrected per-fragment teaching implementation with a fixed maximum of four point lights.

A fixed maximum makes the loop statically bounded for GLSL ES 1.00 / OpenGL ES 2.0 drivers. To disable an unused light, set its diffuse and specular colour vectors to zero.

The shader computes:
1. ambient once;
2. a separate point-to-light vector for every light;
3. distance and polynomial attenuation per light;
4. Lambert diffuse per light;
5. Phong specular per light;
6. the sum of all direct contributions;
7. the final RGB value.

The fragment shader receives an eye-space surface position and normal from the vertex shader. Light positions are uploaded in eye space too.

For ES 2.0, arrays of vec3 uniforms can be uploaded using a packed Java float array and glUniform3fv(location, count, values, offset), provided the array contains 3 * count contiguous values.

Example lookup/upload pattern:

~~~java
int lightPositionHandle =
    GLES20.glGetUniformLocation(program, "uLightPositionsEye[0]");

GLES20.glUniform3fv(
    lightPositionHandle,
    MAX_POINT_LIGHTS,
    packedEyeSpacePositions,
    0
);
~~~

The same approach applies to diffuse colours, specular colours and attenuation vectors. The packed arrays must match the order and length expected by the shader.

The full shader, uniform layout and code comments are provided in the companion shader folder.

## 11. Classic Phong is not physically based rendering

The classic Phong model is a local empirical illumination model. It is effective for learning and simple real-time rendering, but has known limits:

- ambient light is a constant approximation, not a simulation of indirect bounce light;
- specular response is an empirical lobe controlled by ks and alpha;
- the model does not enforce energy conservation between diffuse and specular reflection;
- metallic materials do not receive a physically accurate wavelength-dependent Fresnel response;
- it does not inherently produce shadows, reflections of the environment or inter-object light transport;
- it assumes a simplified local surface response.

Modern physically based rendering commonly uses microfacet BRDFs, Fresnel terms, geometric masking/shadowing, roughness and metallic parameters. Those are later concepts. Understanding classic Phong first makes the roles of normals, view vectors, light vectors and highlights much easier to reason about.

## 12. Engineering mistakes to avoid

1. **Using R dot V without clamping.** Negative alignment can produce invalid results for fractional or non-integer exponents. Use max(dot(R,V),0).
2. **Using reflect(L,N) when L points toward the light.** GLSL reflect expects the incident direction. Use reflect(-L,N).
3. **Forgetting to normalise vectors.** Dot products only equal cosines when both vectors are unit length.
4. **Computing specular highlights on a back-facing point.** Gate direct specular by N dot L > 0.
5. **Mixing coordinate spaces.** Surface position, normal, light position and view vector must all be in one space.
6. **Transforming normals with MVP.** Projection does not belong in lighting math. Use a normal matrix, the inverse-transpose of the model-view linear transform.
7. **Adding ambient once per point light when the intended formula has global ambient.** Follow one consistent model.
8. **Confusing material coefficient with light colour.** ks is a material response; Ls is the light's specular colour/intensity.
9. **Confusing highlight amplitude and width.** ks changes amplitude; alpha changes concentration.
10. **Assuming high shininess alone makes an object physically metallic.** It only narrows the classic Phong highlight.
11. **Allowing zero attenuation denominator.** Clamp to a small positive epsilon and validate coefficient inputs.
12. **Assuming a separate specular-light position exists in the uploaded archive.** The lecture screenshot shows one; the archived Sphere.java reuses the shared point-light position.

## 13. Suggested implementation experiments

1. Set ks = 0. Confirm the specular highlight disappears while ambient and diffuse remain.
2. Set kd = 0, keep ks > 0, and rotate the camera. Observe the view-dependent highlight.
3. Compare alpha = 2, 10, 20, 40, 60 and 100 with the same material and light.
4. Increase ks while holding alpha constant. The highlight becomes stronger without changing its ideal width.
5. Move the light while keeping the camera fixed. The reflection direction changes and the highlight moves.
6. Move the camera while keeping the light fixed. The highlight changes because V changes.
7. Move the point light farther away. Both diffuse and specular contributions should fade by attenuation.
8. Put the light behind the surface. Both direct diffuse and direct specular should become zero.
9. Add a second light with a different colour and verify that its contribution is accumulated rather than averaged.
10. Add a third and fourth light, then disable unused array entries by setting their direct-light colours to zero.
11. Increase alpha while lowering ks to separate highlight concentration from highlight amplitude.
12. Compare vertex-lighting (Gouraud-style) and per-fragment Phong shading on a coarse sphere. Per-fragment shading should preserve tighter highlights that may be missed at vertices.

## 14. Final mental model

- **Ambient** gives a simple base illumination independent of local light direction.
- **Diffuse** depends on how directly a surface faces the light.
- **Specular** depends on whether the viewer lies close to the ideal reflected-light direction.
- **ks** controls highlight strength.
- **alpha** controls highlight width/concentration.
- **Attenuation** reduces each point light's direct diffuse and specular contribution with distance.
- **Multiple lights** are accumulated by summing each light's direct contribution.
- **The Phong reflection model** combines ambient + accumulated diffuse + accumulated specular.

The complete chain is:

\[
\text{Geometry}\rightarrow(N,P)\rightarrow(L_m,q_m,R_m,V)
\rightarrow(A(q_m),D_m,S_m)\rightarrow\sum_m(D_m+S_m)+A
\rightarrow\text{fragment colour}
\]

Once this sequence is clear, the shader code reads as a direct implementation of the equations rather than a collection of unexplained GLSL functions.
