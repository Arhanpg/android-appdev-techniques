package com.bennyplo.designgraphicswithopengl;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;

/** Hosts the OpenGL surface and forwards Activity pause/resume events. */
public final class MainActivity extends Activity {
    private MyView glView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        glView = new MyView(this);
        setContentView(glView);

        View decor = getWindow().getDecorView();
        int uiOptions =
                View.SYSTEM_UI_FLAG_LOW_PROFILE
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;

        decor.setSystemUiVisibility(uiOptions);
    }

    @Override
    protected void onPause() {
        if (glView != null) {
            glView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glView != null) {
            glView.onResume();
        }
    }
}
