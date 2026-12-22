#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
DEST="${1:-$HOME/Ghost_Alpha17_Red_Core_RC7}"
if [[ ! -f "$DEST/red_runtime.py" ]]; then echo "RC7-ydintä ei löydy: $DEST" >&2; exit 1; fi
if ss -lntH 'sport = :8788' | grep -q .; then echo 'Pysäytä nykyinen mobile_demo.py hallitusti ennen asennusta.' >&2; exit 1; fi
backup="$DEST/mobile-backup-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$backup"
for f in mobile_gateway.py mobile_demo.py test_mobile_gateway.py; do
  if [[ -f "$DEST/$f" ]]; then cp -a "$DEST/$f" "$backup/"; fi
  install -m 644 "pc/$f" "$DEST/$f"
done
printf 'L5-tiedostot asennettu. Varmuuskopio: %s\n' "$backup"
