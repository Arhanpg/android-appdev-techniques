# Shader reference — point light and per-fragment Phong

These are **corrected teaching references**, not verbatim shader strings from the uploaded ZIPs. They use a consistent eye-space coordinate system and are written in GLSL ES 1.00 syntax, which is suitable for an OpenGL ES 2.0 shader pipeline.

## Files

- point-light-distance-only.vert / .frag: first conceptual step from the lecture. It demonstrates inverse-square distance falloff without surface orientation.
- phong-per-fragment.vert / .frag: a complete point-light shader with attenuation, Lambert diffuse, ambient illumination and Phong specular reflection calculated per fragment.

## Required transform uniforms

- uModelViewMatrix = V × M
- uMVPMatrix = P × V × M
- uNormalMatrix = inverse-transpose(mat3(V × M))
- uLightPositionEye = point light position transformed into eye space

The position and light position are both in eye space. The normal is transformed into eye space using the inverse-transpose normal matrix. The projection matrix is only used to generate gl_Position.

## Why this differs from the uploaded Sphere.java

The uploaded shader multiplies both the position and normal by uMVPMatrix. This reference keeps the projection matrix out of lighting calculations and treats normals as covectors under general linear transforms.

For the normal matrix, construct a 3×3 matrix from the model-view matrix's upper-left linear part A, then calculate transpose(inverse(A)). Android's Matrix utility does not provide a direct 3×3 inverse-transpose convenience function, so use a tested matrix helper or calculate it on the CPU. For rigid rotation with uniform scale, normalising the rotated normal may be sufficient; for non-uniform scale, inverse-transpose is required.

## Specular and multi-light continuation

- multi-light-phong.vert / .frag — corrected per-fragment classic Phong model with a global ambient term and two independently configured point lights.
- The specular contribution uses R = reflect(−L,N) and max(dot(R,V),0)^alpha.
- Each light contributes its own distance-attenuated diffuse and specular values.
- Ambient illumination is accumulated once outside the point-light loop, matching the supplied lecture's equation.

### Why the reference fixes two lights

OpenGL ES 2.0 guarantees a relatively small minimum fragment uniform budget. Each point light consumes several vec3 uniform array entries, in addition to the material and ambient uniforms. The example therefore uses MAX_POINT_LIGHTS = 2 to remain conservative. Increase that limit only after querying GL_MAX_FRAGMENT_UNIFORM_VECTORS and confirming the program links on the target device.

Unused slots are disabled by setting their diffuse and specular colours to zero. The attenuation coefficients for a disabled slot remain a safe non-zero denominator.

### Java uniform packing

MultiLightUniformData.java packs each light's eye-space position, diffuse colour, specular colour and attenuation coefficients into contiguous float arrays. Upload a vec3 array with glUniform3fv using the location of the first element, for example:

~~~java
int location = GLES20.glGetUniformLocation(program, "uLightPositionsEye[0]");
GLES20.glUniform3fv(
    location,
    MultiLightUniformData.MAX_POINT_LIGHTS,
    packed.positionsEye,
    0
);
~~~

Repeat for uLightDiffuseColors, uLightSpecularColors and uLightAttenuation. Keep the exact same light ordering in all four arrays.

## Shader pipeline

1. Bind position, normal and colour attributes.
2. Upload model-view, MVP and normal matrices.
3. Upload the point light position in eye space.
4. Upload ambient, diffuse and specular colours.
5. Upload attenuation coefficients (a,b,c) and shininess.
6. Draw the mesh.
7. Vertex shader exports eye-space position, normal and material colour.
8. Fragment shader calculates the light vector, distance, attenuation, diffuse and specular contributions.

The shader is deliberately small enough to study. It does not implement gamma-correct lighting, physically based materials, shadow maps, environment maps or tone mapping.
