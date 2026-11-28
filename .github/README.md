# GitHub repository configuration

This directory contains GitHub-native project automation and contribution configuration.

## Workflows

| Workflow | Purpose | How it runs |
| --- | --- | --- |
| [build.yml](workflows/build.yml) | Runs regression checks and builds a release APK | Push / pull request on configured branches, or manual dispatch |
| [android-debug.yml](workflows/android-debug.yml) | Builds and uploads a debug APK | Relevant app, audio or Gradle source changes, or manual dispatch |
| [release.yml](workflows/release.yml) | Builds, verifies and publishes the signed APK release set | Manual dispatch only |
| [play-store-aab.yml](workflows/play-store-aab.yml) | Builds and verifies the signed Play Store AAB | Manual dispatch only |
| [privacy-pages.yml](workflows/privacy-pages.yml) | Publishes the privacy policy to GitHub Pages | Privacy policy or workflow changes, or manual dispatch |

Release publishing and Play Store bundle generation are intentionally manual. A normal source push must never create a public release or submit an app bundle by accident.

## Contribution configuration

- [ISSUE_TEMPLATE/](ISSUE_TEMPLATE/) contains bug-report and feature-request forms.
- [dependabot.yml](dependabot.yml) configures dependency update proposals.
- Archived one-time release marker files are kept under [triggers/archive/](triggers/archive/). They are not active triggers.

## Release process

Follow the [release procedure](../docs/development/RELEASING.md) before starting a release. Never commit signing keys, passwords, API tokens or other repository secrets.
