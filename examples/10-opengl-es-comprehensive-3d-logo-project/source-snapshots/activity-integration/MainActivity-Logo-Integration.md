# MainActivity integration — AGENTIC CLASSROOM and IMPERIAL

The updated archive adds two included screens to the existing multi-section Activity. The full MainActivity is intentionally not copied into the repository snapshot because it contains navigation and setup for every earlier lesson as well. This note records the two added integration paths.

## Layout inclusion

~~~xml
<include
    android:id="@+id/layoutHomeCustomLogo"
    layout="@layout/fragment_opengl_custom_logo"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="visible" />

<include
    android:id="@+id/layoutHomeImperialLogo"
    layout="@layout/fragment_opengl_imperial_logo"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="gone" />
~~~

The Activity calls both setup functions after binding the included layouts, then shows AGENTIC CLASSROOM as the initial home screen.

## Navigation drawer

The menu adds two entries:

- nav_custom_logo_home: Original 3D Logo (Home)
- nav_imperial_logo_home: 3D Imperial Logo

The selection listener calls showSection() with the corresponding included layout. showSection() hides the other section containers, reveals the selected one and updates the app bar title.

## AGENTIC CLASSROOM screen setup

~~~kotlin
private fun setupHomeCustomLogoSection() {
    openGLCustomLogoSurfaceView =
        layoutHomeCustomLogo.findViewById(R.id.openGLCustomLogoSurfaceView)

    btnCustomLogoPlay = layoutHomeCustomLogo.findViewById(R.id.btnCustomLogoPlay)
    btnCustomLogoPause = layoutHomeCustomLogo.findViewById(R.id.btnCustomLogoPause)
    btnResetCustomLogo = layoutHomeCustomLogo.findViewById(R.id.btnResetCustomLogo)
    rgCustomLogoColor = layoutHomeCustomLogo.findViewById(R.id.rgCustomLogoColor)

    sbRotYCustom = layoutHomeCustomLogo.findViewById(R.id.sbRotYCustom)
    sbRotXCustom = layoutHomeCustomLogo.findViewById(R.id.sbRotXCustom)
    sbCustomSpeed = layoutHomeCustomLogo.findViewById(R.id.sbCustomSpeed)

    // Button, color-radio and seek-bar listeners are then registered.
}
~~~

The full listener behavior in the uploaded Activity is:

- Play enables renderer.isAutoRotating and restarts the SurfaceView TimerTask.
- Pause disables the auto-rotation flag.
- Reset restores X = −10°, Y = +15°, Z = 0°, scale = 0.18, speed = 1.0× and cyan mode.
- The radio group chooses CYAN_METALLIC or GOLD_METALLIC.
- Rotation seek bars map progress to degrees using progress minus 180.
- Speed maps to max(progress, 10) divided by 100.

The XML defaults are Y progress 195 (+15°), X progress 170 (−10°) and speed progress 100 (1.0×).

## IMPERIAL screen setup

~~~kotlin
private fun setupHomeImperialLogoSection() {
    openGLImperialLogoSurfaceView =
        layoutHomeImperialLogo.findViewById(R.id.openGLImperialLogoSurfaceView)

    btnImperialPlay = layoutHomeImperialLogo.findViewById(R.id.btnImperialPlay)
    btnImperialPause = layoutHomeImperialLogo.findViewById(R.id.btnImperialPause)
    btnResetImperial = layoutHomeImperialLogo.findViewById(R.id.btnResetImperial)
    rgImperialColor = layoutHomeImperialLogo.findViewById(R.id.rgImperialColor)

    sbRotYImperial = layoutHomeImperialLogo.findViewById(R.id.sbRotYImperial)
    sbRotXImperial = layoutHomeImperialLogo.findViewById(R.id.sbRotXImperial)
    sbImperialSpeed = layoutHomeImperialLogo.findViewById(R.id.sbImperialSpeed)

    // Button, color-radio and seek-bar listeners are then registered.
}
~~~

Its listeners perform the corresponding operations:

- Play enables auto-rotation and restarts the TimerTask.
- Pause disables auto-rotation.
- Reset restores X = −15°, Y = +25°, Z = 0°, scale = 0.038, speed = 1.0× and white mode.
- The radio group chooses PURE_WHITE or BRIGHT_BLUE.
- Rotation maps progress to degrees using progress minus 180.
- Speed maps to max(progress, 10) divided by 100.

The XML defaults are Y progress 205 (+25°), X progress 165 (−15°) and speed progress 100 (1.0×).

## Threading and lifecycle observation

The uploaded Activity and both SurfaceViews write renderer properties from UI/timer callbacks while the renderer reads them on the GL thread. These are not synchronized handoffs. The source also uses RENDERMODE_CONTINUOUSLY while its TimerTask calls requestRender() every 30 ms; the request is redundant in continuous mode.

For a hardened version:

1. Forward mutable renderer state changes using queueEvent.
2. Keep animation updates on the GL thread, preferably using elapsed frame time (delta time).
3. Use continuous mode only while animating; switch to dirty mode while paused.
4. Pause/restart rendering and timers from the Activity lifecycle.
5. Add shader compile and program link status checks, then cache attribute/uniform locations once per GL context.

This document describes the uploaded code and its integration; it does not silently rewrite the snapshots into an improved implementation.
