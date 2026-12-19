# Code examples — texture mapping, image loading and pinch zoom

These examples isolate reusable parts of the Course 3, Module 2 pipeline. Android-dependent classes need an Android project and GLES context; pure-Java math/state classes can be tested without a device.

## TextureCoordinates.java

Generates packed UV arrays for:

- a latitude/longitude sphere, with both seam endpoints present;
- a connector mesh divided into horizontal texture bands;
- optional V-axis inversion for checking the image/mesh orientation convention.

The generated order is row-major: vertical segment first, then longitude column. It must match the exact vertex order in the mesh generator. The test suite verifies the endpoints, seam U values, V inversion and connector section bands.

## TextureBitmapDecoder.java

Decodes an Android content URI using a bounds-first strategy. It checks the source dimensions, calculates an inSampleSize and decodes ARGB_8888 pixels while preserving alpha.

Call it on a worker thread. The decoder performs no GLES calls. The caller chooses maxDimension using the device's queried GL_MAX_TEXTURE_SIZE and the application's memory budget.

The implementation uses ContentResolver.openInputStream rather than assuming that a content URI is a raw filesystem path.

## TextureUploader.java

Uploads an already decoded Bitmap into a GL_TEXTURE_2D texture object. It configures:

- GL_LINEAR minification;
- GL_LINEAR magnification;
- GL_CLAMP_TO_EDGE for both axes.

The upload and deletion methods must execute on a thread where the intended EGL context is current, normally GLSurfaceView's GL thread. The caller retains ownership of the Bitmap and should recycle it after the upload has completed.

This uncomplicated configuration is suitable for OpenGL ES 2.0 NPOT textures. Mipmap generation is intentionally not included; if you introduce mipmaps, validate dimensions/capabilities, call glGenerateMipmap and select a matching minification filter.

## PinchZoomState.java

Maintains a bounded multiplicative zoom value. A factor greater than one zooms in; a factor below one zooms out. The renderer can use it to scale the model or convert it into camera distance.

In an Android view, feed ScaleGestureDetector.getScaleFactor() to this state through GLSurfaceView.queueEvent, then request a frame. Do not mutate GL-owned renderer state directly from the UI callback.

## Tests

- TextureCoordinatesTest.java checks vertex count, UV endpoints, seam endpoints, V inversion and equal connector bands.
- PinchZoomStateTest.java checks zoom in/out, bounds, invalid factors and reset behaviour.

These JUnit tests do not validate bitmap providers, Android lifecycle, EGL context management, GLES texture upload, shader compilation/linking, GPU rendering or visual image orientation.

## Shader reference

The textured-phong.vert/.frag pair passes UVs to the fragment shader, optionally samples a 2D texture, multiplies the textured base colour by ambient/diffuse illumination, adds a separate Phong specular term, and preserves base alpha for a later blend pass.

The renderer still needs to bind a texture object to a texture unit and assign that unit number to uTextureSampler. The sampler value is not a texture object ID.


## TextureUnitBinding.java

Binds a texture object to a selected texture unit and points a sampler uniform to the matching integer unit index. This makes the difference between a texture object ID, a unit enum such as GL_TEXTURE1 and a sampler integer explicit. It validates the unit against GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS.

Call it on the GL thread after the shader program is active. For the lecture's sample, bind the world, sun and connector textures to units 0, 1 and 2 before their respective draw calls, and set the corresponding sampler uniform.

## TransparencyRenderPass.java

Provides straight-alpha state helpers for opaque and transparent passes. The caller must still draw opaque objects first and sort transparent objects approximately back-to-front. The helper keeps depth testing enabled, disables depth writes during the transparent pass and restores depth writes afterwards.

It does not solve intersecting transparent geometry or perform object sorting. It also assumes straight-alpha texture data; premultiplied-alpha assets require matching blend factors.
