# Test2(7) → Test2(8): Grand Art Museum home-screen and navigation integration

This note records the app-shell changes introduced in the uploaded Test2(8) project. The central product decision is that **Grand Art Museum is the initial home screen**. The earlier Canvas, OpenGL ES, Textured VR Gallery and VR Golden Gorilla Campus demonstrations are retained as separate side-drawer destinations.

## 1. Root layout: make the museum panel visible by default

In activity_main.xml, the content FrameLayout includes the final museum first:

~~~xml
<include
    android:id="@+id/layoutHomeFinalMuseum"
    layout="@layout/fragment_final_museum"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="visible" />
~~~

The other gallery panels are included in the same FrameLayout but begin hidden:

~~~xml
<include
    android:id="@+id/layoutHomeTexturedGallery"
    layout="@layout/fragment_textured_gallery"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="gone" />

<include
    android:id="@+id/layoutHomeGLGallery"
    layout="@layout/fragment_opengl_gallery"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="gone" />

<include
    android:id="@+id/layoutHomeArtGallery"
    layout="@layout/fragment_art_gallery"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="gone" />

<include
    android:id="@+id/layoutHomeVRCampus"
    layout="@layout/fragment_opengl_vr_campus"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:visibility="gone" />
~~~

All the earlier learning panels remain after these includes and continue to start with visibility gone.

## 2. Add the new drawer destinations

The first entries in nav_menu.xml are:

~~~xml
<item
    android:id="@+id/nav_final_museum_home"
    android:icon="@android:drawable/ic_menu_gallery"
    android:title="Grand Art Museum (Home)"
    android:checked="true" />

<item
    android:id="@+id/nav_textured_gallery_home"
    android:icon="@android:drawable/ic_menu_gallery"
    android:title="Textured VR Gallery" />

<item
    android:id="@+id/nav_gl_gallery_home"
    android:icon="@android:drawable/ic_menu_gallery"
    android:title="OpenGL ES Virtual Gallery" />

<item
    android:id="@+id/nav_art_gallery_home"
    android:icon="@android:drawable/ic_menu_gallery"
    android:title="Virtual Art Gallery (Canvas)" />

<item
    android:id="@+id/nav_vr_campus_home"
    android:icon="@android:drawable/ic_menu_gallery"
    android:title="VR Golden Gorilla Campus" />
~~~

The VR Campus is no longer marked as the checked home entry. It remains available as a normal drawer destination.

## 3. Bind every panel in MainActivity

The Activity now stores references for the four gallery screens as well as the earlier VR Campus:

~~~kotlin
private lateinit var layoutHomeFinalMuseum: View
private lateinit var layoutHomeTexturedGallery: View
private lateinit var layoutHomeGLGallery: View
private lateinit var layoutHomeArtGallery: View
private lateinit var layoutHomeVRCampus: View
~~~

The corresponding setup methods bind the actual GL surface views and screen controls:

~~~kotlin
setupHomeFinalMuseumSection()
setupHomeTexturedGallerySection()
setupHomeGLGallerySection()
setupHomeArtGallerySection()
setupHomeVRCampusSection()
~~~

The setup calls happen after the Activity binds the root layout panels with findViewById. Each method looks up its child views within the matching panel, not in the whole Activity hierarchy.

This avoids collisions between repeated control IDs such as btnReset or btnPlay on different gallery screens.

## 4. Launch the Grand Art Museum

At the end of onCreate, the uploaded application calls:

~~~kotlin
showSection(
    layoutHomeFinalMuseum,
    "Grand Art Museum (Home)"
)
~~~

This is the actual launch-route change from Test2(7). The previous launch call used layoutHomeVRCampus.

The screen selection is therefore explicit in MainActivity, as well as in the root XML visibility state. Keeping both in agreement avoids a startup flash where a different screen is briefly visible.

## 5. Route drawer selections to the correct panel

The navigation listener maps the five gallery menu IDs to their own layout panels:

~~~kotlin
when (menuItem.itemId) {
    R.id.nav_final_museum_home ->
        showSection(layoutHomeFinalMuseum, "Grand Art Museum (Home)")

    R.id.nav_textured_gallery_home ->
        showSection(layoutHomeTexturedGallery, "Textured VR Gallery")

    R.id.nav_gl_gallery_home ->
        showSection(layoutHomeGLGallery, "OpenGL ES Virtual Gallery")

    R.id.nav_art_gallery_home ->
        showSection(layoutHomeArtGallery, "Virtual Art Gallery (Canvas)")

    R.id.nav_vr_campus_home ->
        showSection(layoutHomeVRCampus, "VR Golden Gorilla Campus")
}
~~~

The listener closes the drawer after navigation.

## 6. Keep screen visibility and rendering lifecycle synchronized

The showSection method first hides all panels, then shows the requested target. It updates the toolbar title and starts only the selected screen's rendering/timer lifecycle.

For the new gallery family, the rules are:

| Screen | When selected | When another screen is selected |
|---|---|---|
| Grand Art Museum | GLSurfaceView.onResume(); reset sensor baseline | GLSurfaceView.onPause() |
| Textured VR Gallery | GLSurfaceView.onResume(); reset sensor baseline | GLSurfaceView.onPause() |
| OpenGL ES Virtual Gallery | GLSurfaceView.onResume() | GLSurfaceView.onPause() |
| Canvas Virtual Art Gallery | startTimer() | stopTimer() |
| VR Golden Gorilla Campus | GLSurfaceView.onResume(); reset sensor baseline | GLSurfaceView.onPause() |

