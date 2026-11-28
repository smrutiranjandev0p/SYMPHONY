# Archived workflow trigger markers

This directory preserves one-off marker files formerly kept in the repository root. These files are historical records only; they do not trigger workflows.

Release publishing and Google Play AAB builds are started manually from GitHub Actions using `workflow_dispatch`.

- Release workflow: [release.yml](../workflows/release.yml)
- Play Store AAB workflow: [play-store-aab.yml](../workflows/play-store-aab.yml)

Manual dispatch avoids accidentally publishing an old or duplicate release when archived marker files are reorganised. For a new release, review version metadata and release notes, then run the relevant workflow manually.
