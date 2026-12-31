#!/usr/bin/env bash
# De app mag nooit internet krijgen, ook niet via een bibliotheek.
set -euo pipefail
if grep -nE 'uses-permission[^>]*(INTERNET|ACCESS_NETWORK_STATE)' "$1"; then echo "FOUT: internetrecht in $1"; exit 1; fi
echo "Geen internetrecht in $1"
