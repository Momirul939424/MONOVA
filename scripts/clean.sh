#!/usr/bin/env bash
set -u
cd "$(dirname "$0")/.."
rm -rf build app/build engine/build .gradle app/.cxx
echo "Cleaned build outputs."
