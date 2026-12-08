# MuxPilot

**MuxPilot** is a lightweight, root-powered Android manager designed to orchestrate, execute, monitor, and automate Termux environment scripts with seamless boot persistence.

---

## 📱 Application Screenshots

| Main Script Dashboard | Edit Config Dialog | Log Output Viewer |
| :---: | :---: | :---: |
| <img src="docs/images/main_screen.png" width="240" alt="Main Dashboard"/> | <img src="docs/images/edit_config_dialog.png" width="240" alt="Edit Config Dialog"/> | <img src="docs/images/log_viewer_dialog.png" width="240" alt="Log Viewer Dialog"/> |

---

## 🌟 Key Features

- **Sequential Environment Gates:** Automatic startup checks for Root access (`su --mount-master` / `su 0`) and Termux installation/initialization (`com.termux`).
- **YAML Configuration (`config.yaml`):** Human-readable YAML configuration file located at `~/termux-utils/config.yaml` featuring auto-generated header comments, schema definitions, and usage examples.
- **Dynamic Filesystem Filtering:** Automatically validates that both the utility subfolder (`~/termux-utils/<utility name>/`) and script file (`<script>`) exist before showing entries in the UI.
- **Isolated Termux Script Runner:** Executes scripts directly inside Termux user space using Termux UID credentials with pre-configured environment variables (`HOME`, `PREFIX`, `PATH`, `LD_LIBRARY_PATH`, `LD_PRELOAD`, `SSL_CERT_FILE`, and network group `3003`).
- **Per-Script Boot Persistence:** Direct Boot aware receiver (`android:directBootAware="true"`) that launches persistent scripts (`boot_persistent: true`) automatically across device boots (`LOCKED_BOOT_COMPLETED`, `BOOT_COMPLETED`, `QUICKBOOT_POWERON`, `MY_PACKAGE_REPLACED`).
- **Log Auto-Creation & Viewer:** Automatically creates log parent directories and files with proper Termux user permissions (`chown -R <uid>:<uid>`). Includes an in-app log viewer dialog with live output, refresh, and log clearing.
- **In-App Config Editor:** Add, update, or remove utility configurations directly from the UI with delete confirmation safety prompts.
- **Material 3 Dark Mode UI:** Fully responsive design supporting light and dark themes with zero button text truncation or wrapping.

---

## 📁 Directory & File Layout

`MuxPilot` reads configuration definitions from:

```text
/data/data/com.termux/files/home/termux-utils/config.yaml
```

### Expected Directory Hierarchy

```text
/data/data/com.termux/files/home/termux-utils/
├── config.yaml
├── App1/
│   └── script.sh
└── App2/
    └── scriptxy.sh
```

---

## ⚙️ `config.yaml` Schema

Each script configuration is defined as an item in a YAML list (`- ...`) with four required keys:

| Key | Type | Description |
| --- | --- | --- |
| `utility name` | `string` | Subfolder name under `~/termux-utils/` (e.g., `App1`) |
| `script` | `string` | Executable `.sh` filename inside `~/termux-utils/<utility name>/` (e.g., `script.sh`) |
| `boot_persistent` | `boolean` | Set to `true` to launch automatically on device boot; `false` otherwise |
| `logs` | `string` | Absolute or relative log file path (e.g., `/data/data/com.termux/files/home/logs/app1.log`) |

### Example `config.yaml`

```yaml
# ==============================================================================
# MuxPilot Configuration File (config.yaml)
# Location: /data/data/com.termux/files/home/termux-utils/config.yaml
# ==============================================================================

- utility name: "App1"
  script: "script.sh"
  boot_persistent: true
  logs: "/data/data/com.termux/files/home/logs/app1.log"

- utility name: "App2"
  script: "scriptxy.sh"
  boot_persistent: false
  logs: "/data/data/com.termux/files/home/logs/app2.log"
```

For more details, see the [Config YAML Setup Guide](docs/config-yaml-setup.md).

---

## 🚀 Getting Started

### Prerequisites

1. **Rooted Android Device:** Android 10+ (API 29+) with Magisk, KernelSU, APatch, or SuperSU.
2. **Termux:** Installed ([com.termux](https://github.com/termux/termux-app)) and initialized.

### Setup Instructions

1. **Install MuxPilot:** Install the built APK onto your Android device.
2. **Grant Root Access:** Upon first launch, grant root superuser access when prompted.
3. **Initialize `termux-utils` Directory:** If `~/termux-utils` does not exist, MuxPilot will offer an automatic initialization dialog that creates the directory and a commented `config.yaml` template.
4. **Add Your Scripts:** Place your script subfolders and `.sh` files under `~/termux-utils/<utility_name>/<script.sh>` or use the in-app **"+" Add Script Config** button to add entries.
5. **Run & Automate:** Use **"Run"** to execute immediately or toggle **"On Boot"** to auto-launch on startup.

---

## 🛠️ Building the Project

To build the APK from source using Gradle:

```bash
# Assemble Debug APK
./gradlew assembleDebug

# Run Unit Tests
./gradlew test
```

---

## 📄 Documentation

- [Config YAML Setup Guide](docs/config-yaml-setup.md)

---

## 📜 License

Distributed under the [MIT License](LICENSE).
