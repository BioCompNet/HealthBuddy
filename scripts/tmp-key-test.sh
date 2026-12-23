set -u
P=de.healthbuddy.app
say(){ echo "::notice::$1"; }
bad(){ echo "::error::$1"; exit 1; }
mark(){ adb shell run-as $P cat files/marker 2>/dev/null | tr -d '\r'; }
adb install old.apk | grep -q Success || bad "alte Version laesst sich nicht installieren"
adb shell run-as $P sh -c "'mkdir -p files; echo daten-da > files/marker'"
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
[ "$(mark)" = daten-da ] || bad "Marker nicht geschrieben"
adb install -r neu.apk | grep -q Success || bad "neue Signatur passt nicht ueber die alte"
[ "$(mark)" = daten-da ] || bad "Daten weg nach Schluesseltausch"
adb shell dumpsys package $P | grep -q "POST_NOTIFICATIONS: granted=true" || bad "Erlaubnis weg"
say "Alt nach neu: installiert, Daten und Erlaubnis da"
adb install -r neu.apk | grep -q Success || bad "neu ueber neu geht nicht"
[ "$(mark)" = daten-da ] || bad "Daten weg nach zweitem Update"
say "Neu nach neu: ok"
o=$(adb install -r old.apk 2>&1); echo "$o" | grep -q Success && bad "alter Schluessel wird noch angenommen"
say "Alter Schluessel abgelehnt: $(echo "$o" | grep -o 'INSTALL_FAILED[A-Z_]*' | head -1)"
o=$(adb install -r fremd.apk 2>&1); echo "$o" | grep -q Success && bad "fremder Schluessel aus altem abgeleitet wird angenommen"
say "Fremder Schluessel abgelehnt: $(echo "$o" | grep -o 'INSTALL_FAILED[A-Z_]*' | head -1)"
[ "$(mark)" = daten-da ] || bad "Daten weg"
