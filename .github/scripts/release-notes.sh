#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 JoanComasFdz
# SPDX-License-Identifier: GPL-3.0-only
#
# Prints the release notes of a tag: a title, then its feat, fix, perf and bump commits since the previous release, in
# the Morphe repo's words. Each note starts with "BaconReader and BaconReader Premium:" in place of the commit's scope, as Morphe's
# do: Morphe Manager shows an app only the notes that name it (patcher-specific-release.md). Commits scoped e2e or
# site change nothing in the apps and are left out, and so is a commit whose files were all gone by the release, such as
# a patch added then folded into another one.
#
# The title is Morphe's too, "## [0.1.37](<compare link>) (<date>)": Reseam puts its "Add to Reseam Manager" link after
# the notes' first line.
#
#   .github/scripts/release-notes.sh v0.1.37 > notes.md

set -euo pipefail

tag="$1"
repo_url="${GITHUB_SERVER_URL:-https://github.com}/${GITHUB_REPOSITORY:-JoanComasFdz/baconreader-reseam-patches}"
previous="$(git describe --tags --abbrev=0 --match 'v*' --exclude '*-*' --exclude "$tag" "$tag" 2>/dev/null || true)"
range="${previous:+$previous..}$tag"

# The commits as "type<TAB>scope<TAB>subject<TAB>hash", newest first.
commits="$(git log --no-merges --format='%s%x09%H' "$range" |
  sed -nE 's/^([a-z]+)(\(([^)]*)\))?!?: (.*)\t([0-9a-f]+)$/\1\t\3\t\4\t\5/p')"

# Leaves out a commit that added files none of which the tag still has.
shipped() {
  local added file
  added="$(git diff-tree --no-commit-id --name-only --diff-filter=A -r "$1")"
  [ -z "$added" ] && return 0
  while IFS= read -r file; do
    git cat-file -e "$tag:$file" 2> /dev/null && return 0
  done <<< "$added"
  return 1
}
# The hash is each line's last field: read would merge the empty scope's two tabs.
kept=""
while IFS= read -r line; do
  [ -n "$line" ] || continue
  shipped "${line##*$'\t'}" && kept+="$line"$'\n'
done <<< "$commits"
commits="$kept"

section() {
  local title="$1" types="$2" lines
  lines="$(printf '%s\n' "$commits" |
    awk -F'\t' -v types="$types" -v url="$repo_url" '
      $1 != "" && index(" " types " ", " " $1 " ") && $2 != "e2e" && $2 != "site" {
        printf "* BaconReader and BaconReader Premium: %s ([%s](%s/commit/%s))\n", $3, substr($4, 1, 7), url, $4
      }')"
  [ -n "$lines" ] && printf '### %s\n\n%s\n\n' "$title" "$lines"
  return 0
}

notes="$(
  section '🐛 Bug Fixes' 'fix'
  section '✨ New Features' 'feat'
  section '🚀 Updated App Support' 'bump'
  section '🔧 Improvements' 'perf'
)"

if [ -z "$notes" ]; then
  # A release of reseam-update.yml, or of changes outside the apps.
  reseam="$(printf '%s\n' "$commits" | awk -F'\t' '$1 == "chore" && $3 ~ /^build with Reseam / { print $3; exit }')"
  notes="No changes to the patches${reseam:+: built${reseam#build}}."
fi

version="${tag#v}"
title="## [$version]($repo_url/compare/${previous:-$tag}...$tag) ($(git log -1 --format=%cs "$tag"))"
[ -n "$previous" ] || title="## $version ($(git log -1 --format=%cs "$tag"))"
printf '%s\n\n%s\n' "$title" "$notes"
