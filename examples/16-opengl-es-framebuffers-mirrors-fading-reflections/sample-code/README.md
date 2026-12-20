# GLES20 framebuffer and reflection sample

This sample provides the reusable pieces for the render-to-texture workflow explained in Module 16.

## Files

- FramebufferTarget.kt — allocates an RGBA colour texture, a depth16 renderbuffer and an FBO; attaches both and checks completeness.
- FramebufferTextureQuad.kt — displays a captured texture on a quad; supports vertical UV flipping, brightness, the lecture's exponential fade and optional near-black colour key.
- FramebufferEffectsPipeline.kt — coordinates resize, begin/end capture and display of the captured texture.
- ReflectionFadeMath.kt — CPU equivalent of the shader fade equation.
- ReflectionFadeMathTest.kt — unit tests for the fade curve and input validation.

## Integration steps

1. Copy these files into an Android application module and adjust package names.
2. Create the GLSurfaceView with setEGLContextClientVersion(2).
3. Construct FramebufferEffectsPipeline from the renderer, but do not create GL resources on the Activity/UI thread.
4. In Renderer.onSurfaceCreated(), call initializeGlResources().
5. In Renderer.onSurfaceChanged(), call resize(width, height, scale) after validating the viewport dimensions.
6. In Renderer.onDrawFrame(), call beginCapture().
7. Draw the scene using the reflection camera/model matrices while the off-screen target is bound.
8. Call endCapture() before sampling the target texture.
9. Bind framebuffer zero and draw the ordinary scene as usual.
10. Build a model/view/projection matrix for the reflection plane and call drawCapture() with flipVertically=true.
11. Release the pipeline from the GL thread when the renderer is permanently disposed.

## Render sequence example

~~~kotlin
// Renderer.onSurfaceCreated()
effects.initializeGlResources()

// Renderer.onSurfaceChanged(width, height)
effects.resize(width, height, scale = 0.5f)

// Renderer.onDrawFrame()
effects.beginCapture(
    clearRed = 0f,
    clearGreen = 0f,
    clearBlue = 0f,
    clearAlpha = 0f
)

// The application supplies the actual scene draw function and matrices.
// The FBO is currently bound, so these draw calls go off-screen.
drawScene(reflectionMvpMatrix, reflectionModelViewMatrix)

effects.endCapture()

// The ordinary scene is drawn to the default framebuffer here.
drawScene(screenMvpMatrix, screenModelViewMatrix)

// Draw the flipped, dimmed capture on the plane under the object.
effects.drawCapture(
    mvpMatrix = reflectionPlaneMvp,
    flipVertically = true,
    brightness = 0.8f,
    fadeEnabled = true,
    fadeOffset = 0.3f,
    discardNearBlack = false,
    enableBlending = true
)
~~~

reflectionMvpMatrix and reflectionPlaneMvp must be calculated by your scene renderer. The sample does not guess where the mirror plane is; it accepts the transform so the effect can be placed in any scene.

## Thread and context requirements

- Create, resize, use and delete the FBO and display shader on the GLSurfaceView GL thread.
- Do not call GLES functions from Activity lifecycle callbacks unless they are queued to the GL thread.
- Do not sample the FBO colour texture while that FBO is still bound for drawing.
- Restore the default framebuffer and screen viewport before drawing the screen pass.
- Recreate the FBO attachments and display shader after EGL context loss.
- Use release() before permanent renderer disposal.

## Target formats and compatibility

The sample targets OpenGL ES 2.0. Its colour attachment uses RGBA with unsigned-byte components, and its depth renderbuffer uses GL_DEPTH_COMPONENT16.

The lecture screenshots use GLES32 and GL_DEPTH_COMPONENT24. That path requires a higher-version context and matching API calls. Do not call GLES32 functions while the surface is configured for ES 2.0.

## Transparency

The capture pass clears to transparent black. Opaque scene fragments write alpha one, and untouched pixels remain alpha zero. The display pass preserves that alpha and can use standard source-alpha blending.

For reproducing the exact lecture's black-background effect, enable discardNearBlack. This is a colour key, not general alpha transparency: genuine black scene details are discarded too.

## Fade controls

The shader computes:

~~~glsl
yPos = gl_FragCoord.y / uHeight + uFactor;
dimFactor = max(0.0, 1.0 - 2.0 * exp(-6.0 * yPos * yPos));
~~~

uHeight must correspond to the viewport used while drawing the display plane. uFactor moves the fade curve. Start around 0.3 as in the lecture and tune it for the selected reflection-plane transform.

The helper ReflectionFadeMath exposes the same curve for CPU unit testing.

## Limitations

This is a reusable OpenGL ES sample, not a complete Android Studio project. It does not include a launcher Activity, Gradle wrapper, or the actual scene geometry from the course. Connect it to a scene renderer such as the textured globe/sphere introduced in Module 15.
