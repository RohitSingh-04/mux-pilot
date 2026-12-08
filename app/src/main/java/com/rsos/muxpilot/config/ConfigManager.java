package com.rsos.muxpilot.config;

import android.util.Log;

import com.rsos.muxpilot.model.ScriptItem;
import com.rsos.muxpilot.utils.ShellUtils;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ConfigManager {

    private static final String TAG = "ConfigManager";

    public static final String CONFIG_HELP_URL = "https://github.com/RohitSingh-04/mux-pilot/blob/main/docs/config-yaml-setup.md";
    public static final String INVALID_CONFIG_MESSAGE = "Invalid config file. Set config file correctly; if required help, go to https://github.com/RohitSingh-04/mux-pilot/blob/main/docs/config-yaml-setup.md";

    public static final String INITIAL_YAML_HEADER =
            "# ==============================================================================\n" +
            "# MuxPilot Configuration File (config.yaml)\n" +
            "# Path: /data/data/com.termux/files/home/termux-utils/config.yaml\n" +
            "# ==============================================================================\n" +
            "#\n" +
            "# SCHEMA DEFINITION:\n" +
            "# Each script utility entry is defined as a YAML list item (- ...) with 4 keys:\n" +
            "#\n" +
            "#   1. utility name     : String  - Subfolder name inside ~/termux-utils/\n" +
            "#   2. script           : String  - Executable script filename (e.g. script.sh)\n" +
            "#   3. boot_persistent  : Boolean - Set to 'true' to run automatically on boot\n" +
            "#   4. logs             : String  - Path to the log file\n" +
            "#\n" +
            "# EXAMPLE CONFIGURATION (Uncomment and edit to add multiple apps):\n" +
            "#\n" +
            "# - utility name: \"App1\"\n" +
            "#   script: \"script.sh\"\n" +
            "#   boot_persistent: true\n" +
            "#   logs: \"/data/data/com.termux/files/home/logs/app1.log\"\n" +
            "#\n" +
            "# - utility name: \"App2\"\n" +
            "#   script: \"scriptxy.sh\"\n" +
            "#   boot_persistent: false\n" +
            "#   logs: \"logs/app2.log\"\n" +
            "#\n" +
            "# ==============================================================================\n\n";

    public static class ParseResult {
        public final boolean isValidFormat;
        public final String errorMessage;
        public final List<ScriptItem> items;

        public ParseResult(boolean isValidFormat, String errorMessage, List<ScriptItem> items) {
            this.isValidFormat = isValidFormat;
            this.errorMessage = errorMessage;
            this.items = items;
        }
    }

    public static boolean isUtilsDirPresent() {
        return ShellUtils.checkDirectoryExists(ShellUtils.TERMUX_UTILS_PATH);
    }

    public static boolean initializeTermuxUtilsDirectory(String termuxUid) {
        String uidGroup = (termuxUid != null && !termuxUid.isEmpty()) ? termuxUid + ":" + termuxUid : "";
        String escapedYaml = INITIAL_YAML_HEADER.replace("'", "'\\''");

        StringBuilder sb = new StringBuilder();
        sb.append("mkdir -p \"").append(ShellUtils.TERMUX_UTILS_PATH).append("\"");
        sb.append(" && echo '").append(escapedYaml).append("' > \"").append(ShellUtils.CONFIG_YAML_PATH).append("\"");
        if (!uidGroup.isEmpty()) {
            sb.append(" && chown -R ").append(uidGroup).append(" \"").append(ShellUtils.TERMUX_UTILS_PATH).append("\"");
        }
        sb.append(" && chmod 0755 \"").append(ShellUtils.TERMUX_UTILS_PATH).append("\"");
        sb.append(" && chmod 0644 \"").append(ShellUtils.CONFIG_YAML_PATH).append("\"");

        ShellUtils.CommandResult result = ShellUtils.executeCommand(sb.toString());
        return result.isSuccess();
    }

    public static ParseResult parseConfigYaml(String yamlContent) {
        if (yamlContent == null) {
            return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
        }
        String trimmed = yamlContent.trim();
        if (trimmed.isEmpty()) {
            return new ParseResult(true, null, new ArrayList<>());
        }

        try {
            Yaml yaml = new Yaml();
            Iterable<Object> loadedDocuments = yaml.loadAll(yamlContent);
            List<ScriptItem> items = new ArrayList<>();

            for (Object doc : loadedDocuments) {
                if (doc == null) continue;

                if (doc instanceof List) {
                    List<?> list = (List<?>) doc;
                    for (Object itemObj : list) {
                        ScriptItem scriptItem = parseSingleMapObject(itemObj);
                        if (scriptItem != null) {
                            items.add(scriptItem);
                        }
                    }
                } else if (doc instanceof Map) {
                    ScriptItem scriptItem = parseSingleMapObject(doc);
                    if (scriptItem != null) {
                        items.add(scriptItem);
                    }
                }
            }

            if (items.isEmpty()) {
                String contentWithoutComments = yamlContent.replaceAll("(?m)^\\s*#.*$", "").trim();
                if (!contentWithoutComments.isEmpty() && !contentWithoutComments.equals("[]")) {
                    return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
                }
            }

            return new ParseResult(true, null, items);
        } catch (Exception e) {
            Log.e(TAG, "YAML parsing failed", e);
            return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
        }
    }

    private static ScriptItem parseSingleMapObject(Object itemObj) {
        if (!(itemObj instanceof Map)) return null;
        Map<?, ?> map = (Map<?, ?>) itemObj;

        String utilityName = null;
        String scriptName = null;
        Boolean bootPersistent = null;
        String logs = null;

        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null) continue;
            String keyStr = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.US).replace(" ", "").replace("_", "");
            Object val = entry.getValue();

            if (keyStr.contains("utility")) {
                utilityName = val != null ? String.valueOf(val).trim() : "";
            } else if (keyStr.contains("script")) {
                scriptName = val != null ? String.valueOf(val).trim() : "";
            } else if (keyStr.contains("boot") || keyStr.contains("persistent")) {
                if (val instanceof Boolean) {
                    bootPersistent = (Boolean) val;
                } else if (val != null) {
                    bootPersistent = Boolean.parseBoolean(String.valueOf(val).trim());
                }
            } else if (keyStr.contains("log")) {
                logs = val != null ? String.valueOf(val).trim() : "";
            }
        }

        if (utilityName == null || scriptName == null || utilityName.isEmpty() || scriptName.isEmpty()) {
            return null;
        }

        if (bootPersistent == null) {
            bootPersistent = false;
        }
        if (logs == null) {
            logs = "/data/data/com.termux/files/home/logs/" + utilityName.toLowerCase(Locale.US) + ".log";
        }

        return new ScriptItem(utilityName, scriptName, bootPersistent, logs);
    }

    public static ParseResult readAndValidateConfig() {
        if (ShellUtils.checkFileExists(ShellUtils.CONFIG_YAML_PATH)) {
            ShellUtils.CommandResult result = ShellUtils.executeCommand("cat \"" + ShellUtils.CONFIG_YAML_PATH + "\"");
            if (!result.isSuccess()) {
                return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
            }
            return parseConfigYaml(result.stdout);
        }

        String legacyJsonPath = ShellUtils.TERMUX_UTILS_PATH + "/config.json";
        if (ShellUtils.checkFileExists(legacyJsonPath)) {
            ShellUtils.CommandResult result = ShellUtils.executeCommand("cat \"" + legacyJsonPath + "\"");
            if (result.isSuccess()) {
                ParseResult legacyResult = parseConfigYaml(result.stdout);
                if (legacyResult.isValidFormat) {
                    writeYamlConfig(legacyResult.items, null);
                    return legacyResult;
                }
            }
        }

        return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
    }

    public static List<ScriptItem> filterValidEntries(List<ScriptItem> items) {
        List<ScriptItem> validItems = new ArrayList<>();
        if (items == null) return validItems;

        for (ScriptItem item : items) {
            boolean dirExists = ShellUtils.checkDirectoryExists(item.getResolvedUtilityDirPath()) ||
                    ShellUtils.checkDirectoryExists("/data/user/0/com.termux/files/home/termux-utils/" + item.getUtilityName());
            boolean scriptExists = ShellUtils.checkFileExists(item.getResolvedScriptPath()) ||
                    ShellUtils.checkFileExists("/data/user/0/com.termux/files/home/termux-utils/" + item.getUtilityName() + "/" + item.getScriptName());

            if (dirExists && scriptExists) {
                validItems.add(item);
            } else {
                Log.w(TAG, "filterValidEntries: Skipping item '" + item.getUtilityName() + "/" + item.getScriptName() + "' because dirExists=" + dirExists + ", scriptExists=" + scriptExists);
            }
        }
        return validItems;
    }

    private static boolean writeYamlConfig(List<ScriptItem> items, String termuxUid) {
        try {
            List<Map<String, Object>> yamlList = new ArrayList<>();
            for (ScriptItem item : items) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("utility name", item.getUtilityName());
                map.put("script", item.getScriptName());
                map.put("boot_persistent", item.isBootPersistent());
                map.put("logs", item.getLogPath());
                yamlList.add(map);
            }

            DumperOptions options = new DumperOptions();
            options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            options.setPrettyFlow(true);
            Yaml yaml = new Yaml(options);

            String dumpedYaml = yaml.dump(yamlList);
            String fullYamlContent = INITIAL_YAML_HEADER + dumpedYaml;
            String escapedYaml = fullYamlContent.replace("'", "'\\''");

            String uidGroup = (termuxUid != null && !termuxUid.isEmpty()) ? termuxUid + ":" + termuxUid : "";
            StringBuilder sb = new StringBuilder();
            sb.append("echo '").append(escapedYaml).append("' > \"").append(ShellUtils.CONFIG_YAML_PATH).append("\"");
            if (!uidGroup.isEmpty()) {
                sb.append(" && chown ").append(uidGroup).append(" \"").append(ShellUtils.CONFIG_YAML_PATH).append("\"");
            }
            sb.append(" && chmod 0644 \"").append(ShellUtils.CONFIG_YAML_PATH).append("\"");

            ShellUtils.CommandResult writeRes = ShellUtils.executeCommand(sb.toString());
            return writeRes.isSuccess();
        } catch (Exception e) {
            Log.e(TAG, "Error writing config.yaml", e);
            return false;
        }
    }

    public static boolean updateBootPersistent(ScriptItem targetItem, boolean newBootPersistent, String termuxUid) {
        ParseResult readResult = readAndValidateConfig();
        if (!readResult.isValidFormat) return false;

        List<ScriptItem> items = readResult.items;
        for (ScriptItem item : items) {
            if (targetItem.getUtilityName().equalsIgnoreCase(item.getUtilityName()) &&
                    targetItem.getScriptName().equalsIgnoreCase(item.getScriptName())) {
                item.setBootPersistent(newBootPersistent);
            }
        }

        boolean success = writeYamlConfig(items, termuxUid);
        if (success) {
            targetItem.setBootPersistent(newBootPersistent);
        }
        return success;
    }

    public static boolean updateScriptItemConfig(ScriptItem oldItem, ScriptItem newItem, String termuxUid) {
        ParseResult readResult = readAndValidateConfig();
        if (!readResult.isValidFormat) return false;

        List<ScriptItem> items = readResult.items;
        List<ScriptItem> updatedList = new ArrayList<>();
        for (ScriptItem item : items) {
            if (oldItem.getUtilityName().equalsIgnoreCase(item.getUtilityName()) &&
                    oldItem.getScriptName().equalsIgnoreCase(item.getScriptName())) {
                updatedList.add(newItem);
            } else {
                updatedList.add(item);
            }
        }

        return writeYamlConfig(updatedList, termuxUid);
    }

    public static boolean addScriptItemConfig(ScriptItem newItem, String termuxUid) {
        ParseResult readResult = readAndValidateConfig();
        List<ScriptItem> items = readResult.isValidFormat ? readResult.items : new ArrayList<>();
        items.add(newItem);
        return writeYamlConfig(items, termuxUid);
    }

    public static boolean deleteScriptItemConfig(ScriptItem item, String termuxUid) {
        ParseResult readResult = readAndValidateConfig();
        if (!readResult.isValidFormat) return false;

        List<ScriptItem> items = readResult.items;
        List<ScriptItem> updatedList = new ArrayList<>();
        for (ScriptItem i : items) {
            if (!(item.getUtilityName().equalsIgnoreCase(i.getUtilityName()) &&
                    item.getScriptName().equalsIgnoreCase(i.getScriptName()))) {
                updatedList.add(i);
            }
        }

        return writeYamlConfig(updatedList, termuxUid);
    }
}
