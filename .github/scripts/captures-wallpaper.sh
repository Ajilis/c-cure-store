#!/usr/bin/env bash
# Fond d'écran du VRAI catalogue : carte, application (accueil + verrouillage), enregistrement.
set -u
source <(sed -n '/^PKG=/,/^swipe_down()/p' .github/scripts/captures.sh)

log "attente de la stabilisation de l'émulateur"
sleep 25
adb shell settings put secure anr_show_background 0
dismiss_dialogs
adb install -r app/build/outputs/apk/debug/app-debug.apk | tail -1 | tee -a "$OUT/journal.txt"
adb shell cmd locale set-app-locales "$PKG" --locales fr-FR || log "langue : échec"
adb shell cmd uimode night no
adb shell am start -n "$PKG/$ACTIVITY" >/dev/null
for _ in 1 2 3 4; do dismiss_dialogs; wait_for "^C-Cure Systems$" 20 && break; done; sleep 4; dismiss_dialogs
shot 60-aujourdhui

for attempt in 1 2 3; do
  dismiss_dialogs
  [ -z "$(find_xy "^Écran d'accueil et de verrouillage$")" ] && click "^Appliquer$" && sleep 1
  dismiss_dialogs
  click "^Écran d'accueil et de verrouillage$" && break
  sleep 3
done
wait_for "Fond d'écran appliqué" 60 && log "RÉSULTAT : fond d'écran appliqué"

sleep 3; dismiss_dialogs
click "^Enregistrer$" && wait_for "enregistré dans Photos" 40 && log "RÉSULTAT : enregistré dans Photos"
adb shell sha256sum /sdcard/Pictures/C-Cure/c-cure-bouclier.png 2>&1 | tee -a "$OUT/journal.txt"

sleep 2; dismiss_dialogs
adb shell input keyevent KEYCODE_HOME; sleep 3; dismiss_dialogs; shot 66-ecran-accueil
adb shell locksettings set-pin 1234 >/dev/null 2>&1 || log "PIN : échec"
adb shell input keyevent KEYCODE_SLEEP; sleep 3; adb shell input keyevent KEYCODE_WAKEUP; sleep 3; shot 67-ecran-verrouillage
log "fin"
