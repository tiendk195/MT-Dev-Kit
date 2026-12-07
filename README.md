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

## Install

1. Download `mt-devkit-online.apk` from [Releases](../../releases).
2. Allow installing from your browser/file manager, then install.
3. First launch downloads the Linux runtime bundles (network required).

> ARM64 (arm64-v8a) devices, Android 9 (API 28) or newer.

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

## Credits & license

- Forked from [Mobile Harness](https://github.com/techjarves/Mobile-Harness) by
  Tech Jarves — thank you for an outstanding open-source project.
- Licensed under the [MIT License](LICENSE); the upstream copyright notice is retained.
- "Claude" and "Claude Code" are trademarks of Anthropic, PBC; the CLI is downloaded
  from Anthropic's official endpoints and remains governed by its own license terms.
- Bundled typefaces: Space Grotesk, Inter, and JetBrains Mono, each under the
  SIL Open Font License 1.1.
