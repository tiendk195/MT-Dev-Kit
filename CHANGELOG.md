# Changelog

All notable changes to MT Dev Kit are documented here. Format based on
[Keep a Changelog](https://keepachangelog.com/); versioning follows SemVer.

## [1.9.1] - 2026-12-17

### Fixed
- OpenCode provider errors, such as reaching the free model usage limit, now show a clear warning in chat instead of a bare "exited with code 1".

## [1.9.0] - 2026-12-17

### Added
- Terminal sessions drawer: switch between the project terminal and the quick terminal from a menu in the terminal header, each session showing its running/idle state.
- Customizable terminal extra keys: choose which helper keys (arrows, Alt, Esc, Ctrl) appear above the keyboard, persisted across launches.
- Approval notifications with Allow/Reject actions, so pending tool approvals can be answered from the notification shade.
- Private Space vault for sensitive files, encrypted with a password-derived key (PBKDF2 + AES-GCM) and stored outside project workspaces.
- Troubleshoot screen in Settings: core/agent/GitHub CLI checks, storage usage, diagnostics, and a log viewer that redacts credentials, tokens, keys, emails, and IPs.
- Chat windowing for very long conversations: the newest messages render first and older ones load in batches, with an anchor that keeps your scroll position.
- Read-aloud (TTS) for assistant replies with sentence highlighting, tap-to-jump, previous/next, and adjustable speed.
- App text size setting (80-130%) applied across the interface.
- Per-agent CLI uninstall from the Agent tab, blocked while an install, update, or task is running.

### Changed
- Composer expand editor for long prompts, a context chip showing the last request's token usage, and a configurable jump-to-bottom button (position and opacity).
- Backup and clone hardening: restored entry caps, and clone URLs pointing at private or loopback hosts are rejected.

## [1.8.1] - 2026-12-16

### Fixed
- Theme palette now switches instantly in the same light/dark mode (palette registry is snapshot state); added the missing ANVIL palette chip in Settings and made fresh installs default to ANVIL.
- Settings update card no longer appears to do nothing when the install permission is missing: it shows guidance, opens the unknown-apps settings, and surfaces download/install errors.

### Added
- OpenCode replies now show per-reply token usage (input, output, cached, time, model) with tap-to-open reply details, matching Claude/DSH replies.

## [1.8.0] - 2026-12-16

### Changed
- Full UI redesign in the ANVIL direction: new graphite + amber default palette, solid accents instead of gradients, sharper corners, and monospace labels for navigation, chips, and metadata.
- Root and workspace navigation are now floating docks with animated active tiles, press-scale feedback, and fade/slide screen transitions; tab icons refreshed (folder, terminal, tune).
- Projects screen rebuilt as a ledger: command-strip quick actions, hairline cards with square icon tiles, and rotating disclosure chevrons.
- Chat rebuilt as ledger bubbles with an amber assistant tick, mono usage stats, and a square composer with sharp send/stop buttons.
- Agent selector is now a 2x2 square grid with a check tick on the active engine; settings accordions use sharp surfaces, square icon tiles, and rotating chevrons.

## [1.7.1] - 2026-12-16

### Added
- OpenCode CLI as a fourth coding agent: installs the glibc build into the guest with a patched ELF interpreter and bundled loader, runs `opencode run --standalone --format json --auto`, streams text/tool events, supports checkpoints with undo/accept, and offers OpenCode's free models with no account or API key needed.

### Changed
- Settings update check now shows a loading spinner while checking, surfaces failures with the reason and a retry path, and records the last-checked time; status transitions crossfade and accordion heights animate.
- Projects tab no longer shows the GitHub/provider status chips or the apply-agent-rules chip.

### Fixed
- OpenCode onboarding screen missing the experimental Material API opt-in.
- ELF interpreter test assertion range in the OpenCode bridge test.

## [1.7.0] - 2026-12-08

### Added
- In-chat model switcher: tap the model chip above the message box to switch the model (and provider) mid-session, for every agent and provider — with per-provider discovery, search, manual model ids, per-agent persistence, an instant re-ping, and a guard against switching while a task runs.

## [1.6.1] - 2026-12-07

### Fixed
- Hardened the app-lock biometric probe behind runCatching so OEM biometric stacks that throw cannot crash the Settings screen while composing the Security section.
- LocaleHelperTest now covers the trimmed three-language set (English, Vietnamese, Chinese) after the unused translations were removed.

## [1.6.0] - 2026-12-07

### Added
- App updates section in Settings: shows the installed version, a "Check for
  updates" button, and when a new release is found — its version, changelog
  highlight, progress, and a "Download & install" button. (The debug update
  channel override stays debug-only.)

### Changed
- Languages trimmed to English, Vietnamese, and Chinese — four unused
  translations removed from the APK and the language picker.
- The Settings scroll crash MT saw on 1.5.1 was the same 16-bit requestCode
  bug; it is fixed since 1.5.2 (ComponentActivity is back).

## [1.5.2] - 2026-12-07

### Fixed
- Crash when opening the file picker ("Can only use lower 16 bits for
  requestCode"): MainActivity is back to ComponentActivity and the app lock
  now uses the framework biometric prompt directly, so the androidx.biometric
  FragmentActivity requirement is gone.

### Added
- Reply usage now reaches DeepSeek Harness sessions through a local
  pass-through usage proxy: requests to custom OpenAI-compatible endpoints
  are forwarded untouched while their usage objects are recorded, so the
  token bar and Reply details work even when the harness does not report
  tokens itself.

## [1.5.1] - 2026-12-07

### Fixed
- Reply stats now work with DeepSeek Harness too: the bridge parses the
  harness protocol's message usage (OpenAI and Anthropic shapes) and emits
  the same token bar and Reply details sheet as Claude Code.

## [1.5.0] - 2026-12-07

### Added
- Reply stats: every agent reply shows input / output / total tokens and
  response time under the bubble; tapping opens a Reply details sheet with
  the model, cache reads, and a per-API-call breakdown (Claude Code agents).
- "Apply AGENTS.md (CI guard)" chip on the home dashboard: writes the CI
  watch-and-fix agent rules into all existing projects that lack the file.
  Usage data is persisted per message.

## [1.4.1] - 2026-12-07

### Added
- AGENTS.md is written into every new project with MT's agent workflow:
  after pushing, the agent watches CI until it passes and fixes any
  failure, commits, and re-pushes without asking again.
- Icon system refresh: outlined icons in the bottom navigation switch to
  filled when selected; quick-action tiles get tinted icon containers;
  web projects show a globe icon; the real GitHub mark appears in the
  home status chip and Settings.

## [1.4.0] - 2026-12-07

### Added
- Rebuilt Projects screen as a home dashboard: greeting, 2×2 quick-action
  grid (quick project, new project, terminal, import ZIP), live GitHub and
  provider status chips, a "Continue" rail of recent projects, and project
  search.
- GitHub connects with a Personal Access Token (AntiGem-style): paste the
  token, it is validated against the GitHub API, stored in the Android
  Keystore, and handed to the official gh CLI — no browser code dance.
  The one-time-code browser flow stays as an alternative.

### Fixed
- Vietnamese rendering: the app now uses a single typeface (Inter, full
  Vietnamese coverage) everywhere instead of mixing three families whose
  glyphs did not all cover Vietnamese.

## [1.3.0] - 2026-12-07

### Added
- New visual identity, "Terminal Sunset": developer-precision geometry
  (tight radii, hairline borders) replacing the soft Material rounding.
- Custom type system: Space Grotesk for titles, Inter for body, JetBrains
  Mono for labels and chips (bundled, OFL licensed).
- Custom bottom navigation with an animated pill indicator and mono labels.
- Projects screen: gradient hero title, gradient primary button, hairline
  project cards. Theme colors, dark/light schemes, and all four palettes keep
  working; every feature is unchanged.

## [1.2.1] - 2026-12-07

### Added
- Update notifications: a system notification with the change list appears
  when a new release is published, and the in-app update dialog now shows the
  changelog for the release.
- Failed update checks retry after an hour instead of being blocked for a day.

### Fixed
- A failed or offline update check no longer suppresses the next check for 24
  hours — this is why new releases could go unnoticed.

## [1.2.0] - 2026-12-07

### Added
- Theme library: Sunset, Ocean, Terminal, and Sakura palettes, each with dark
  and light schemes (Settings → Appearance).
- Voice input in the agent chat: tap the mic, speak, review, then send.
- App lock: optional fingerprint / device-PIN gate when the app is backgrounded
  (Settings → App lock).
- GitHub section in Settings with connection status, sign-in, and disconnect;
  once connected, `gh` becomes the global git credential helper so agent and
  terminal sessions can clone private repositories and push over HTTPS.

## [1.1.0] - 2026-12-06

### Added
- Vietnamese localization — the entire interface is translated (values-vi).
- Onboarding walkthrough: seven step-by-step dialogs shown once after setup,
  including how to connect an AI provider and where to get an API key for
  Anthropic, OpenRouter, DeepSeek, Kimi, Antigravity, and custom endpoints.
  Reopen anytime via the 💡 top-bar icon or Settings → Usage guide.

## [1.0.0] - 2026-12-06

### Added
- MT Dev Kit identity: new name, Dark Sunset theme, MT monogram launcher icon,
  and package id `com.mt.devkit` (installs alongside the original app).
- Automated GitHub Actions build producing signed release APKs from the
  `MTK_*` signing secrets, plus an in-app update manifest per tag.

### Changed
- Rebranded all user-visible strings across the 8 supported languages.

### Inherited
- Everything from [Mobile Harness 1.0.11](https://github.com/techjarves/Mobile-Harness/releases/tag/v1.0.11),
  including Claude Code, DeepSeek Harness, and Antigravity agents, the PRoot
  Ubuntu subsystem, web previews, and on-device Android builds.
