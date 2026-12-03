#!/usr/bin/env bash
#
# Makes the next release follow the MongoDB driver version (kmongo-dsl 5.15.x is built on the driver 5.15).
#
# release-please bumps the patch version of each release ("versioning": "always-bump-patch"). When the major.minor
# version of the MongoDB driver BOM (`mongodb` in gradle/libs.versions.toml) is not the one of the last release
# (.release-please-manifest.json), the script adds a `Release-As: <major>.<minor>.0` footer to the pull request that
# changed the driver version since this release: release-please reads the BEGIN_COMMIT_OVERRIDE section of the body
# of a merged pull request in place of its commit message, and a Release-As footer sets the version of the release.
#
# Run by release-please.yml before release-please, on each push to main. Nothing is done when the versions match,
# when the override is already there, or when the driver version is lower than the release.
#
# Usage: tools/release-as-driver-version.sh [--dry-run]
# Needs a clone with the release tags, and GH_TOKEN (pull-requests: write) and GITHUB_REPOSITORY (owner/name).

set -euo pipefail

cd "$(dirname "$0")/.."

DRY_RUN=false
if [[ "${1:-}" == "--dry-run" ]]; then
  DRY_RUN=true
fi

DRIVER_VERSION=$(sed -n 's/^mongodb = "\([0-9][0-9.]*\)"$/\1/p' gradle/libs.versions.toml)
RELEASED_VERSION=$(jq -r '."."' .release-please-manifest.json)
if [[ -z "$DRIVER_VERSION" || -z "$RELEASED_VERSION" || "$RELEASED_VERSION" == "null" ]]; then
  echo "::error::Version not found: driver '$DRIVER_VERSION', release '$RELEASED_VERSION'"
  exit 1
fi

DRIVER_MINOR=$(cut -d. -f1,2 <<< "$DRIVER_VERSION")
RELEASED_MINOR=$(cut -d. -f1,2 <<< "$RELEASED_VERSION")
if [[ "$DRIVER_MINOR" == "$RELEASED_MINOR" ]]; then
  echo "The last release ($RELEASED_VERSION) follows the MongoDB driver $DRIVER_VERSION"
  exit 0
fi
if [[ "$(printf '%s\n%s\n' "$DRIVER_MINOR" "$RELEASED_MINOR" | sort -V | tail -n 1)" != "$DRIVER_MINOR" ]]; then
  echo "::warning::The MongoDB driver $DRIVER_VERSION is older than the last release ($RELEASED_VERSION): set the version by hand"
  exit 0
fi
NEXT_VERSION="$DRIVER_MINOR.0"

# The last commit since the release that changed the driver version: its squash merge carries the pull request number
SHA=$(git log -1 --format=%H "v$RELEASED_VERSION..HEAD" -G '^mongodb = ' -- gradle/libs.versions.toml)
if [[ -z "$SHA" ]]; then
  echo "::warning::No commit changed the MongoDB driver version since v$RELEASED_VERSION: set the version by hand"
  exit 0
fi
PR=$(gh api "repos/$GITHUB_REPOSITORY/commits/$SHA/pulls" --jq '.[0].number // empty')
if [[ -z "$PR" ]]; then
  echo "::warning::No pull request for the commit $SHA, which changed the MongoDB driver version: set the version by hand"
  exit 0
fi

BODY=$(gh api "repos/$GITHUB_REPOSITORY/pulls/$PR" --jq '.body // ""')
if [[ "$BODY" == *BEGIN_COMMIT_OVERRIDE* ]]; then
  echo "The pull request #$PR already overrides its commit message"
  exit 0
fi

# The subject of the squash merge commit, which ends with the pull request number
SUBJECT=$(git log -1 --format=%s "$SHA")
NEW_BODY="$BODY

BEGIN_COMMIT_OVERRIDE
$SUBJECT

Release-As: $NEXT_VERSION
END_COMMIT_OVERRIDE"

echo "MongoDB driver $DRIVER_VERSION, last release $RELEASED_VERSION: next release $NEXT_VERSION (pull request #$PR)"
if [[ "$DRY_RUN" == true ]]; then
  echo "Dry run, body not updated:"
  echo "$NEW_BODY"
  exit 0
fi
gh api --method PATCH "repos/$GITHUB_REPOSITORY/pulls/$PR" -f body="$NEW_BODY" --silent
