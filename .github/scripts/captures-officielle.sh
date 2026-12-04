#!/usr/bin/env bash
# Vérification de la version OFFICIELLE (release signée et optimisée R8) avec le vrai catalogue.
set -u
source <(sed -n '/^PKG=/,/^swipe_down()/p' .github/scripts/captures.sh)
PKG=io.github.ajilis.ccurestore

search() {  # onglet Recherche, saisie d'un terme
  click "^Recherche$" && sleep 2
  click "Applications, développeurs" && sleep 1
  adb shell input keyevent KEYCODE_MOVE_END; for _ in $(seq 1 20); do adb shell input keyevent KEYCODE_DEL; done
  adb shell input text "$1" && sleep 3
}

log "attente de la stabilisation de l'émulateur"
sleep 25
dismiss_dialogs
curl -sfL -o /tmp/store-officiel.apk https://github.com/Ajilis/c-cure-store/releases/latest/download/CCureStore.apk
ls -la /tmp/store-officiel.apk | tee -a "$OUT/journal.txt"
adb install -r /tmp/store-officiel.apk 2>&1 | tail -1 | tee -a "$OUT/journal.txt"
adb shell dumpsys package "$PKG" | grep -E "versionName|versionCode" | head -2 | tee -a "$OUT/journal.txt"
adb shell cmd locale set-app-locales "$PKG" --locales fr-FR || log "langue : échec"
adb shell cmd uimode night no
adb logcat -c
adb shell am start -n "$PKG/$ACTIVITY" >/dev/null
sleep 2; shot 70-demarrage
wait_for "^C-Cure Systems$" 60; sleep 3; dismiss_dialogs; shot 71-aujourdhui

# Fond d'écran (téléchargement vérifié + WallpaperManager)
for attempt in 1 2 3; do
  dismiss_dialogs
  [ -z "$(find_xy "^Écran d'accueil et de verrouillage$")" ] && click "^Appliquer$" && sleep 1
  dismiss_dialogs
  click "^Écran d'accueil et de verrouillage$" && break
  sleep 3
done
wait_for "Fond d'écran appliqué" 60 && log "RÉSULTAT : fond d'écran appliqué"

# C-Cure Store dans son propre catalogue : doit être « Ouvrir » (même version)
sleep 3; dismiss_dialogs
search "C-Cure"; shot 72-recherche-store
click "^C-Cure Store$" && sleep 4 && shot 73-fiche-store
[ -n "$(find_xy '^Ouvrir$')" ] && log "RÉSULTAT : C-Cure Store reconnu comme installé et à jour" || log "RÉSULTAT : bouton Ouvrir absent sur la fiche C-Cure Store"
adb shell input keyevent KEYCODE_BACK; sleep 2

# Installation d'une application depuis la version optimisée (Aegis)
search "Aegis"; click "^Aegis" && sleep 4 && shot 74-fiche-aegis
if click "^Obtenir$"; then
  sleep 2
  if [ -n "$(find_xy 'Ouvrir les réglages')" ]; then
    click "Ouvrir les réglages"
    wait_for "Allow from this source|Autoriser cette source" 20 autre && sleep 1 && click "Allow from this source|Autoriser cette source" autre && sleep 1
    adb shell input keyevent KEYCODE_BACK && sleep 2
    click "^Obtenir$"
  fi
  if wait_for "^(Install|Installer|INSTALL|INSTALLER)$" 120 autre; then
    sleep 1; click "^(Install|Installer|INSTALL|INSTALLER)$" autre
    wait_for "^Ouvrir$" 90 && sleep 2 && shot 75-aegis-installe
  else
    shot 75-etat-apres-telechargement
  fi
fi
adb shell pm list packages | grep -q "com.beemdevelopment.aegis" && log "RÉSULTAT : Aegis installé" || log "RÉSULTAT : Aegis NON installé"

click "^Mises à jour$" && sleep 3 && shot 76-mises-a-jour
log "--- plantages (logcat crash) :"
adb logcat -d -b crash 2>&1 | tail -40 | tee -a "$OUT/journal.txt"
log "--- erreurs de l'application :"
adb logcat -d 2>&1 | grep -E "AndroidRuntime|SerializationException|ClassNotFound|NoSuchMethod|NoSuchField|R8" | head -20 | tee -a "$OUT/journal.txt"
log "fin"
