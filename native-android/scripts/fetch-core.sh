#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p vendor/notices
if [ ! -d vendor/mgba/.git ]; then
  git clone --depth 1 --branch 0.10.5 https://github.com/mgba-emu/mgba.git vendor/mgba
fi
git -C vendor/mgba checkout --detach 0.10.5
git -C vendor/mgba rev-parse HEAD | tee vendor/notices/mgba-commit.txt
cp vendor/mgba/LICENSE vendor/notices/mgba-LICENSE.txt
printf 'mGBA 0.10.5, MPL-2.0. Source: https://github.com/mgba-emu/mgba/tree/0.10.5\n' > vendor/notices/NOTICE.txt
