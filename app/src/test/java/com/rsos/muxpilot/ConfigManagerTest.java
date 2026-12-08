package com.rsos.muxpilot;

import com.rsos.muxpilot.config.ConfigManager;
import com.rsos.muxpilot.model.ScriptItem;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ConfigManagerTest {

    @Test
    public void testParseValidConfigYaml() {
        String validYaml = "# MuxPilot Config\n" +
                "- utility name: \"App1\"\n" +
                "  script: \"script.sh\"\n" +
                "  boot_persistent: true\n" +
                "  logs: \"/data/data/com.termux/files/home/logs/app1.log\"\n" +
                "- utility name: \"App2\"\n" +
                "  script: \"scriptxy.sh\"\n" +
                "  boot_persistent: false\n" +
                "  logs: \"logs/app2.log\"\n";

        ConfigManager.ParseResult result = ConfigManager.parseConfigYaml(validYaml);
        assertTrue(result.isValidFormat);
        assertNotNull(result.items);
        assertEquals(2, result.items.size());

        ScriptItem item1 = result.items.get(0);
        assertEquals("App1", item1.getUtilityName());
        assertEquals("script.sh", item1.getScriptName());
        assertTrue(item1.isBootPersistent());
        assertEquals("/data/data/com.termux/files/home/logs/app1.log", item1.getLogPath());

        ScriptItem item2 = result.items.get(1);
        assertEquals("App2", item2.getUtilityName());
        assertEquals("scriptxy.sh", item2.getScriptName());
        assertFalse(item2.isBootPersistent());
        assertEquals("logs/app2.log", item2.getLogPath());
    }

    @Test
    public void testParseMultipleAppsFlexibleKeys() {
        String multiYaml = "- utility_name: \"App1\"\n" +
                "  script_name: \"script1.sh\"\n" +
                "  bootPersistent: true\n" +
                "  logPath: \"/data/data/com.termux/files/home/logs/app1.log\"\n" +
                "- utility: \"App2\"\n" +
                "  script: \"script2.sh\"\n" +
                "  on_boot: false\n" +
                "  logs: \"/data/data/com.termux/files/home/logs/app2.log\"\n" +
                "- utility: \"App3\"\n" +
                "  script: \"script3.sh\"\n" +
                "  boot: true\n" +
                "  log: \"/data/data/com.termux/files/home/logs/app3.log\"\n";

        ConfigManager.ParseResult result = ConfigManager.parseConfigYaml(multiYaml);
        assertTrue(result.isValidFormat);
        assertNotNull(result.items);
        assertEquals(3, result.items.size());

        assertEquals("App1", result.items.get(0).getUtilityName());
        assertEquals("App2", result.items.get(1).getUtilityName());
        assertEquals("App3", result.items.get(2).getUtilityName());
    }

    @Test
    public void testParseCommentsOnlyYaml() {
        String commentsOnly = ConfigManager.INITIAL_YAML_HEADER;
        ConfigManager.ParseResult result = ConfigManager.parseConfigYaml(commentsOnly);
        assertTrue(result.isValidFormat);
        assertNotNull(result.items);
        assertEquals(0, result.items.size());
    }

    @Test
    public void testParseEmptyYamlArray() {
        String emptyYaml = "# Comments\n[]\n";
        ConfigManager.ParseResult result = ConfigManager.parseConfigYaml(emptyYaml);
        assertTrue(result.isValidFormat);
        assertNotNull(result.items);
        assertEquals(0, result.items.size());
    }

    @Test
    public void testParseInvalidYamlFormat() {
        String invalidYaml = "utility name: \"App1\""; // Map without script or list wrapper
        ConfigManager.ParseResult result = ConfigManager.parseConfigYaml(invalidYaml);
        assertFalse(result.isValidFormat);
        assertEquals(ConfigManager.INVALID_CONFIG_MESSAGE, result.errorMessage);
    }
}
