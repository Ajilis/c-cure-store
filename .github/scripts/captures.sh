#!/usr/bin/env bash
# Parcourt l'application sur l'émulateur et enregistre des captures d'écran dans captures/.
# Chaque étape est « au mieux » : un échec est consigné dans captures/journal.txt sans arrêter la suite.
set -u
PKG=io.github.ajilis.ccurestore.debug
ACTIVITY=io.github.ajilis.ccurestore.MainActivity
OUT=captures
mkdir -p "$OUT"
log() { echo "$(date +%H:%M:%S) $*" | tee -a "$OUT/journal.txt"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" && log "capture $1"; }

# Coordonnées du centre du premier élément dont le texte (ou la description) correspond à $1.
# $2 (facultatif) : ne garder que les éléments d'une autre application que le store.
find_xy() {
  for _ in 1 2 3 4 5; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 && break
    sleep 1
  done
  python3 - "$1" "${2:-}" "$PKG" <<'PY'
import re, sys, xml.etree.ElementTree as ET
pattern, other_app, pkg = re.compile(sys.argv[1]), sys.argv[2] == "autre", sys.argv[3]
try:
    nodes = list(ET.parse("/tmp/ui.xml").iter("node"))
except Exception:
    nodes = []
for n in nodes:
    if other_app and n.get("package") == pkg:
        continue
    if pattern.search(n.get("text", "")) or pattern.search(n.get("content-desc", "")):
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}
click() {
  local xy; xy=$(find_xy "$1" "${2:-}")
  if [ -n "$xy" ]; then adb shell input tap $xy; log "clic « $1 » ($xy)"; return 0; fi
  log "introuvable : « $1 »"; return 1
}
wait_for() {
  local tries=${2:-30}
  for _ in $(seq 1 "$tries"); do
    [ -n "$(find_xy "$1" "${3:-}")" ] && { log "visible : « $1 »"; return 0; }
    sleep 2
  done
  log "délai dépassé : « $1 »"; return 1
}

adb install -r app/build/outputs/apk/debug/app-debug.apk | tail -1 | tee -a "$OUT/journal.txt"
adb shell cmd locale set-app-locales "$PKG" --locales fr-FR || log "langue : échec"
adb shell appops set "$PKG" REQUEST_INSTALL_PACKAGES allow || log "appops : échec"
adb shell cmd uimode night no

# 1. Catalogue
adb shell am start -W -n "$PKG/$ACTIVITY" >/dev/null
wait_for "Obtainium" 45
sleep 6   # laisse le temps aux icônes de se charger
shot 01-catalogue

# 2. Fiche d'une application
click "^Obtainium$" && sleep 3 && shot 02-fiche-obtainium
adb shell input swipe 540 1700 540 700 400 && sleep 2 && shot 03-fiche-details
adb shell input swipe 540 700 540 1900 300 && sleep 1

# 3. Installation complète par PackageInstaller
if click "^Installer$"; then
  sleep 2 && shot 04-telechargement
  if wait_for "^(Install|Installer|INSTALL|INSTALLER)$" 60 autre; then
    sleep 1 && shot 05-confirmation-android
    click "^(Install|Installer|INSTALL|INSTALLER)$" autre
    if wait_for "^Ouvrir$" 60; then sleep 2 && shot 06-installee; fi
  else
    shot 05-etat-apres-telechargement
  fi
fi
adb shell pm list packages | grep -q "dev.imranr.obtainium" && log "RÉSULTAT : Obtainium est installé" || log "RÉSULTAT : Obtainium n'est pas installé"

# 4. Recherche et filtre
adb shell input keyevent KEYCODE_BACK && sleep 2
click "Rechercher" && adb shell input text "gallery" && sleep 2 && adb shell input keyevent KEYCODE_BACK && sleep 1 && shot 07-recherche
click "Effacer" && sleep 1
click "^Installées" && sleep 2 && shot 08-filtre-installees
click "^Toutes$" && sleep 1

# 5. Thème sombre
adb shell cmd uimode night yes && sleep 3
adb shell am start -W -n "$PKG/$ACTIVITY" >/dev/null && sleep 4 && shot 09-catalogue-sombre
log "fin"
exit 0
