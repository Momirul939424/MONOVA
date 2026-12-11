#!/data/data/com.termux/files/usr/bin/bash
# One-time Termux setup (safe to re-run).
set -e
if ! command -v pkg >/dev/null 2>&1; then echo "This script is meant for Termux (pkg not found)."; exit 1; fi
pkg update -y && pkg upgrade -y
pkg install -y git unzip zip curl wget nano openjdk-17 python
[ -d "$HOME/storage" ] || { echo "Requesting storage access (tap Allow)..."; termux-setup-storage || true; }
echo "Java: $(java -version 2>&1 | head -1)"
echo "Setup done. Next: ./scripts/check-environment.sh"
