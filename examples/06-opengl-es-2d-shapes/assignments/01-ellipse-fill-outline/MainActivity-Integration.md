# MainActivity and XML Integration — Ellipse Assignment

This note records the app-level wiring present in the uploaded Test2.zip. The component source is kept in this assignment folder so it can be studied independently from the rest of MainActivity.

## 1. Add the view to the Activity layout

In activity_main.xml, the updated app adds the ellipse layout as the first child of the main content FrameLayout. It launches visible by default; other sections start gone.

~~~xml
<include
    android:id="@+id/layoutHomeEllipse"
    layout="@layout/fragment_opengl_ellipse"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="visible" />
~~~

The fragment_opengl_ellipse.xml layout contains:
- a header/status label,
- a FrameLayout hosting OpenGLEllipseSurfaceView,
- a scrollable controls panel,
- five fill-colour buttons,
- four border-colour buttons,
- horizontal and vertical semi-axis SeekBars.

The exact layout file is preserved at [source/fragment_opengl_ellipse.xml](source/fragment_opengl_ellipse.xml).

## 2. Add a navigation item

The updated nav_menu.xml introduces a home entry:

~~~xml
<item
    android:id="@+id/nav_ellipse_home"
    android:icon="@android:drawable/ic_menu_gallery"
    android:title="OpenGL ES 2D Ellipse (Home)"
    android:checked="true" />
~~~

## 3. Add Activity fields

The updated MainActivity declares references for the root layout, custom surface, colour buttons and SeekBars:

~~~kotlin
private lateinit var layoutHomeEllipse: View

private lateinit var openGLEllipseSurfaceView: OpenGLEllipseSurfaceView
private lateinit var btnFillDeepRed: Button
private lateinit var btnFillBlue: Button
private lateinit var btnFillGreen: Button
private lateinit var btnFillGold: Button
private lateinit var btnFillPurple: Button

private lateinit var btnBorderGreen: Button
private lateinit var btnBorderYellow: Button
private lateinit var btnBorderCyan: Button
private lateinit var btnBorderWhite: Button

private lateinit var sbSemiAxisA: SeekBar
private lateinit var sbSemiAxisB: SeekBar
private lateinit var tvSemiAxisALabel: TextView
private lateinit var tvSemiAxisBLabel: TextView
~~~

These fields refer to Android Views. The actual OpenGL renderer remains owned by OpenGLEllipseSurfaceView.

## 4. Resolve the new layout and initialise it

After setContentView in onCreate, the updated Activity resolves the included layout:

~~~kotlin
layoutHomeEllipse = findViewById(R.id.layoutHomeEllipse)
~~~

It then calls setupHomeEllipseSection along with the setup methods for the other screens. Finally it opens the ellipse home page:

~~~kotlin
setupNavigationDrawer()
setupHomeEllipseSection()
// other section setup calls...

showSection(layoutHomeEllipse, "OpenGL ES 2D Ellipse (Home)")
~~~

The navigation listener handles the new item:

~~~kotlin
R.id.nav_ellipse_home ->
    showSection(layoutHomeEllipse, "OpenGL ES 2D Ellipse (Home)")
~~~

The section-switching function must hide every other page before showing the selected layout. This avoids overlapping included screens inside the FrameLayout.

## 5. Wire the fill and border colour buttons

The assignment selects a new fill uniform without rebuilding geometry:

~~~kotlin
btnFillDeepRed.setOnClickListener {
    openGLEllipseSurfaceView.setFillColorRGBA(0.55f, 0.02f, 0.02f)
}
btnFillBlue.setOnClickListener {
    openGLEllipseSurfaceView.setFillColorRGBA(0.08f, 0.40f, 0.75f)
}
btnFillGreen.setOnClickListener {
    openGLEllipseSurfaceView.setFillColorRGBA(0.18f, 0.49f, 0.20f)
}
btnFillGold.setOnClickListener {
    openGLEllipseSurfaceView.setFillColorRGBA(0.96f, 0.50f, 0.09f)
}
btnFillPurple.setOnClickListener {
    openGLEllipseSurfaceView.setFillColorRGBA(0.42f, 0.11f, 0.60f)
}
~~~

The border buttons work the same way but update the border uniform:

