package com.rsos.muxpilot.utils;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class ShellUtils {

    private static final String TAG = "ShellUtils";
    public static final String TERMUX_PACKAGE_NAME = "com.termux";
    public static final String TERMUX_HOME_PATH = "/data/data/com.termux/files/home";
    public static final String TERMUX_USR_BIN_PATH = "/data/data/com.termux/files/usr/bin";
    public static final String TERMUX_UTILS_PATH = "/data/data/com.termux/files/home/termux-utils";
    public static final String CONFIG_YAML_PATH = "/data/data/com.termux/files/home/termux-utils/config.yaml";

    private static volatile Boolean supportsMountMaster = null;

    public static class CommandResult {
        public final int exitCode;
        public final String stdout;
        public final String stderr;

        public CommandResult(int exitCode, String stdout, String stderr) {
            this.exitCode = exitCode;
            this.stdout = stdout;
            this.stderr = stderr;
        }

        public boolean isSuccess() {
            return exitCode == 0;
        }
    }

    public static CommandResult executeCommand(String command) {
        if (supportsMountMaster != Boolean.FALSE) {
            CommandResult res = runProcess(new String[]{"su", "--mount-master", "-c", command});
            if (res.isSuccess() || !isMountMasterFlagUnsupported(res)) {
                if (res.isSuccess()) {
                    supportsMountMaster = Boolean.TRUE;
                }
                return res;
            }
            supportsMountMaster = Boolean.FALSE;
        }
        return runProcess(new String[]{"su", "-c", command});
    }

    private static boolean isMountMasterFlagUnsupported(CommandResult res) {
        String err = res.stderr.toLowerCase(Locale.US);
        return err.contains("mount-master") || err.contains("unknown option")
                || err.contains("unrecognized option") || err.contains("invalid option")
                || err.contains("usage: su");
    }

    private static CommandResult runProcess(String[] cmdArray) {
        Process process = null;
        ExecutorService executor = null;
        try {
            process = Runtime.getRuntime().exec(cmdArray);

            final StringBuilder stdoutBuilder = new StringBuilder();
            final StringBuilder stderrBuilder = new StringBuilder();

            final Process proc = process;
            executor = Executors.newFixedThreadPool(2);

            Future<?> stdoutFuture = executor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stdoutBuilder.append(line).append("\n");
                    }
                } catch (Exception ignored) {
                }
            });

            Future<?> stderrFuture = executor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stderrBuilder.append(line).append("\n");
                    }
                } catch (Exception ignored) {
                }
            });

            boolean finished = process.waitFor(15, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                executor.shutdownNow();
                return new CommandResult(-1, stdoutBuilder.toString().trim(), "Timed out");
            }

            try {
                stdoutFuture.get(2, TimeUnit.SECONDS);
                stderrFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
            executor.shutdown();

            int exitCode = process.exitValue();
            return new CommandResult(exitCode, stdoutBuilder.toString().trim(), stderrBuilder.toString().trim());
        } catch (Exception e) {
            if (process != null) {
                process.destroyForcibly();
            }
            if (executor != null) {
                executor.shutdownNow();
            }
            return new CommandResult(-1, "", e.getMessage());
        }
    }

    public static boolean checkRootAccess() {
        CommandResult result = executeCommand("id");
        return result.isSuccess() && (result.stdout.contains("uid=0") || result.stdout.contains("root"));
    }

    public static String getTermuxUid(Context context) {
        int uid = -1;
        if (context != null) {
            try {
                ApplicationInfo appInfo = context.getPackageManager().getApplicationInfo(TERMUX_PACKAGE_NAME, 0);
                if (appInfo.uid > 0) {
                    uid = appInfo.uid;
                }
            } catch (Exception ignored) {
            }
        }

        if (uid <= 0) {
            CommandResult pmRes = executeCommand("pm list packages -U | grep " + TERMUX_PACKAGE_NAME);
            if (pmRes.isSuccess() && pmRes.stdout.contains("uid:")) {
                uid = parseUidFromOutput(pmRes.stdout, "uid:");
            }
        }

        if (uid <= 0) {
            CommandResult dumpsysRes = executeCommand("dumpsys package " + TERMUX_PACKAGE_NAME + " | grep -E 'userId=|appId='");
            if (dumpsysRes.isSuccess() && !dumpsysRes.stdout.isEmpty()) {
                uid = parseUidFromOutput(dumpsysRes.stdout, "userId=");
                if (uid <= 0) {
                    uid = parseUidFromOutput(dumpsysRes.stdout, "appId=");
                }
            }
        }

        if (uid <= 0) {
            CommandResult statRes = executeCommand("stat -c %u /data/data/" + TERMUX_PACKAGE_NAME + " 2>/dev/null || stat -c %u /data/user/0/" + TERMUX_PACKAGE_NAME);
            if (statRes.isSuccess() && !statRes.stdout.isEmpty()) {
                try {
                    uid = Integer.parseInt(statRes.stdout.trim());
                } catch (Exception ignored) {
                }
            }
        }

        return uid > 0 ? String.valueOf(uid) : null;
    }

    private static int parseUidFromOutput(String out, String prefix) {
        try {
            int idx = out.indexOf(prefix);
            if (idx != -1) {
                String sub = out.substring(idx + prefix.length()).trim();
                int end = 0;
                while (end < sub.length() && Character.isDigit(sub.charAt(end))) {
                    end++;
                }
                if (end > 0) {
                    return Integer.parseInt(sub.substring(0, end));
                }
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    public static boolean isTermuxInstalled(Context context) {
        boolean isInstalled = false;

        if (context != null) {
            try {
                context.getPackageManager().getPackageInfo(TERMUX_PACKAGE_NAME, 0);
                isInstalled = true;
            } catch (Exception ignored) {
            }
        }

        if (!isInstalled) {
            CommandResult pmPathRes = executeCommand("pm path " + TERMUX_PACKAGE_NAME);
            if (pmPathRes.isSuccess() && pmPathRes.stdout.contains("package:")) {
                isInstalled = true;
            }
        }

        if (!isInstalled) {
            CommandResult dirCheck = executeCommand("[ -d /data/data/" + TERMUX_PACKAGE_NAME + " ] || [ -d /data/user/0/" + TERMUX_PACKAGE_NAME + " ] && echo 1");
            isInstalled = "1".equals(dirCheck.stdout.trim());
        }

        if (!isInstalled) {
            return false;
        }

        CommandResult initCheck = executeCommand(
                "if [ -d /data/data/" + TERMUX_PACKAGE_NAME + "/files/usr/bin ] && [ -n \"$(ls -A /data/data/" + TERMUX_PACKAGE_NAME + "/files/usr/bin 2>/dev/null)\" ]; then echo 1; " +
                "elif [ -d /data/user/0/" + TERMUX_PACKAGE_NAME + "/files/usr/bin ] && [ -n \"$(ls -A /data/user/0/" + TERMUX_PACKAGE_NAME + "/files/usr/bin 2>/dev/null)\" ]; then echo 1; fi"
        );
        return "1".equals(initCheck.stdout.trim());
    }

    public static boolean checkDirectoryExists(String dirPath) {
        CommandResult result = executeCommand("[ -d \"" + dirPath + "\" ] && echo 1");
        return "1".equals(result.stdout.trim());
    }

    public static boolean checkFileExists(String filePath) {
        CommandResult result = executeCommand("[ -f \"" + filePath + "\" ] && echo 1");
        return "1".equals(result.stdout.trim());
    }

    public static String resolveLogPath(String rawLogPath) {
        if (rawLogPath == null || rawLogPath.trim().isEmpty()) {
            return TERMUX_HOME_PATH + "/logs/default.log";
        }
        String trimmed = rawLogPath.trim();
        if (trimmed.startsWith("/")) {
            return trimmed;
        }
        return TERMUX_HOME_PATH + "/" + trimmed;
    }

    public static void ensureLogFileExists(String rawLogPath, String termuxUid) {
        String logPath = resolveLogPath(rawLogPath);
        int lastSlash = logPath.lastIndexOf('/');
        if (lastSlash > 0) {
            String parentDir = logPath.substring(0, lastSlash);
            String uidGroup = (termuxUid != null && !termuxUid.isEmpty()) ? termuxUid + ":" + termuxUid : "";

            StringBuilder sb = new StringBuilder();
            sb.append("mkdir -p \"").append(parentDir).append("\" && touch \"").append(logPath).append("\"");
            if (!uidGroup.isEmpty()) {
                sb.append(" && chown -R ").append(uidGroup).append(" \"").append(parentDir).append("\" 2>/dev/null");
            }
            sb.append(" && chmod 0644 \"").append(logPath).append("\" 2>/dev/null");

            executeCommand(sb.toString());
        }
    }

    public static CommandResult executeScriptAsTermux(String termuxUidStr, String utilityName, String scriptName, String rawLogPath) {
        ensureLogFileExists(rawLogPath, termuxUidStr);
        String logPath = resolveLogPath(rawLogPath);
        String scriptDir = TERMUX_UTILS_PATH + "/" + utilityName;

        int termuxUid = -1;
        try {
            if (termuxUidStr != null && !termuxUidStr.isEmpty()) {
                termuxUid = Integer.parseInt(termuxUidStr);
            }
        } catch (Exception ignored) {
        }

        String marker = "__MUXPILOT_CMD_" + System.nanoTime() + "__";
        String uidArg = String.valueOf(termuxUid);

        StringBuilder scriptBuilder = new StringBuilder();
        scriptBuilder.append("if [ -d /data/data/com.termux/files/usr ]; then\n")
                .append("  PREFIX=/data/data/com.termux/files/usr\n")
                .append("  HOME=/data/data/com.termux/files/home\n")
                .append("elif [ -d /data/user/0/com.termux/files/usr ]; then\n")
                .append("  PREFIX=/data/user/0/com.termux/files/usr\n")
                .append("  HOME=/data/user/0/com.termux/files/home\n")
                .append("else\n")
                .append("  PREFIX=/data/data/com.termux/files/usr\n")
                .append("  HOME=/data/data/com.termux/files/home\n")
                .append("fi\n")
                .append("TMPDIR=\"$PREFIX/tmp\"\n")
                .append("mkdir -p \"$TMPDIR\" \"$HOME\" \"").append(scriptDir).append("\"\n");

        if (termuxUid > 0) {
            scriptBuilder.append("chown ").append(uidArg).append(":").append(uidArg)
                    .append(" \"$TMPDIR\" \"$HOME\" \"").append(scriptDir).append("\" 2>/dev/null || true\n");
        }

        String runnerCmd = "cd \"" + scriptDir + "\" && chmod +x \"" + scriptName + "\" 2>/dev/null; ./" + scriptName + " >> \"" + logPath + "\" 2>&1";

        scriptBuilder.append("SCRIPT_FILE=\"$TMPDIR/.muxpilot_cmd_$$.sh\"\n")
                .append("{\n")
                .append("  printf 'export PREFIX=%s\\nexport HOME=%s\\n' \"$PREFIX\" \"$HOME\"\n")
                .append("  cat <<'").append(marker).append("'\n")
                .append("export PATH=\"$PREFIX/bin:$PREFIX/bin/applets:/system/bin:/system/xbin:$PATH\"\n")
                .append("export LD_LIBRARY_PATH=\"$PREFIX/lib:${LD_LIBRARY_PATH:-}\"\n")
                .append("if [ -r \"$PREFIX/lib/libtermux-exec.so\" ]; then\n")
                .append("  export LD_PRELOAD=\"$PREFIX/lib/libtermux-exec.so\"\n")
                .append("fi\n")
                .append("if [ -r \"$PREFIX/etc/tls/cert.pem\" ]; then\n")
                .append("  export SSL_CERT_FILE=\"$PREFIX/etc/tls/cert.pem\"\n")
                .append("fi\n")
                .append("export TMPDIR=\"$PREFIX/tmp\"\n")
                .append("export TERM=xterm-256color\n")
                .append(runnerCmd).append("\n")
                .append(marker).append("\n")
                .append("} > \"$SCRIPT_FILE\"\n")
                .append("chmod 700 \"$SCRIPT_FILE\" 2>/dev/null || true\n");

        if (termuxUid > 0) {
            scriptBuilder.append("chown ").append(uidArg).append(":").append(uidArg)
                    .append(" \"$SCRIPT_FILE\" 2>/dev/null || true\n");
        }

        scriptBuilder.append("SHELL_BIN=/system/bin/sh\n")
                .append("if [ -x \"$PREFIX/bin/sh\" ]; then SHELL_BIN=\"$PREFIX/bin/sh\"; fi\n");

        if (termuxUid > 0) {
            scriptBuilder.append("if su -g ").append(uidArg).append(" -G 3003 ").append(uidArg).append(" -c true 2>/dev/null; then\n")
                    .append("  su -g ").append(uidArg).append(" -G 3003 ").append(uidArg).append(" -c \"$SHELL_BIN $SCRIPT_FILE\"\n")
                    .append("elif su ").append(uidArg).append(" -c true 2>/dev/null; then\n")
                    .append("  su ").append(uidArg).append(" -c \"$SHELL_BIN $SCRIPT_FILE\"\n")
                    .append("else\n")
                    .append("  \"$SHELL_BIN\" \"$SCRIPT_FILE\"\n")
                    .append("fi\n");
        } else {
            scriptBuilder.append("\"$SHELL_BIN\" \"$SCRIPT_FILE\"\n");
        }

        scriptBuilder.append("RC=$?\n")
                .append("rm -f \"$SCRIPT_FILE\" 2>/dev/null || true\n")
        .append("exit $RC");

        return executeCommand(scriptBuilder.toString());
    }

    public static String readLogFile(String rawLogPath) {
        String logPath = resolveLogPath(rawLogPath);
        CommandResult result = executeCommand("cat \"" + logPath + "\"");
        if (result.isSuccess()) {
            return result.stdout;
        }
        return "Unable to read log file: " + result.stderr;
    }
}
