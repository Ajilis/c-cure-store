#!/usr/bin/env bash
# Première mise à jour automatique : C-Cure Store 1.6 officiel se met à jour en 1.7 depuis l'onglet Mises à jour.
set -u
source <(sed -n '/^PKG=/,/^swipe_down()/p' .github/scripts/captures.sh)
PKG=io.github.ajilis.ccurestore

log "attente de la stabilisation de l'émulateur"
sleep 25
# Le lanceur de l'émulateur se fige parfois : on masque les fenêtres « ne répond pas » des applis en arrière-plan.
adb shell settings put secure anr_show_background 0
dismiss_dialogs
curl -sfL -o /tmp/store-1.6.apk https://github.com/Ajilis/c-cure-store/releases/download/1.6/CCureStore-1.6.apk
adb install -r /tmp/store-1.6.apk 2>&1 | tail -1 | tee -a "$OUT/journal.txt"
log "AVANT : $(adb shell dumpsys package $PKG | grep -m1 versionName | tr -d ' ')"
adb shell cmd locale set-app-locales "$PKG" --locales fr-FR || log "langue : échec"
adb shell cmd uimode night no
adb shell am start -n "$PKG/$ACTIVITY" >/dev/null
for _ in 1 2 3 4; do dismiss_dialogs; wait_for "^C-Cure Systems$" 20 && break; done; sleep 2; dismiss_dialogs
click "^Mises à jour$" && sleep 3 && shot 90-mises-a-jour-1.6

dismiss_dialogs
if click "^Mettre à jour$"; then
  sleep 2
  if [ -n "$(find_xy 'Ouvrir les réglages')" ]; then
    click "Ouvrir les réglages"
    wait_for "Allow from this source|Autoriser cette source" 20 autre && sleep 1 && click "Allow from this source|Autoriser cette source" autre && sleep 1
    adb shell input keyevent KEYCODE_BACK && sleep 2
    click "^Mettre à jour$"
  fi
  if wait_for "^(Update|UPDATE|Mettre à jour|METTRE À JOUR|Install|Installer)$" 90 autre; then
    sleep 1; shot 91-confirmation-android
    click "^(Update|UPDATE|Mettre à jour|METTRE À JOUR|Install|Installer)$" autre
  else
    shot 91-etat
  fi
fi
sleep 15
log "APRÈS : $(adb shell dumpsys package $PKG | grep -m1 versionName | tr -d ' ')"
adb shell dumpsys package $PKG | grep -m1 versionName | grep -q "1.7" && log "RÉSULTAT : mise à jour en 1.7 réussie" || log "RÉSULTAT : toujours pas en 1.7"
shot 92-apres-mise-a-jour

# Relance de la nouvelle version
adb shell am start -n "$PKG/$ACTIVITY" >/dev/null
for _ in 1 2 3 4; do dismiss_dialogs; wait_for "^C-Cure Systems$" 20 && break; done; sleep 2; dismiss_dialogs; shot 93-aujourdhui-1.7
for _ in 1 2 3; do [ -n "$(find_xy '^Icônes à thème$')" ] && break; swipe_up; done
[ -n "$(find_xy '^Icônes à thème$')" ] && log "RÉSULTAT : carte Icônes à thème présente (nouveauté 1.7)"
shot 94-carte-1.7
click "^Mises à jour$" && sleep 3 && shot 95-mises-a-jour-1.7
log "--- plantages :"; adb logcat -d -b crash 2>&1 | tail -20 | tee -a "$OUT/journal.txt"
log "fin"
