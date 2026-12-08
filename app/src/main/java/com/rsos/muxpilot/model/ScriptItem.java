package com.rsos.muxpilot.model;

import java.util.Objects;

public class ScriptItem {
    private final String utilityName;
    private final String scriptName;
    private boolean bootPersistent;
    private final String logPath;
    private String lastRunStatus;

    public ScriptItem(String utilityName, String scriptName, boolean bootPersistent, String logPath) {
        this.utilityName = utilityName;
        this.scriptName = scriptName;
        this.bootPersistent = bootPersistent;
        this.logPath = logPath;
        this.lastRunStatus = "Idle";
    }

    public String getUtilityName() {
        return utilityName;
    }

    public String getScriptName() {
        return scriptName;
    }

    public boolean isBootPersistent() {
        return bootPersistent;
    }

    public void setBootPersistent(boolean bootPersistent) {
        this.bootPersistent = bootPersistent;
    }

    public String getLogPath() {
        return logPath;
    }

    public String getLastRunStatus() {
        return lastRunStatus;
    }

    public void setLastRunStatus(String lastRunStatus) {
        this.lastRunStatus = lastRunStatus;
    }

    public String getResolvedScriptPath() {
        return "/data/data/com.termux/files/home/termux-utils/" + utilityName + "/" + scriptName;
    }

    public String getResolvedUtilityDirPath() {
        return "/data/data/com.termux/files/home/termux-utils/" + utilityName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScriptItem that = (ScriptItem) o;
        return Objects.equals(utilityName, that.utilityName) &&
                Objects.equals(scriptName, that.scriptName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(utilityName, scriptName);
    }
}
