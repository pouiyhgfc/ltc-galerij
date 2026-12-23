#!/usr/bin/env bash
# Haalt de zoekbestanden (model, tekstlezer, woorden, plaatsen) uit de prerelease en controleert ze.
# Ze zijn te groot voor git. Maken: branch zoekmodel, zie docs/zoeken-onderzoek.md
set -euo pipefail
cd "$(dirname "$0")/.."
doel=app/src/main/assets/zoek
versie=$(cat hulp/zoekbestanden.versie)
if [ -d "$doel" ] && (cd "$doel" && sha256sum --quiet -c "$OLDPWD/hulp/zoekbestanden.sha256") 2>/dev/null; then echo "zoekbestanden zijn er al"; exit 0; fi
rm -rf "$doel"; mkdir -p "$doel"
gh release download "$versie" -R "${GITHUB_REPOSITORY:-pouiyhgfc/ltc-galerij}" -D "$doel"
(cd "$doel" && sha256sum --quiet -c "$OLDPWD/hulp/zoekbestanden.sha256")
echo "zoekbestanden $versie staan klaar"
