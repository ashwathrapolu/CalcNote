#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
font=app/src/main/assets/font/manrope_variable.ttf
mkdir -p "$(dirname "$font")"
if [[ $# -gt 0 ]]; then
  unzip -p "$1" buckwheat-master/app/src/main/assets/font/manrope_variable.ttf > "$font.tmp"
else
  curl --fail --location --retry 3 --silent --show-error 'https://raw.githubusercontent.com/danilkinkin/buckwheat/4b60102db5293059aadb7be22bf6390ae4b345a7/app/src/main/assets/font/manrope_variable.ttf' -o "$font.tmp"
fi
actual=$(shasum -a 256 "$font.tmp" | awk '{print $1}')
if [[ "$actual" != 7cc6d79a1f733d7560c0dd4e1541304e8b4fadbfb13e1b624061f57e71335859 ]]; then
  rm -f "$font.tmp"; echo 'Unexpected font checksum' >&2; exit 1
fi
mv "$font.tmp" "$font"
