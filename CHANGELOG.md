# Changelog

All notable changes to MT Dev Kit are documented here. Format based on
[Keep a Changelog](https://keepachangelog.com/); versioning follows SemVer.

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
