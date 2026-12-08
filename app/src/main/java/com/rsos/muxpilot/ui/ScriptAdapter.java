package com.rsos.muxpilot.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.rsos.muxpilot.R;
import com.rsos.muxpilot.model.ScriptItem;

import java.util.List;

public class ScriptAdapter extends RecyclerView.Adapter<ScriptAdapter.ScriptViewHolder> {

    public interface OnScriptActionListener {
        void onRunNow(ScriptItem item, int position);
        void onBootPersistentToggled(ScriptItem item, boolean isChecked, int position);
        void onViewLog(ScriptItem item);
        void onEditConfig(ScriptItem item, int position);
    }

    private final List<ScriptItem> items;
    private final OnScriptActionListener listener;

    public ScriptAdapter(List<ScriptItem> items, OnScriptActionListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ScriptViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_script, parent, false);
        return new ScriptViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ScriptViewHolder holder, int position) {
        ScriptItem item = items.get(position);
        holder.bind(item, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ScriptViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvUtilityName;
        private final TextView tvScriptName;
        private final TextView tvScriptPath;
        private final TextView tvLogPath;
        private final TextView tvLastRunStatus;
        private final SwitchMaterial switchOnBoot;
        private final MaterialButton btnRunScript;
        private final MaterialButton btnEditConfig;
        private final MaterialButton btnViewLog;

        public ScriptViewHolder(@NonNull View itemView) {
            super(itemView);
            tvUtilityName = itemView.findViewById(R.id.tvUtilityName);
            tvScriptName = itemView.findViewById(R.id.tvScriptName);
            tvScriptPath = itemView.findViewById(R.id.tvScriptPath);
            tvLogPath = itemView.findViewById(R.id.tvLogPath);
            tvLastRunStatus = itemView.findViewById(R.id.tvLastRunStatus);
            switchOnBoot = itemView.findViewById(R.id.switchOnBoot);
            btnRunScript = itemView.findViewById(R.id.btnRunScript);
            btnEditConfig = itemView.findViewById(R.id.btnEditConfig);
            btnViewLog = itemView.findViewById(R.id.btnViewLog);
        }

        public void bind(ScriptItem item, OnScriptActionListener listener) {
            tvUtilityName.setText(item.getUtilityName());
            tvScriptName.setText(item.getScriptName());
            tvScriptPath.setText("Path: " + item.getResolvedScriptPath());
            tvLogPath.setText("Logs: " + item.getLogPath());
            tvLastRunStatus.setText("Status: " + item.getLastRunStatus());

            switchOnBoot.setOnCheckedChangeListener(null);
            switchOnBoot.setChecked(item.isBootPersistent());
            switchOnBoot.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (listener != null) {
                    int pos = getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        listener.onBootPersistentToggled(item, isChecked, pos);
                    }
                }
            });

            btnRunScript.setOnClickListener(v -> {
                if (listener != null) {
                    int pos = getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        listener.onRunNow(item, pos);
                    }
                }
            });

            btnEditConfig.setOnClickListener(v -> {
                if (listener != null) {
                    int pos = getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        listener.onEditConfig(item, pos);
                    }
                }
            });

            btnViewLog.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onViewLog(item);
                }
            });
        }
    }
}
