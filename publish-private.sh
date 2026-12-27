#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
repo=skinnie/BoldMail
login=$(gh api user --jq .login) || { echo "Check GitHub connectivity and CLI sign-in."; exit 1; }
test "$login" = skinnie || { echo "Sign in to GitHub CLI as skinnie first."; exit 1; }
if ! gh repo view "$repo" --json visibility >/dev/null; then
    gh repo create "$repo" --private --description 'Native Gmail client for BlackBerry Bold 9900 running OS 7.1'
fi
test "$(gh repo view "$repo" --json visibility --jq .visibility)" = PRIVATE || { echo "Stopped. Private visibility required."; exit 1; }
git -c credential.helper= -c 'credential.helper=!gh auth git-credential' push --atomic "https://github.com/$repo.git" main refs/tags/v0.0.4 refs/tags/v0.1.0
