package cl.jplassnibatt.cutoutbar;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.FrameLayout;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.view.DisplayCutout;

public class CutoutBarService extends Service {

    public static final String PREFS = "cutout_bar";
    public static final String PREF_ENABLED = "enabled";
    public static final String ACTION_STOP = "cl.jplassnibatt.cutoutbar.STOP";
    public static final String PREF_BAR_HEIGHT_DP = "bar_height_dp";
    public static final int BAR_HEIGHT_MIN_DP = 16;
    public static final int BAR_HEIGHT_MAX_DP = 160;

    private static final String CHANNEL_ID = "cutout_bar";
    private static final int NOTIFICATION_ID = 1;
    private static final int BLACK = 0xFF000000;

    private WindowManager windowManager;
    private View barView;
    private DisplayManager displayManager;

    private final DisplayManager.DisplayListener displayListener =
            new DisplayManager.DisplayListener() {
                @Override
                public void onDisplayAdded(int displayId) {}

                @Override
                public void onDisplayRemoved(int displayId) {}

                @Override
                public void onDisplayChanged(int displayId) {
                    if (displayId == Display.DEFAULT_DISPLAY) {
                        updateBar();
                    }
                }
            };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = getSystemService(WindowManager.class);
        displayManager = getSystemService(DisplayManager.class);
        displayManager.registerDisplayListener(displayListener, null);
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            prefs().edit().putBoolean(PREF_ENABLED, false).apply();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            prefs().edit().putBoolean(PREF_ENABLED, false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIFICATION_ID, buildNotification());
        updateBar();
        return START_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateBar();
    }

    @Override
    public void onDestroy() {
        removeBar();
        displayManager.unregisterDisplayListener(displayListener);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void removeBar() {
        if (barView != null) {
            try {
                windowManager.removeView(barView);
            } catch (IllegalArgumentException ignored) {
            }
            barView = null;
        }
    }

    /** Full-width strip on the edge that holds the cutout, or a top strip from the status bar inset. */
    static Rect barRect(WindowMetrics metrics, int heightDp, float density) {
        Rect display = metrics.getBounds();
        WindowInsets insets = metrics.getWindowInsets();
        if (insets == null) return null;
        DisplayCutout cutout = insets.getDisplayCutout();
        int top = cutout == null ? 0 : cutout.getSafeInsetTop();
        int left = cutout == null ? 0 : cutout.getSafeInsetLeft();
        int right = cutout == null ? 0 : cutout.getSafeInsetRight();
        int bottom = cutout == null ? 0 : cutout.getSafeInsetBottom();
        if (top <= 0 && left <= 0 && right <= 0 && bottom <= 0) {
            top = insets.getInsets(WindowInsets.Type.statusBars()).top;
        }
        if (top > 0) {
            int t = thickness(display, top, true, heightDp, density);
            return new Rect(0, 0, display.width(), t);
        }
        if (left > 0) {
            int t = thickness(display, left, false, heightDp, density);
            return new Rect(0, 0, t, display.height());
        }
        if (right > 0) {
            int t = thickness(display, right, false, heightDp, density);
            return new Rect(display.width() - t, 0, display.width(), display.height());
        }
        if (bottom > 0) {
            int t = thickness(display, bottom, true, heightDp, density);
            return new Rect(0, display.height() - t, display.width(), display.height());
        }
        return null;
    }

    private static int thickness(Rect display, int inset, boolean topBottom, int heightDp, float density) {
        int max = (topBottom ? display.height() : display.width()) / 3;
        if (heightDp > 0) {
            return Math.max(1, Math.min(Math.round(heightDp * density), max));
        }
        return Math.min(inset, max);
    }

    private void updateBar() {
        if (!Settings.canDrawOverlays(this)) {
            removeBar();
            return;
        }
        removeBar();
        Rect bar = barRect(windowManager.getMaximumWindowMetrics(),
                prefs().getInt(PREF_BAR_HEIGHT_DP, 0),
                getResources().getDisplayMetrics().density);
        if (bar == null || bar.isEmpty()) {
            return;
        }

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
        lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        // No FLAG_NOT_TOUCHABLE: Android 12+ clamps such overlay windows to alpha 0.8.
        // The status bar window is above this one and still handles touches in its area.
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        // Dimming-window appearance (default 0 = light icons); tiny dim so the
        // system adopts our appearance and keeps status-bar icons visible on black.
        lp.dimAmount = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM ? 0f : 0.000001f;
        lp.format = PixelFormat.OPAQUE;
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = bar.left;
        lp.y = bar.top;
        lp.width = bar.width();
        lp.height = bar.height();

        FrameLayout view = new FrameLayout(this);
        view.setBackground(new ColorDrawable(BLACK));
        try {
            windowManager.addView(view, lp);
            barView = view;
        } catch (RuntimeException e) {
            barView = null;
        }
    }

    private void createChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel),
                NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Intent stop = new Intent(this, CutoutBarService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
                this, 1, stop, PendingIntent.FLAG_IMMUTABLE);

        Intent open = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_IMMUTABLE);

        Notification.Action turnOff = new Notification.Action.Builder(
                null, getString(R.string.notif_turn_off), stopPi).build();

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_bar)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(openPi)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(turnOff)
                .build();
    }
}
