<!-- SPDX-FileCopyrightText: 2026 JoanComasFdz -->
<!-- SPDX-License-Identifier: GPL-3.0-only -->

# Patcher-specific: release (Reseam)

## Branches and pull requests

- Work branches from `main`; PRs go to `main`.
- A commit's type doesn't release anything: releases are started by hand.

## Releases

`.github/workflows/release.yml`, from the Reseam template, builds and signs the bundle and publishes it with its `patches.json` on a GitHub release, for a `v*` tag.

- **Signing key:** the repository secret `BUNDLE_SIGNING_KEY_B64` (`base64 -w0 ~/.reseam/bundle-signing.key`). A bundle signed with another key asks every user to trust it again.
- **Before a release, update Reseam.** Check Reseam Manager for an update and install it, then run Actions → Reseam update → Run workflow and wait for it to end. When there is a newer Reseam, it releases the last release again, built with it, and merges that into `main` ("Reseam updates"); then release `main`'s own changes, with the version after that one. A bundle built with an older Reseam doesn't load in an updated Reseam Manager: it says the bundle is "made for an older version of Reseam".
- **Release:** Actions → release → Run workflow, on `main`, with the new version, such as `v0.1.2`. It tags `main`, then releases. Or push the tag: `git tag v0.1.2 && git push origin v0.1.2`. Cloud sessions can't push tags; with GitHub access, start the workflow with the workflow dispatch API.
- `scripts/publish.sh` does both from a throwaway Docker container, and creates the key on the first run (the `docker run` command is at its top). It keeps the key in `./keys`; back that folder up.

Users add the bundle to Reseam Manager with this link, then check the signing key it shows against the one in the README:

```text
https://reseam.app/add/?url=https%3A%2F%2Fgithub.com%2FJoanComasFdz%2Fbaconreader-reseam-patches
```

### Release notes

`.github/scripts/release-notes.sh` writes them, for the release on GitHub and its entry in `patches.json`, which
Reseam Manager shows: the `fix`, `feat`, `bump` and `perf` commits since the previous release, under the Morphe
repo's headings and in its words. Each note starts with "BaconReader and BaconReader Premium:" in place of the
commit's scope, as Morphe's do: Morphe Manager shows an app only the notes that name it. Commits scoped `e2e` or `site`
are left out, and so is a commit whose added files are all gone by the release (a patch added, then folded into another
one). The notes start with Morphe's title, `## [0.1.37](<compare link>) (<date>)`: Reseam puts its "Add to Reseam
Manager" link after their first line. A release with none of these commits says "No changes to the patches", and why
when `reseam-update.yml` made it.
The earlier releases keep their lists of every commit.

## Reseam updates

While Reseam is on 0.x, Reseam Manager loads only bundles built with its own minor version, so a new Reseam breaks the published bundle until it's rebuilt. `.github/workflows/reseam-update.yml` checks for one every hour, at 17 minutes past, or on Actions → Reseam update → Run workflow. GitHub starts scheduled runs late and skips some (on Nov 12, 2026 it ran a few times a day), so a new Reseam can break the bundle for hours: run it by hand when Reseam Manager updates. When there is a newer `app.reseam.workspace` plugin with its CLI, it:

1. Takes the last release, not `main`: `main`'s unreleased changes wait for their own release. Puts the new version in its `settings.gradle.kts` and README badge. Its `.github` becomes `main`'s: GitHub refuses the workflow's tag when its workflows differ from `main`'s.
2. Builds the bundle with it and patches the clean BaconReader Premium 6.1.4 APK with every patch (`--preset all`). It stops unless the run ends with `skipped=0` and `failed=0`.
3. Commits and tags that as the next patch version, such as `v0.1.3`, and runs the release workflow on the tag.
4. Merges the tag into `main`, so the next release is built with the new Reseam too. `main`'s own changes were not patched with it: the next PR's "Bundle check" only builds them.

When it stops, GitHub emails the failed run, and the bundle needs a fix by hand. If only the last step failed, the release is out: merge its tag into `main` by hand. It needs, once:

- The repository secret `CLEAN_APK_URL`: a private download link to the clean APK, never a public one.
- Pushes to main from GitHub Actions. If main is protected, let `github-actions[bot]` bypass the rule.
