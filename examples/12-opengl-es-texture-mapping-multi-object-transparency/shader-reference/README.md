# Textured Phong shader reference

This GLSL ES 1.00 pair is an educational extension of the Phong shader from Module 11.

## Vertex shader

- receives position, normal and UV attributes;
- transforms position into eye space;
- transforms normals with the inverse-transpose normal matrix;
- forwards the UV pair to the fragment shader.

## Fragment shader

- chooses sampled texture colour or a uniform solid material colour;
- computes the point-light direction and polynomial attenuation;
- computes Lambert diffuse and Phong specular response;
- multiplies ambient/diffuse lighting by the textured base colour;
- adds specular as a separate highlight;
- preserves base alpha so the renderer can use alpha blending.

## Required application state

Bind the desired texture to a texture unit and set the sampler to that unit:

~~~java
GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, worldTextureId);
GLES20.glUniform1i(textureSamplerHandle, 0);
~~~

Set uUseTexture to true for textured geometry and false for a solid-colour material. Update the UV attribute pointer for the mesh being drawn.

This reference uses one point light and one texture sampler. To draw separate objects with separate textures, bind the matching texture and sampler for each draw. To sample multiple images simultaneously in one draw, declare additional sampler uniforms and assign them to distinct units.

The shader is a teaching sample, not a complete physically based renderer. Confirm shader compile/link status and test on target devices.