~~~kotlin
btnBorderGreen.setOnClickListener {
    openGLEllipseSurfaceView.setBorderColorRGBA(0.0f, 0.90f, 0.0f)
}
btnBorderYellow.setOnClickListener {
    openGLEllipseSurfaceView.setBorderColorRGBA(1.0f, 0.92f, 0.23f)
}
btnBorderCyan.setOnClickListener {
    openGLEllipseSurfaceView.setBorderColorRGBA(0.0f, 0.90f, 1.0f)
}
btnBorderWhite.setOnClickListener {
    openGLEllipseSurfaceView.setBorderColorRGBA(1.0f, 1.0f, 1.0f)
}
~~~

The RGBA values are normalized float channel values, typically between 0.0 and 1.0. They are not integer byte values.

## 6. Map SeekBar progress to ellipse dimensions

The XML sets the horizontal SeekBar progress to 45 and the vertical one to 70, both with maximum 100. The Activity maps progress to semi-axis length by dividing by 100 and clamping the minimum to 5:

~~~kotlin
sbSemiAxisA.setOnSeekBarChangeListener(
    createSeekBarChangeListener { progress ->
        val a = progress.coerceAtLeast(5) / 100f
        tvSemiAxisALabel.text =
            String.format(Locale.US, "Horizontal Semi-Axis (a): %.2f", a)

        openGLEllipseSurfaceView.updateEllipseDimensions(
            a,
            openGLEllipseSurfaceView.renderer.semiAxisB,
            openGLEllipseSurfaceView.renderer.segmentsCount
        )
    }
)

sbSemiAxisB.setOnSeekBarChangeListener(
    createSeekBarChangeListener { progress ->
        val b = progress.coerceAtLeast(5) / 100f
        tvSemiAxisBLabel.text =
            String.format(Locale.US, "Vertical Semi-Axis (b): %.2f", b)

        openGLEllipseSurfaceView.updateEllipseDimensions(
            openGLEllipseSurfaceView.renderer.semiAxisA,
            b,
            openGLEllipseSurfaceView.renderer.segmentsCount
        )
    }
)
~~~

The first slider changes a while preserving b; the second changes b while preserving a. The renderer marks its geometry buffer dirty so it can regenerate the perimeter points.

## 7. UI-thread versus GL-thread ownership: recommended integration improvement

The uploaded wrapper directly writes renderer properties from the UI thread. But GLSurfaceView invokes Renderer callbacks on a separate GL thread. Use queueEvent for all renderer state changes, not only geometry updates.

For example, change the wrapper method to:

~~~kotlin
fun updateEllipseDimensions(a: Float, b: Float, segments: Int) {
    queueEvent {
        renderer.updateEllipseParams(a, b, segments)
    }
}
~~~

Do the same for fill colour, border colour and border width. Prefer updating each four-component colour as one queued operation.

The uploaded MainActivity also does not forward its Activity pause/resume callbacks to either GLSurfaceView. Android's GLSurfaceView API says clients should call onPause when the Activity stops and onResume when it starts. Add that lifecycle handling for both the ellipse surface and the existing OpenGL-shapes surface.

A typical Activity implementation is:

~~~kotlin
override fun onStart() {
    super.onStart()
    openGLEllipseSurfaceView.onResume()
    openGLSurfaceView.onResume()
}

override fun onStop() {
    openGLEllipseSurfaceView.onPause()
    openGLSurfaceView.onPause()
    super.onStop()
}
~~~

These calls assume both GLSurfaceView instances have already been initialised in onCreate, as in the uploaded Activity.

Official reference: [Android GLSurfaceView](https://developer.android.com/reference/android/opengl/GLSurfaceView).

## 8. Integration checklist

- [ ] Add the custom view source files.
- [ ] Add the ellipse XML layout.
- [ ] Include the layout in activity_main.xml.
- [ ] Add the navigation menu entry.
- [ ] Resolve the layout and controls in MainActivity.
- [ ] Call setupHomeEllipseSection during onCreate.
- [ ] Route the new menu ID to showSection.
- [ ] Connect fill buttons to the fill uniform.
- [ ] Connect border buttons to the border uniform.
- [ ] Connect SeekBars to a and b.
- [ ] Queue all renderer state changes on the GL thread.
- [ ] Forward Activity pause/resume to each GLSurfaceView.
- [ ] Run unit tests and a device/emulator rendering smoke test.

This file describes the integration present in Test2.zip and separates it from the recommended thread/lifecycle improvements above.
