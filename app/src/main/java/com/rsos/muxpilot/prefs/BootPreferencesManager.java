package com.rsos.muxpilot.prefs;

import android.content.Context;
import android.content.SharedPreferences;

public class BootPreferencesManager {

    private static final String PREF_NAME = "muxpilot_boot_prefs";
    private static final String KEY_GLOBAL_BOOT_ENABLED = "global_boot_enabled";
    private static final String KEY_LAST_BOOT_TIMESTAMP = "last_boot_timestamp";

    private static SharedPreferences getProtectedPreferences(Context context) {
        Context protectedContext = context.createDeviceProtectedStorageContext();
        return protectedContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isGlobalBootEnabled(Context context) {
        return getProtectedPreferences(context).getBoolean(KEY_GLOBAL_BOOT_ENABLED, true);
    }

    public static void setGlobalBootEnabled(Context context, boolean enabled) {
        getProtectedPreferences(context).edit().putBoolean(KEY_GLOBAL_BOOT_ENABLED, enabled).apply();
    }

    public static boolean shouldRunBootExecution(Context context, long minIntervalMs) {
        long lastRun = getProtectedPreferences(context).getLong(KEY_LAST_BOOT_TIMESTAMP, 0);
        long now = System.currentTimeMillis();
        return (now - lastRun) > minIntervalMs;
    }

    public static void recordBootExecution(Context context) {
        getProtectedPreferences(context).edit().putLong(KEY_LAST_BOOT_TIMESTAMP, System.currentTimeMillis()).apply();
    }
}
