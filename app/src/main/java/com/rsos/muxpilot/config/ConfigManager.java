package com.rsos.muxpilot.config;

import android.util.Log;

import com.rsos.muxpilot.model.ScriptItem;
import com.rsos.muxpilot.utils.ShellUtils;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ConfigManager {

    private static final String TAG = "ConfigManager";

    public static final String CONFIG_HELP_URL = "https://github.com/RohitSingh-04/mux-pilot/docs/config-yaml-setup.md";
    public static final String INVALID_CONFIG_MESSAGE = "Invalid config file. Set config file correctly; if required help, go to https://github.com/RohitSingh-04/mux-pilot/docs/config-yaml-setup.md";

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
        String initialYamlContent = INITIAL_YAML_HEADER;
        String escapedYaml = initialYamlContent.replace("'", "'\\''");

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
            return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
        }

        try {
            Yaml yaml = new Yaml();
            Object loaded = yaml.load(yamlContent);
            if (loaded == null) {
                return new ParseResult(true, null, new ArrayList<>());
            }
            if (!(loaded instanceof List)) {
                return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
            }

            List<?> list = (List<?>) loaded;
            List<ScriptItem> items = new ArrayList<>();

            for (Object itemObj : list) {
                if (!(itemObj instanceof Map)) {
                    return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
                }
                Map<?, ?> map = (Map<?, ?>) itemObj;
                if (!map.containsKey("utility name") || !map.containsKey("script") ||
                        !map.containsKey("boot_persistent") || !map.containsKey("logs")) {
                    return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
                }

                Object utilityObj = map.get("utility name");
                Object scriptObj = map.get("script");
                Object bootObj = map.get("boot_persistent");
                Object logsObj = map.get("logs");

                if (utilityObj == null || scriptObj == null || bootObj == null || logsObj == null) {
                    return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
                }

                String utilityName = String.valueOf(utilityObj).trim();
                String scriptName = String.valueOf(scriptObj).trim();
                boolean bootPersistent;
                if (bootObj instanceof Boolean) {
                    bootPersistent = (Boolean) bootObj;
                } else {
                    bootPersistent = Boolean.parseBoolean(String.valueOf(bootObj).trim());
                }
                String logs = String.valueOf(logsObj).trim();

                if (utilityName.isEmpty() || scriptName.isEmpty()) {
                    return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
                }

                items.add(new ScriptItem(utilityName, scriptName, bootPersistent, logs));
            }

            return new ParseResult(true, null, items);
        } catch (Exception e) {
            Log.e(TAG, "YAML parsing failed", e);
            return new ParseResult(false, INVALID_CONFIG_MESSAGE, new ArrayList<>());
        }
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
            boolean dirExists = ShellUtils.checkDirectoryExists(item.getResolvedUtilityDirPath());
            boolean scriptExists = ShellUtils.checkFileExists(item.getResolvedScriptPath());
            if (dirExists && scriptExists) {
                validItems.add(item);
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
            if (targetItem.getUtilityName().equals(item.getUtilityName()) &&
                    targetItem.getScriptName().equals(item.getScriptName())) {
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
            if (oldItem.getUtilityName().equals(item.getUtilityName()) &&
                    oldItem.getScriptName().equals(item.getScriptName())) {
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
            if (!(item.getUtilityName().equals(i.getUtilityName()) &&
                    item.getScriptName().equals(i.getScriptName()))) {
                updatedList.add(i);
            }
        }

        return writeYamlConfig(updatedList, termuxUid);
    }
}
