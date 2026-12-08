# `config.yaml` Setup Guide

`MuxPilot` reads utility definitions from:

```text
/data/data/com.termux/files/home/termux-utils/config.yaml
```

---

## 📱 Application Screenshots

| Main Script Dashboard | Edit Config Dialog | Log Output Viewer |
| :---: | :---: | :---: |
| <img src="images/main_screen.png" width="240" alt="Main Dashboard"/> | <img src="images/edit_config_dialog.png" width="240" alt="Edit Config Dialog"/> | <img src="images/log_viewer_dialog.png" width="240" alt="Log Viewer Dialog"/> |

---

## Expected Directory Layout

```text
~/termux-utils/
├── config.yaml
├── App1/
│   └── script.sh
└── App2/
    └── scriptxy.sh
```

## Schema Format

`config.yaml` must be a YAML **list** (`- ...`) of maps. Each entry requires these four keys:

| Key | Type | Description |
| --- | --- | --- |
| `utility name` | `string` | Subfolder name under `~/termux-utils/` |
| `script` | `string` | Executable `.sh` filename inside `~/termux-utils/<utility name>/` |
| `boot_persistent` | `boolean` (`true` / `false`) | Whether the script launches automatically on device boot |
| `logs` | `string` | Path to the log file where script output is written (created automatically if missing) |

## Example `config.yaml`

```yaml
# MuxPilot Configuration
- utility name: "App1"
  script: "script.sh"
  boot_persistent: true
  logs: "/data/data/com.termux/files/home/logs/app1.log"

- utility name: "App2"
  script: "scriptxy.sh"
  boot_persistent: false
  logs: "/data/data/com.termux/files/home/logs/app2.log"
```

## Rules & Behavior

1. **Empty List:** Valid and accepted. When created automatically on first setup, `config.yaml` starts with commented schema instructions.
2. **Invalid YAML or Schema:** If the file is not valid YAML, is not a list, or has missing/wrongly typed keys (`utility name`, `script`, `boot_persistent`, `logs`), `MuxPilot` flags it as an invalid config file.
3. **Missing Directory or Script:** An entry appears in the UI only if both `~/termux-utils/<utility name>/` and `~/termux-utils/<utility name>/<script>` exist.
4. **Log File Creation:** If the log file specified in `logs` does not exist, `MuxPilot` creates its parent directory and log file automatically.
