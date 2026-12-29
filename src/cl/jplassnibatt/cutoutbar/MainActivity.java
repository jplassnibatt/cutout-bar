package cl.jplassnibatt.cutoutbar;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 1;

    private Button toggleButton;
    private Button grantButton;
    private TextView statusText;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences(CutoutBarService.PREFS, MODE_PRIVATE);
        toggleButton = findViewById(R.id.toggleButton);
        grantButton = findViewById(R.id.grantButton);
        statusText = findViewById(R.id.statusText);
        toggleButton.setOnClickListener(v -> onToggle());
        grantButton.setOnClickListener(v -> openPermissionSettings());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The saved preference is the desired state; heal it if the service was killed.
        if (Settings.canDrawOverlays(this)
                && prefs.getBoolean(CutoutBarService.PREF_ENABLED, false)
                && !isServiceRunning()) {
            startForegroundService(new Intent(this, CutoutBarService.class));
        }
        refresh();
    }

    private boolean isServiceRunning() {
        ActivityManager am = getSystemService(ActivityManager.class);
        String name = CutoutBarService.class.getName();
        for (ActivityManager.RunningServiceInfo info
                : am.getRunningServices(Integer.MAX_VALUE)) {
            if (name.equals(info.service.getClassName())) {
                return true;
            }
        }
        return false;
    }

    private boolean isEnabled() {
        return Settings.canDrawOverlays(this)
                && prefs.getBoolean(CutoutBarService.PREF_ENABLED, false);
    }

    private void refresh() {
        boolean allowed = Settings.canDrawOverlays(this);
        boolean enabled = isEnabled();
        if (!allowed) {
            statusText.setText(R.string.status_no_permission);
            statusText.setTextColor(getColor(R.color.text_primary));
        } else if (enabled) {
            statusText.setText(R.string.status_on);
            statusText.setTextColor(getColor(R.color.status_on));
        } else {
            statusText.setText(R.string.status_off);
            statusText.setTextColor(getColor(R.color.status_off));
        }
        toggleButton.setText(enabled ? R.string.button_off : R.string.button_on);
        grantButton.setVisibility(allowed ? View.GONE : View.VISIBLE);
    }

    private void onToggle() {
        if (!Settings.canDrawOverlays(this)) {
            openPermissionSettings();
            return;
        }
        if (isEnabled()) {
            prefs.edit().putBoolean(CutoutBarService.PREF_ENABLED, false).apply();
            stopService(new Intent(this, CutoutBarService.class));
        } else {
            prefs.edit().putBoolean(CutoutBarService.PREF_ENABLED, true).apply();
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                        new String[] {Manifest.permission.POST_NOTIFICATIONS},
                        REQ_NOTIFICATIONS);
            }
            startForegroundService(new Intent(this, CutoutBarService.class));
        }
        refresh();
    }

    private void openPermissionSettings() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }
}
