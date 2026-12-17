#!/usr/bin/env bash
# Lists the commits a release contains, as a Markdown list for its release notes.
#
#   scripts/release-notes.sh <tag>                 commits since the previous v* tag, newest first
#   scripts/release-notes.sh --previous-tag <tag>  only the name of that previous tag, if any
#
# For the first tag there is no previous one, and every commit up to the tag is listed.
set -euo pipefail

if [ "${1:-}" = "--previous-tag" ]; then
    only_previous=true
    shift
else
    only_previous=false
fi

if [ $# -ne 1 ]; then
    sed -n '2,7s/^# \{0,1\}//p' "$0" >&2
    exit 2
fi
tag="$1"

git rev-parse --verify --quiet "$tag^{commit}" > /dev/null || {
    echo "No such tag or commit: $tag" >&2
    exit 1
}

# The nearest v* tag before this one; empty when there is none.
previous="$(git describe --tags --abbrev=0 --match 'v*' "$tag^" 2> /dev/null || true)"

if $only_previous; then
    echo "$previous"
    exit 0
fi

if [ -n "$previous" ]; then
    range="$previous..$tag"
else
    range="$tag"
fi
git log --no-merges --pretty='- %s (%h)' "$range"
