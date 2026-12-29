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
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 1;

    private Button toggleButton;
    private Button grantButton;
    private TextView statusText;
    private SeekBar heightSeek;
    private EditText heightInput;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences(CutoutBarService.PREFS, MODE_PRIVATE);
        toggleButton = findViewById(R.id.toggleButton);
        grantButton = findViewById(R.id.grantButton);
        statusText = findViewById(R.id.statusText);
        heightSeek = findViewById(R.id.heightSeek);
        heightInput = findViewById(R.id.heightInput);
        toggleButton.setOnClickListener(v -> onToggle());
        grantButton.setOnClickListener(v -> openPermissionSettings());
        setupHeightControls();
    }

    private int defaultHeightDp() {
        DisplayCutout cutout = getSystemService(WindowManager.class)
                .getMaximumWindowMetrics().getWindowInsets().getDisplayCutout();
        float density = getResources().getDisplayMetrics().density;
        int insetPx = cutout == null ? 0 : cutout.getSafeInsetTop();
        int dp = insetPx > 0 ? Math.round(insetPx / density) : 48;
        return Math.max(CutoutBarService.BAR_HEIGHT_MIN_DP,
                Math.min(CutoutBarService.BAR_HEIGHT_MAX_DP, dp));
    }

    private void setupHeightControls() {
        heightSeek.setMax(CutoutBarService.BAR_HEIGHT_MAX_DP - CutoutBarService.BAR_HEIGHT_MIN_DP);
        int savedDp = prefs.getInt(CutoutBarService.PREF_BAR_HEIGHT_DP, 0);
        int shownDp = savedDp > 0 ? savedDp : defaultHeightDp();
        heightSeek.setProgress(shownDp - CutoutBarService.BAR_HEIGHT_MIN_DP);
        heightInput.setText(String.valueOf(shownDp));
        heightSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                heightInput.setText(String.valueOf(progress + CutoutBarService.BAR_HEIGHT_MIN_DP));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                saveHeightDp(seekBar.getProgress() + CutoutBarService.BAR_HEIGHT_MIN_DP);
            }
        });
        heightInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                commitHeightInput();
                return true;
            }
            return false;
        });
        heightInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) commitHeightInput();
        });
    }

    private void saveHeightDp(int dp) {
        prefs.edit().putInt(CutoutBarService.PREF_BAR_HEIGHT_DP, dp).apply();
        if (isEnabled()) {
            startForegroundService(new Intent(this, CutoutBarService.class));
        }
    }

    private void commitHeightInput() {
        int dp;
        try {
            dp = Integer.parseInt(heightInput.getText().toString().trim());
        } catch (NumberFormatException e) {
            dp = heightSeek.getProgress() + CutoutBarService.BAR_HEIGHT_MIN_DP;
        }
        dp = Math.max(CutoutBarService.BAR_HEIGHT_MIN_DP,
                Math.min(CutoutBarService.BAR_HEIGHT_MAX_DP, dp));
        heightSeek.setProgress(dp - CutoutBarService.BAR_HEIGHT_MIN_DP);
        heightInput.setText(String.valueOf(dp));
        saveHeightDp(dp);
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
