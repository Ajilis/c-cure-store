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

# Ferme les fenêtres « … ne répond pas » que l'émulateur affiche parfois au démarrage.
dismiss_dialogs() {
  local xy; xy=$(find_xy "^(Wait|Attendre|OK)$" autre)
  if [ -n "$xy" ]; then adb shell input tap $xy; log "fenêtre système fermée"; sleep 1; fi
}
swipe_up() { adb shell input swipe 540 1800 540 700 350; sleep 2; }
swipe_down() { adb shell input swipe 540 700 540 1900 250; sleep 1; }

log "attente de la stabilisation de l'émulateur"
sleep 25
dismiss_dialogs
adb install -r app/build/outputs/apk/debug/app-debug.apk | tail -1 | tee -a "$OUT/journal.txt"
adb shell cmd locale set-app-locales "$PKG" --locales fr-FR || log "langue : échec"
adb shell cmd uimode night no

# 0. Démarrage : écran système (logo), puis écran illustré
adb shell am start -n "$PKG/$ACTIVITY" >/dev/null
sleep 0.3; shot 00a-demarrage-systeme
for n in 1 2 3 4 5; do sleep 0.7; shot "00b-ecran-accueil-$n"; done
sleep 2; dismiss_dialogs

# 1. Aujourd'hui
wait_for "Signal|Session|Bitwarden" 45
sleep 6; dismiss_dialogs
shot 01-aujourdhui
swipe_up; shot 02-aujourdhui-suite

# 2. Applications par catégorie
click "^Applications$" && sleep 3 && shot 03-applications
swipe_up; shot 04-applications-suite
swipe_down; swipe_down

# 3. Fiche d'une application
click "^Session$" && sleep 4 && shot 05-fiche
swipe_up; shot 06-fiche-nouveautes
swipe_up; swipe_up; shot 07-fiche-informations
swipe_down; swipe_down; swipe_down; swipe_down

# 4. Installation complète : autorisation unique, téléchargement, confirmation Android
if click "^Obtenir$"; then
  sleep 2
  if [ -n "$(find_xy 'Ouvrir les réglages')" ]; then
    shot 08-autorisation-store
    click "Ouvrir les réglages"
    if wait_for "Allow from this source|Autoriser cette source" 20 autre; then
      sleep 1 && shot 09-reglage-android
      click "Allow from this source|Autoriser cette source" autre && sleep 1
    fi
    adb shell input keyevent KEYCODE_BACK && sleep 2
    click "^Obtenir$"
  fi
  sleep 1 && shot 10-telechargement
  if wait_for "^(Install|Installer|INSTALL|INSTALLER)$" 90 autre; then
    sleep 1 && shot 11-confirmation-android
    click "^(Install|Installer|INSTALL|INSTALLER)$" autre
    if wait_for "^Ouvrir$" 60; then sleep 2 && shot 12-installee; fi
  else
    shot 11-etat-apres-telechargement
  fi
fi
adb shell pm list packages | grep -q "network.loki.messenger" && log "RÉSULTAT : Session est installé" || log "RÉSULTAT : Session n'est pas installé"

# 5. Mises à jour et recherche
click "^Mises à jour$" && sleep 3 && shot 13-mises-a-jour
click "^Recherche$" && sleep 3 && shot 14-recherche
click "^Applications, d" && sleep 1 && adb shell input text "signal" && sleep 2
adb shell input keyevent KEYCODE_BACK && sleep 1 && shot 15-resultats

# 6. Thème sombre
click "^Aujourd'hui$" && sleep 2
adb shell cmd uimode night yes && sleep 3
adb shell am start -W -n "$PKG/$ACTIVITY" >/dev/null && sleep 5 && dismiss_dialogs && shot 16-aujourdhui-sombre
click "^Session$" && sleep 4 && shot 17-fiche-sombre

# 7. Nouveau démarrage à froid (application déjà optimisée) : écran illustré
adb shell cmd uimode night no
adb shell am force-stop "$PKG" && sleep 1
adb shell am start -n "$PKG/$ACTIVITY" >/dev/null
for n in 1 2 3 4; do sleep 0.5; shot "18-redemarrage-$n"; done

# 8. Icône de l'application : écran d'accueil puis tiroir d'applications
sleep 3
adb shell input keyevent KEYCODE_HOME && sleep 2 && shot 19-ecran-accueil-android
swipe_up && sleep 1 && shot 20-tiroir-applications
log "fin"
exit 0
