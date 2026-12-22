#!/bin/sh
# Lokale CI -- MUSS vor jedem Commit+Push grün sein (Regel smilez, 13.12.2026:
# "Commits werden gebündelt und erst nach einem grünen lokalen CI-Lauf gepusht").
#
# Baut KEINE APK: aapt2 der Android-Build-Tools ist x86_64, diese Sandbox ist
# aarch64. Die APK baut GitHub Actions danach (zweite Prüfung).
#
# Reihenfolge:
#   1. ci/pruefen.py  -- XML, i18n-Parität, Icons, Keystore, Version
#   2. repo-hygiene   -- check-secrets.sh --history
#   3. Gradle-Konfiguration (--offline :app:tasks), falls Gradle + SDK da sind
#      (fängt Skriptfehler in build.gradle.kts vor dem Push)
# Exitcode 0 = grün; alles andere = nicht pushen.
set -eu

HIER=$(cd "$(dirname "$0")" && pwd)
REPO=$(cd "$HIER/.." && pwd)

echo "=== 1. ci/pruefen.py ==="
python3 "$HIER/pruefen.py" "$REPO"

echo
echo "=== 2. repo-hygiene ==="
HYG=${REPO_HYGIENE:-/var/minis/skills/repo-hygiene/scripts/check-secrets.sh}
if [ ! -f "$HYG" ]; then
  echo "FEHLER: repo-hygiene nicht gefunden: $HYG" >&2
  exit 2
fi
sh "$HYG" "$REPO" --history

echo
echo "=== 3. Java-Kompilierpruefung (javac) ==="
python3 "$HIER/javac_pruefen.py" "$REPO"

echo
echo "=== 4. Gradle-Konfiguration ==="
GRADLE=${GRADLE:-}
if [ -z "$GRADLE" ]; then
  GRADLE=$(command -v gradle 2>/dev/null || true)
fi
if [ -z "$GRADLE" ] && [ -x /opt/gradle-8.9/bin/gradle ]; then
  GRADLE=/opt/gradle-8.9/bin/gradle
fi
if [ -n "$GRADLE" ] && [ -n "${ANDROID_HOME:-}" ]; then
  (cd "$REPO/android" && unset HTTP_PROXY HTTPS_PROXY http_proxy https_proxy ALL_PROXY; \
   "$GRADLE" --no-daemon --offline --quiet :app:tasks >/dev/null) \
    && echo "  ok    build.gradle.kts konfiguriert (--offline :app:tasks)" \
    || { echo "  FEHLER Gradle-Konfiguration" >&2; exit 1; }
else
  echo "  uebersprungen (gradle oder ANDROID_HOME fehlt)"
fi

echo
echo "LOKALE CI: GRUEN"
