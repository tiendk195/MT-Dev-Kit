# MT Dev Kit

**The complete autonomous AI development workspace for Android — under the MT brand.**

🌐 **Website:** <https://tiendk195.github.io/MT-Dev-Kit/>

Chat with coding agents, edit projects, run real Linux commands, and preview live web
servers — all directly on your phone, no root required.

MT Dev Kit is a personal rebrand of the open-source
[Mobile Harness](https://github.com/techjarves/Mobile-Harness) project (MIT licensed).
All core features are unchanged; the app identity, theme (Dark Sunset), launcher icon,
and package id (`com.mt.devkit`) are MT's own.

## Features

- **Autonomous agent coding** — Claude Code, DeepSeek Harness, and Antigravity CLI,
  each with an isolated driver, settings, and resumable conversations.
- **Isolated Linux subsystem** — Ubuntu 20.04 ARM64 in PRoot with Node.js, npm, and Git.
- **Instant web preview** — test Vite/Next.js/Express apps in a sandboxed WebView.
- **Keystore-grade encryption** — API keys sealed with Android Keystore AES-256-GCM.
- **On-device Android builds** — build and install APKs without USB or ADB pairing.
- **Persistent project sessions** — files, chat history, and task context survive restarts.

### MT-only additions (v1.1.0+)

- **Full Vietnamese UI** — every interface string localized, plus a 7-step onboarding
  walkthrough (reopen via the 💡 top-bar icon).
- **Theme library** — Sunset, Ocean, Terminal, and Sakura palettes, dark and light.
- **Voice input** — dictate agent prompts, review, then send.
- **App lock** — fingerprint / device-PIN gate when the app is backgrounded.
- **GitHub sign-in** — `gh` becomes the global credential helper: agents clone private
  repos and push over HTTPS.
- **Update notifications with changelog** — failed checks retry after an hour.

## Architecture

```mermaid
flowchart TB
    subgraph UI["UI — Jetpack Compose"]
        VM["MainViewModel"]
        S["AgentScreen · TerminalScreen · Settings"]
    end
    subgraph RT["runtime — Kotlin"]
        D["AgentDriver registry"]
        B1["ClaudeRuntimeBridge"]
        B2["DshRuntimeBridge"]
        B3["AntigravityRuntimeBridge"]
        I["RuntimeInstaller / SetupService"]
        AB["AndroidBuildSupport / AppInstaller"]
    end
    subgraph LINUX["PRoot — Ubuntu 20.04 ARM64"]
        CC["claude-code CLI"]
        DSH["deepseek-harness CLI"]
        AG["antigravity CLI"]
        TL["node · npm · git · gh · python · jdk"]
    end
    S --> VM --> D
    D --> B1 & B2 & B3
    I -->|"download .tar.zst → sha256 → unpack"| LINUX
    D -->|JNI libpocketspawn| LINUX
    AB -->|"gradle build → install APK"| LINUX
```

Runtime bundles are versioned in [`dist/runtime-bundles/manifest.json`](dist/runtime-bundles/manifest.json)
(arm64, minimum API 26, sha256 per bundle).

## Model providers

Provider profiles are data — add, remove, or switch at runtime without touching the project.

| Provider | Protocol | Auth | Notes |
| --- | --- | --- | --- |
| Anthropic | `ANTHROPIC` | API key | Claude Code CLI inside the subsystem |
| Anthropic gateway | `ANTHROPIC_GATEWAY` | API key | Any Anthropic-compatible endpoint |
| Claude account | `CLAUDE_LOGIN` | Claude login | Official OAuth flow |
| OpenRouter | `OPENROUTER` | API key | Routed through `OpenRouterRoutingGateway` |
| DeepSeek | `OPENAI_CHAT` | API key | DeepSeek Harness CLI |
| OpenAI-compatible | `OPENAI_RESPONSES` / `OPENAI_CHAT` | API key | Kimi and other custom endpoints |
| Antigravity | OAuth via CLI | `AntigravityAuthController` | Token stays in the CLI's own home |

All secrets are sealed in the Android Keystore (AES-256-GCM, hardware-backed) by
`ApiKeyVault`. Nothing is sent anywhere except the endpoint you configure.

## Project structure

```
app/src/main/java/com/jarves/mh/     (65 Kotlin files)
├── MainActivity.kt        entry point (FragmentActivity — biometric AppLock)
├── CrashGuard.kt          crash-loop detection → RecoveryScreen
├── backup/                BackupManager · BackupCrypto · BackupService
├── data/                  AppPreferences (all SharedPreferences) · ApiKeyVault
├── model/                 Models.kt — every shared enum/data class
├── network/               ProviderApiClient (streaming) · GitHubClient · LocalNetwork
├── runtime/               the core (20 files):
│   ├── agents             AgentDriver + Claude/Dsh/Antigravity bridges, skills, MCP
│   ├── provisioning       RuntimeInstaller · RuntimeSetupService · RootfsRepair
│   ├── execution          RuntimeExecutionService · NativeSpawnProcess
│   └── android-build      AndroidBuildSupport · AndroidAppInstaller
├── update/                AppUpdater (throttled checks) · UpdateNotifier
└── ui/                    Compose screens, Theme.kt (4 palettes), VoiceInput, Walkthrough

scripts/                  release tooling (make-update-json.py, gen-commit-chart.py)
dist/runtime-bundles/     versioned Linux runtime bundle manifest
docs/                     GitHub Pages site (https://tiendk195.github.io/MT-Dev-Kit/)
.github/workflows/        tag-driven build → signed APK → release → update manifest
```

## System requirements

| | Minimum | Recommended |
| --- | --- | --- |
| **OS** | Android 9.0 (API 28) | Android 13+ |
| **CPU** | 64-bit ARM (arm64-v8a) | 8 cores |
| **RAM** | 4 GB | 8 GB+ |
| **Storage** | 2.5 GB free (base runtime) | 8 GB+ (toolchains and caches) |
| **Network** | Required for setup and model APIs | Wi-Fi for first provisioning |

> Exempt MT Dev Kit from battery optimization if you run long builds — the runtime
> services are foreground services, but aggressive OEM killers still apply.

## Install

1. Download `mt-devkit-online.apk` from [Releases](../../releases).
2. Allow installing from your browser/file manager, then install.
3. First launch downloads the Linux runtime bundles (network required).

## Build from source

GitHub Actions builds automatically on every push to `main` (see
`.github/workflows/build.yml`). The release APK is signed when these repository
secrets are set:

| Secret | Meaning |
| --- | --- |
| `MTK_KEYSTORE_BASE64` | Base64 of the PKCS12 upload keystore |
| `MTK_STORE_PASSWORD` | Keystore password |
| `MTK_KEY_ALIAS` | Key alias (`mtupload`) |
| `MTK_KEY_PASSWORD` | Key password |

Without them the workflow still produces an installable debug APK and an unsigned
release APK. Locally: `./gradlew assembleOnlineRelease` (JDK 17, Android SDK with
NDK 28.2.13676358, submodules checked out).

## Commit activity

![MT Dev Kit commit activity chart](assets/readme/commit-activity.svg)

Regenerate after new commits: `python3 scripts/gen-commit-chart.py`
(reads `git log` + tags, renders the Dark Sunset SVG above).

## Credits & license

- Forked from [Mobile Harness](https://github.com/techjarves/Mobile-Harness) by
  Tech Jarves — thank you for an outstanding open-source project.
- Licensed under the [MIT License](LICENSE); the upstream copyright notice is retained.
- "Claude" and "Claude Code" are trademarks of Anthropic, PBC; the CLI is downloaded
  from Anthropic's official endpoints and remains governed by its own license terms.
