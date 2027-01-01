#!/usr/bin/env bash
# Собрать файлы релиза из готового установщика. Публикация описана в docs/GITHUB.md.
set -euo pipefail
root="$(cd "$(dirname "$0")" && pwd)"
node "$root/launcher/build/release.cjs" "$@"
