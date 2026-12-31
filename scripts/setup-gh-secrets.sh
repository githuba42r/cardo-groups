#!/bin/bash
# Create the GitHub Actions secrets the release workflow needs for signing the APK.
#
#   scripts/setup-gh-secrets.sh [path/to/keystore.properties] [owner/repo]
#
# Defaults: ~/tank/Android/Keystores/CardoGroups/keystore.properties, and the repo of the
# "origin" remote. keystore.properties holds storeFile (absolute path to the .jks), storePassword,
# keyAlias and keyPassword.
#
# Authentication: gh reads the token from GH_TOKEN (or GITHUB_TOKEN) in the environment. The
# token needs permission to write repository secrets (classic: "repo"; fine-grained:
# "Secrets: read and write"). Secret values are sent to gh on stdin and never printed.
set -euo pipefail

PROPS=${1:-$HOME/tank/Android/Keystores/CardoGroups/keystore.properties}
REPO=${2:-}

command -v gh >/dev/null || { echo "setup-gh-secrets: gh is not installed" >&2; exit 1; }
if [[ -z "${GH_TOKEN:-}" && -z "${GITHUB_TOKEN:-}" ]]; then
    echo "setup-gh-secrets: set GH_TOKEN (or GITHUB_TOKEN) in the environment" >&2
    exit 1
fi
[[ -f "$PROPS" ]] || { echo "setup-gh-secrets: $PROPS not found" >&2; exit 1; }

if [[ -z "$REPO" ]]; then
    url=$(git -C "$(dirname "$0")/.." remote get-url origin)
    REPO=$(sed -E 's#^(git@github.com:|https://github.com/)##; s#\.git$##' <<<"$url")
fi

prop() { # key
    local line
    line=$(grep -E "^$1=" "$PROPS" | head -1) || true
    [[ -n "$line" ]] || { echo "setup-gh-secrets: $1 missing in $PROPS" >&2; exit 1; }
    printf '%s' "${line#*=}"
}

STORE_FILE=$(prop storeFile)
[[ -f "$STORE_FILE" ]] || { echo "setup-gh-secrets: keystore $STORE_FILE not found" >&2; exit 1; }

echo "Setting signing secrets on $REPO"
base64 -w0 "$STORE_FILE" | gh secret set KEYSTORE_BASE64 --repo "$REPO"
prop storePassword | gh secret set KEYSTORE_PASSWORD --repo "$REPO"
prop keyAlias | gh secret set KEY_ALIAS --repo "$REPO"
prop keyPassword | gh secret set KEY_PASSWORD --repo "$REPO"

gh secret list --repo "$REPO"
