package com.rsos.muxpilot;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.rsos.muxpilot.config.ConfigManager;
import com.rsos.muxpilot.model.ScriptItem;
import com.rsos.muxpilot.ui.ScriptAdapter;
import com.rsos.muxpilot.utils.ShellUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements ScriptAdapter.OnScriptActionListener {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ImageButton btnAddScript;
    private ImageButton btnRefresh;

    private CardView cardRootMissing;
    private CardView cardTermuxMissing;
    private CardView cardInvalidConfig;
    private TextView tvInvalidConfigMessage;
    private MaterialButton btnViewConfigHelp;

    private LinearLayout layoutEmptyState;
    private RecyclerView recyclerViewScripts;

    private ScriptAdapter adapter;
    private final List<ScriptItem> scriptItemList = new ArrayList<>();

    private String termuxUid = null;
    private boolean isPromptingInit = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupListeners();
        runStartupChecks();
    }

    private void initViews() {
        btnAddScript = findViewById(R.id.btnAddScript);
        btnRefresh = findViewById(R.id.btnRefresh);

        cardRootMissing = findViewById(R.id.cardRootMissing);
        cardTermuxMissing = findViewById(R.id.cardTermuxMissing);
        cardInvalidConfig = findViewById(R.id.cardInvalidConfig);
        tvInvalidConfigMessage = findViewById(R.id.tvInvalidConfigMessage);
        btnViewConfigHelp = findViewById(R.id.btnViewConfigHelp);

        layoutEmptyState = findViewById(R.id.layoutEmptyState);
        recyclerViewScripts = findViewById(R.id.recyclerViewScripts);

        recyclerViewScripts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ScriptAdapter(scriptItemList, this);
        recyclerViewScripts.setAdapter(adapter);
    }

    private void setupListeners() {
        btnRefresh.setOnClickListener(v -> runStartupChecks());
        btnAddScript.setOnClickListener(v -> showEditScriptDialog(null));

        btnViewConfigHelp.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(ConfigManager.CONFIG_HELP_URL));
            try {
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "Unable to open link in browser", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void runStartupChecks() {
        executor.execute(() -> {
            boolean hasRoot = ShellUtils.checkRootAccess();
            android.util.Log.d("MainActivity", "runStartupChecks: hasRoot=" + hasRoot);
            if (!hasRoot) {
                mainHandler.post(() -> showState(State.ROOT_MISSING, null));
                return;
            }

            boolean hasTermux = ShellUtils.isTermuxInstalled(MainActivity.this);
            termuxUid = ShellUtils.getTermuxUid(MainActivity.this);
            android.util.Log.d("MainActivity", "runStartupChecks: hasTermux=" + hasTermux + ", termuxUid=" + termuxUid);

            if (!hasTermux || termuxUid == null) {
                mainHandler.post(() -> showState(State.TERMUX_MISSING, null));
                return;
            }

            boolean utilsDirExists = ConfigManager.isUtilsDirPresent();
            android.util.Log.d("MainActivity", "runStartupChecks: utilsDirExists=" + utilsDirExists);

            if (!utilsDirExists) {
                mainHandler.post(() -> {
                    if (!isPromptingInit) {
                        isPromptingInit = true;
                        showInitDirectoryDialog();
                    }
                });
                return;
            }

            ConfigManager.ParseResult parseResult = ConfigManager.readAndValidateConfig();
            if (!parseResult.isValidFormat) {
                mainHandler.post(() -> showState(State.INVALID_CONFIG, parseResult.errorMessage));
                return;
            }

            List<ScriptItem> validEntries = ConfigManager.filterValidEntries(parseResult.items);
            mainHandler.post(() -> {
                scriptItemList.clear();
                scriptItemList.addAll(validEntries);
                adapter.notifyDataSetChanged();

                if (validEntries.isEmpty()) {
                    showState(State.EMPTY_LIST, null);
                } else {
                    showState(State.VALID_ITEMS, null);
                }
            });
        });
    }

    private void showInitDirectoryDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Initialize termux-utils")
                .setMessage("No termux-utils directory was found at ~/termux-utils.\n\nWould you like to create a new directory and config.yaml?")
                .setCancelable(false)
                .setPositiveButton("Yes", (dialog, which) -> {
                    isPromptingInit = false;
                    executor.execute(() -> {
                        boolean created = ConfigManager.initializeTermuxUtilsDirectory(termuxUid);
                        mainHandler.post(() -> {
                            if (created) {
                                Toast.makeText(MainActivity.this, "Initialized termux-utils directory with config.yaml", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(MainActivity.this, "Failed to initialize directory", Toast.LENGTH_LONG).show();
                            }
                            runStartupChecks();
                        });
                    });
                })
                .show();
    }

    private enum State {
        ROOT_MISSING,
        TERMUX_MISSING,
        INVALID_CONFIG,
        EMPTY_LIST,
        VALID_ITEMS
    }

    private void showState(State state, String errorMessage) {
        cardRootMissing.setVisibility(View.GONE);
        cardTermuxMissing.setVisibility(View.GONE);
        cardInvalidConfig.setVisibility(View.GONE);
        layoutEmptyState.setVisibility(View.GONE);
        recyclerViewScripts.setVisibility(View.GONE);

        btnAddScript.setEnabled(state != State.ROOT_MISSING && state != State.TERMUX_MISSING);

        switch (state) {
            case ROOT_MISSING:
                cardRootMissing.setVisibility(View.VISIBLE);
                break;
            case TERMUX_MISSING:
                cardTermuxMissing.setVisibility(View.VISIBLE);
                break;
            case INVALID_CONFIG:
                cardInvalidConfig.setVisibility(View.VISIBLE);
                if (errorMessage != null && !errorMessage.isEmpty()) {
                    tvInvalidConfigMessage.setText(errorMessage);
                } else {
                    tvInvalidConfigMessage.setText(ConfigManager.INVALID_CONFIG_MESSAGE);
                }
                break;
            case EMPTY_LIST:
                layoutEmptyState.setVisibility(View.VISIBLE);
                break;
            case VALID_ITEMS:
                recyclerViewScripts.setVisibility(View.VISIBLE);
                break;
        }
    }

    @Override
    public void onRunNow(ScriptItem item, int position) {
        item.setLastRunStatus("Running...");
        adapter.notifyItemChanged(position);

        executor.execute(() -> {
            ShellUtils.CommandResult result = ShellUtils.executeScriptAsTermux(
                    termuxUid, item.getUtilityName(), item.getScriptName(), item.getLogPath());

            String timeStr = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
            String status = result.isSuccess() ? "Success (exit 0) at " + timeStr : "Failed (exit " + result.exitCode + ") at " + timeStr;

            mainHandler.post(() -> {
                item.setLastRunStatus(status);
                adapter.notifyItemChanged(position);
            });
        });
    }

    @Override
    public void onBootPersistentToggled(ScriptItem item, boolean isChecked, int position) {
        executor.execute(() -> {
            boolean success = ConfigManager.updateBootPersistent(item, isChecked, termuxUid);
            mainHandler.post(() -> {
                if (!success) {
                    Toast.makeText(MainActivity.this, "Failed to update config.yaml", Toast.LENGTH_SHORT).show();
                    item.setBootPersistent(!isChecked);
                    adapter.notifyItemChanged(position);
                }
            });
        });
    }

    @Override
    public void onViewLog(ScriptItem item) {
        showLogViewerDialog(item);
    }

    @Override
    public void onEditConfig(ScriptItem item, int position) {
        showEditScriptDialog(item);
    }

    private void showEditScriptDialog(ScriptItem existingItem) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_script, null);
        TextView tvEditDialogTitle = view.findViewById(R.id.tvEditDialogTitle);
        TextInputEditText etUtilityName = view.findViewById(R.id.etUtilityName);
        TextInputEditText etScriptName = view.findViewById(R.id.etScriptName);
        TextInputEditText etLogPath = view.findViewById(R.id.etLogPath);
        SwitchMaterial switchOnBootEdit = view.findViewById(R.id.switchOnBootEdit);
        MaterialButton btnDeleteScript = view.findViewById(R.id.btnDeleteScript);
        MaterialButton btnCancelEdit = view.findViewById(R.id.btnCancelEdit);
        MaterialButton btnSaveEdit = view.findViewById(R.id.btnSaveEdit);

        boolean isEditing = existingItem != null;
        if (isEditing) {
            tvEditDialogTitle.setText("Edit Script Config");
            etUtilityName.setText(existingItem.getUtilityName());
            etScriptName.setText(existingItem.getScriptName());
            etLogPath.setText(existingItem.getLogPath());
            switchOnBootEdit.setChecked(existingItem.isBootPersistent());
            btnDeleteScript.setVisibility(View.VISIBLE);
        } else {
            tvEditDialogTitle.setText("Add Script Config");
            etLogPath.setText("/data/data/com.termux/files/home/logs/script.log");
            btnDeleteScript.setVisibility(View.GONE);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        btnCancelEdit.setOnClickListener(v -> dialog.dismiss());

        btnDeleteScript.setOnClickListener(v -> {
            if (isEditing) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Delete Configuration?")
                        .setMessage("Are you sure you want to remove the script configuration for '" + existingItem.getUtilityName() + "/" + existingItem.getScriptName() + "' from config.yaml?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (confirmDialog, which) -> {
                            executor.execute(() -> {
                                boolean success = ConfigManager.deleteScriptItemConfig(existingItem, termuxUid);
                                mainHandler.post(() -> {
                                    dialog.dismiss();
                                    if (success) {
                                        Toast.makeText(MainActivity.this, "Script config removed from config.yaml", Toast.LENGTH_SHORT).show();
                                    } else {
                                        Toast.makeText(MainActivity.this, "Failed to remove script config", Toast.LENGTH_SHORT).show();
                                    }
                                    runStartupChecks();
                                });
                            });
                        })
                        .show();
            }
        });

        btnSaveEdit.setOnClickListener(v -> {
            String utilName = etUtilityName.getText() != null ? etUtilityName.getText().toString().trim() : "";
            String scriptName = etScriptName.getText() != null ? etScriptName.getText().toString().trim() : "";
            String logPath = etLogPath.getText() != null ? etLogPath.getText().toString().trim() : "";
            boolean onBoot = switchOnBootEdit.isChecked();

            if (utilName.isEmpty() || scriptName.isEmpty()) {
                Toast.makeText(MainActivity.this, "Utility Name and Script Filename are required", Toast.LENGTH_SHORT).show();
                return;
            }

            ScriptItem newItem = new ScriptItem(utilName, scriptName, onBoot, logPath);

            executor.execute(() -> {
                boolean success;
                if (isEditing) {
                    success = ConfigManager.updateScriptItemConfig(existingItem, newItem, termuxUid);
                } else {
                    success = ConfigManager.addScriptItemConfig(newItem, termuxUid);
                }

                mainHandler.post(() -> {
                    dialog.dismiss();
                    if (success) {
                        Toast.makeText(MainActivity.this, "config.yaml updated successfully", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(MainActivity.this, "Failed to save changes to config.yaml", Toast.LENGTH_SHORT).show();
                    }
                    runStartupChecks();
                });
            });
        });

        dialog.show();
    }

    private void showLogViewerDialog(ScriptItem item) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_log_viewer, null);
        TextView tvLogTitle = dialogView.findViewById(R.id.tvLogTitle);
        TextView tvLogSubPath = dialogView.findViewById(R.id.tvLogSubPath);
        TextView tvLogContent = dialogView.findViewById(R.id.tvLogContent);
        MaterialButton btnClearLog = dialogView.findViewById(R.id.btnClearLog);
        MaterialButton btnRefreshLog = dialogView.findViewById(R.id.btnRefreshLog);
        MaterialButton btnCloseLog = dialogView.findViewById(R.id.btnCloseLog);

        tvLogTitle.setText("Log: " + item.getUtilityName() + "/" + item.getScriptName());
        tvLogSubPath.setText(item.getLogPath());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        Runnable loadLogs = () -> executor.execute(() -> {
            String logs = ShellUtils.readLogFile(item.getLogPath());
            mainHandler.post(() -> {
                if (logs.isEmpty()) {
                    tvLogContent.setText("(Log file is empty)");
                } else {
                    tvLogContent.setText(logs);
                }
            });
        });

        btnRefreshLog.setOnClickListener(v -> loadLogs.run());

        btnClearLog.setOnClickListener(v -> executor.execute(() -> {
            String logPath = ShellUtils.resolveLogPath(item.getLogPath());
            ShellUtils.executeCommand("echo '' > \"" + logPath + "\"");
            loadLogs.run();
        }));

        btnCloseLog.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
        loadLogs.run();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
