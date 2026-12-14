package dev.wut.taskprobe;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.FrameLayout;

import static android.view.Gravity.CENTER;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** No storage, permissions or state restoration. Only this activity instance keeps the marker. */
public final class Probe extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout page = new FrameLayout(this);
        Button marker = new Button(this);
        marker.setAllCaps(false);
        marker.setText("Set marker");
        marker.setOnClickListener(v -> marker.setText("Marker retained"));
        page.addView(marker, new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, CENTER));
        setContentView(page);
    }
}
