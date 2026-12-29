package cl.jplassnibatt.cutoutbar;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        boolean enabled = context.getSharedPreferences(
                CutoutBarService.PREFS, Context.MODE_PRIVATE)
                .getBoolean(CutoutBarService.PREF_ENABLED, false);
        if (!enabled || !Settings.canDrawOverlays(context)) {
            return;
        }
        try {
            context.startForegroundService(
                    new Intent(context, CutoutBarService.class));
        } catch (RuntimeException ignored) {
        }
    }
}