The Activity itself repeats the active-view lifecycle handling in onResume/onPause so returning from the background does not leave an active GL view stopped or an inactive timer running.

## 7. Share one rotation-vector sensor listener without rotating hidden screens

The app has one SensorManager and one TYPE_ROTATION_VECTOR listener. In onSensorChanged, MainActivity determines which supported gallery is currently visible and which sensor checkbox is enabled.

Only the active screen receives the sensor-derived yaw/pitch/roll deltas.

The sensor path is:

~~~text
SensorManager
  |
  +-- TYPE_ROTATION_VECTOR
        |
        v
getRotationMatrixFromVector()
        |
        v
getOrientation()
        |
        v
radians -> degrees
        |
        v
wait for stable baseline
        |
        v
normalize angle delta to [-180°, +180°]
        |
        +--> Grand Art Museum
        +--> Textured VR Gallery
        +--> VR Golden Gorilla Campus
~~~

The baseline stabilisation requires:
- at least 250 ms since resume or sensor re-enable;
- a previous sensor sample;
- each normalized yaw, pitch and roll change below 0.8 degrees.

After a stable baseline is captured, subsequent events are converted into relative deltas.

The Canvas and Course 2 galleries use touch-drag and their own animation rotation. They do not receive the shared rotation-vector listener in the supplied implementation.

## 8. Grand Art Museum controls

The final museum panel binds:

- First-Person;
- Bird's-Eye;
- VR Stereo;
- left, forward, back and right;
- Reset;
- TYPE_ROTATION_VECTOR checkbox.

The three mode buttons select the MuseumMode enum:
- FIRST_PERSON;
- BIRDS_EYE;
- VR_BINOCULAR.

The four movement buttons call movePlayer with a small forward/strafe increment. The reset button restores the camera/player values and restarts sensor baseline acquisition.

## 9. Textured gallery controls

The Textured VR Gallery exposes:
- 3D Textured overview;
- Walk-In corridor mode;
- Stereo VR mode;
- Auto Spin;
- Pause;
- Reset;
- Rotation Vector Sensor checkbox.

The Play button enables automatic rotation and disables sensor control so the two inputs do not compete. Pause stops the auto-spin flag. Reset restores the initial view and sensor baseline.

## 10. Course 2 gallery controls

The OpenGL ES Virtual Gallery exposes:
- 2D floor plan;
- 3D walls;
- ECG wall;
- Vase only;
- Full Gallery;
- Play/Pause/Reset;
- Rotation speed SeekBar.

The Canvas gallery has its own equivalent mode controls and speed control. Its Timer is started only while the Canvas gallery panel is selected.

## 11. Android layout resources

Both portrait and landscape layouts are provided for:
- fragment_art_gallery.xml;
- fragment_opengl_gallery.xml;
- fragment_textured_gallery.xml;
- fragment_final_museum.xml.

They retain the same view IDs within each screen so MainActivity can bind controls consistently in both orientations.

The VR Campus portrait/landscape layouts remain unchanged and are still accessible through nav_vr_campus_home.

## 12. What changed from Test2(7)

The application-level difference is:

1. Add four new panel fields for the final museum, textured gallery, OpenGL gallery and Canvas gallery.
2. Bind and initialize all four panels.
3. Add the corresponding drawer items.
4. Make the final museum include visible and the other gallery panels gone by default.
5. Change the startup showSection call to Grand Art Museum.
6. Add one setup method for each new screen.
7. Expand showSection so only the selected gallery owns an active animation lifecycle.
8. Extend the sensor listener dispatch to Grand Art Museum and Textured VR Gallery while retaining the earlier VR Campus route.
9. Keep the VR Campus drawer item but remove its Home suffix and default checked state.

The change does not delete the existing VR Campus screen. It demotes it from the startup destination to a normal side-navigation screen, which is exactly the requested navigation arrangement.

## 13. Safe file-import integration for future OBJ/MTL/STL support

The uploaded lesson transcripts discuss OBJ, MTL and STL selection. The Test2(8) app snapshot does not yet add a parser panel or model-import UI. If this is added in a future version, use the Android Storage Access Framework for user-selected models:

~~~kotlin
val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
    addCategory(Intent.CATEGORY_OPENABLE)
    type = "*/*"
    putExtra(
        Intent.EXTRA_MIME_TYPES,
        arrayOf(
            "model/obj",
            "model/stl",
            "text/plain",
            "application/octet-stream"
        )
    )
}
startActivityForResult(intent, READ_3D_FILE_REQUEST)
~~~

Then read the returned content URI through ContentResolver.openInputStream. Do not assume a content URI can be converted into a normal filesystem path. For long-term access, retain the read grant with takePersistableUriPermission when the provider returns a persistable grant.

A robust OBJ importer must also resolve its MTL and diffuse texture references. That may require a user-selected import directory or an explicit multi-file import workflow.

## Source-of-truth note

The descriptions and snippets in this note were checked against MainActivity.kt, activity_main.xml and nav_menu.xml in the supplied Test2(8) archive. They document the updated app's structure and should be merged carefully if the target application has diverged further since that archive.
