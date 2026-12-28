P=de.healthbuddy.app
mkdir -p shots; n=0
say(){ echo "::notice::$1"; }
bad(){ echo "::error::$1"; shot; adb logcat -d -t 300 > shots/log.txt; adb logcat -d | grep -iE "PackageInstaller|AndroidRuntime|$P" | tail -150 > shots/log2.txt; exit 1; }
shot(){ n=$((n+1)); adb exec-out screencap -p > shots/$n.png; }
ui(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml; }
has(){ ui | grep -q "$1"; }
wait_for(){ for i in $(seq 1 $2); do has "$1" && return 0; sleep 1; done; return 1; }
tap(){ b=$(ui | grep -oE "text=\"$1\"[^>]*bounds=\"\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\"" | head -1 | grep -oE '[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+' | tr '][,' '   '); set -- $b; adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); }
open(){ adb shell am start -n $P/.MainActivity >/dev/null; }
code(){ adb shell dumpsys package $P | grep -oE 'versionCode=[0-9]+' | head -1; }
adb install test.apk | grep -q Success || bad "Installation"
open; sleep 5; adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > shared_prefs/healthbuddy.xml'" <<'X'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><boolean name="plan_done" value="true" /><boolean name="listen_on_open" value="false" /><string name="user_name">Testname</string></map>
X
adb shell "run-as $P rm -f shared_prefs/healthbuddy_update.xml"
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
say "Start: $(code)"
# 1. ohne Netz: nichts passiert, danach fragt sie trotzdem
adb shell svc wifi disable; adb shell svc data disable; sleep 3
open; sleep 6; has "Jetzt aktualisieren" && bad "fragt ohne Netz"
adb shell svc wifi enable; adb shell svc data enable
wait_for "Jetzt aktualisieren" 25 && say "Netz kam erst nach dem Oeffnen: App fragt trotzdem" || { say "Netz kam zu spaet fuer dieselbe Sitzung"; adb shell input keyevent HOME; sleep 5; open; wait_for "Jetzt aktualisieren" 25 || bad "fragt nach Netzausfall nicht"; say "Naechstes Oeffnen nach Netzausfall: App fragt"; }
shot
# 2. Nein: fragt fuer dieselbe Version nicht noch einmal
tap "Nein, später"; sleep 2; has "Jetzt aktualisieren" && bad "Fenster bleibt nach Nein"
adb shell am force-stop $P; open; sleep 12; has "Jetzt aktualisieren" && bad "fragt nach Nein noch einmal"
say "Nein: keine zweite Frage"; shot
# 3. als waere noch nie gefragt worden: Ja laedt und installiert
adb shell am force-stop $P; adb shell "run-as $P rm -f shared_prefs/healthbuddy_update.xml"
open; wait_for "Jetzt aktualisieren" 25 || bad "fragt nicht"
tap "Ja, jetzt"; sleep 2; shot
for i in $(seq 1 90); do c=$(code); [ "$c" != "versionCode=101" ] && break; u=$(ui); echo "$u" | grep -qE 'text="Update"' && { shot; tap "Update"; }; echo "$u" | grep -q "nicht geklappt" && bad "Update fehlgeschlagen"; sleep 2; done
[ "$(code)" = "versionCode=101" ] && bad "nicht aktualisiert"
say "Ja: aktualisiert auf $(code)"
adb shell run-as $P cat shared_prefs/healthbuddy.xml | grep -q Testname || bad "Daten weg"
say "Daten nach dem Update da"; open; sleep 6; shot
