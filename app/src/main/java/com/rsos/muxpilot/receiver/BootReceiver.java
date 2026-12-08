package com.rsos.muxpilot.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.rsos.muxpilot.config.ConfigManager;
import com.rsos.muxpilot.model.ScriptItem;
import com.rsos.muxpilot.prefs.BootPreferencesManager;
import com.rsos.muxpilot.utils.ShellUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";
    private static final long DEDUPLICATION_INTERVAL_MS = 15000; // 15 seconds
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;

        String action = intent.getAction();
        Log.d(TAG, "Received boot intent: " + action);

        boolean isSupportedAction = Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action) ||
                Intent.ACTION_BOOT_COMPLETED.equals(action) ||
                "android.intent.action.QUICKBOOT_POWERON".equals(action) ||
                "com.htc.intent.action.QUICKBOOT_POWERON".equals(action) ||
                Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);

        if (!isSupportedAction) return;

        final PendingResult pendingResult = goAsync();

        executorService.execute(() -> {
            try {
                if (!BootPreferencesManager.isGlobalBootEnabled(context)) {
                    Log.i(TAG, "Global boot execution is disabled via Master Switch.");
                    return;
                }

                if (!BootPreferencesManager.shouldRunBootExecution(context, DEDUPLICATION_INTERVAL_MS)) {
                    Log.i(TAG, "Boot execution skipped due to deduplication interval.");
                    return;
                }

                if (!ShellUtils.checkRootAccess()) {
                    Log.w(TAG, "Boot execution failed: Root access not detected.");
                    return;
                }

                if (!ShellUtils.isTermuxInstalled(context)) {
                    Log.w(TAG, "Boot execution failed: Termux not installed or uninitialized.");
                    return;
                }

                String termuxUid = ShellUtils.getTermuxUid(context);
                ConfigManager.ParseResult parseResult = ConfigManager.readAndValidateConfig();
                if (!parseResult.isValidFormat) {
                    Log.w(TAG, "Boot execution failed: Config file invalid format.");
                    return;
                }

                List<ScriptItem> validItems = ConfigManager.filterValidEntries(parseResult.items);
                for (ScriptItem item : validItems) {
                    if (item.isBootPersistent()) {
                        Log.i(TAG, "Boot executing script: " + item.getResolvedScriptPath());
                        ShellUtils.ensureLogFileExists(item.getLogPath(), termuxUid);
                        ShellUtils.executeScriptAsTermux(termuxUid, item.getUtilityName(), item.getScriptName(), item.getLogPath());
                    }
                }

                BootPreferencesManager.recordBootExecution(context);
            } catch (Exception e) {
                Log.e(TAG, "Error during boot execution", e);
            } finally {
                pendingResult.finish();
            }
        });
    }
}
