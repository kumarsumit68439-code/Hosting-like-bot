package com.example.appbuilder;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView status = new TextView(this);
        status.setText("On-device Android App Builder compiler core is packaged. Add the visual editor UI on top of the model/compiler APIs.");
        status.setPadding(32, 32, 32, 32);
        setContentView(status);
    }
}
