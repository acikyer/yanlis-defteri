package com.yanlisdefteri.app.testing.host;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;

// Test paketinin kendi sürecinde Kotlin kütüphanesi bulunmadığı için Java ile yazılır.
public class PermissionHostActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
    }
}
