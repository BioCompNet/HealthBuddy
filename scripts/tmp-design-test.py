"""Tippt sich durch ein Design und meldet Abstürze. Einmaliger Test, kommt wieder raus."""
import subprocess, sys, time, re, os, hashlib, xml.etree.ElementTree as ET
D = sys.argv[1]; P = "de.healthbuddy.app"; END = time.time() + 15 * 60
os.makedirs("shots", exist_ok=True); n = 0; crashes = []
def adb(*a, inp=None): return subprocess.run(["adb", *a], input=inp, capture_output=True).stdout
def sh(c, inp=None): return adb("shell", c, inp=inp).decode("utf8", "replace")
def shot(name):
    global n; n += 1
    open(f"shots/{D}_{n:03d}_{re.sub(r'[^A-Za-z0-9]+', '-', name)[:40]}.png", "wb").write(adb("exec-out", "screencap", "-p"))
def nodes():
    for _ in range(3):
        sh("uiautomator dump /sdcard/u.xml"); x = adb("shell", "cat", "/sdcard/u.xml")
        try: r = ET.fromstring(x)
        except Exception: time.sleep(1); continue
        return r
    return None
def label(e):
    t = [e.get("text") or "", e.get("content-desc") or ""] + [(c.get("text") or c.get("content-desc") or "") for c in e.iter()][1:]
    return " | ".join(dict.fromkeys(x for x in t if x))[:80]
def clicks(r):
    out = []; seen = set()
    for e in r.iter("node"):
        if e.get("package") != P or e.get("clickable") != "true": continue
        b = list(map(int, re.findall(r"\d+", e.get("bounds")))); l = label(e)
        k = l or str(b)
        if k in seen or b[2] <= b[0] or b[3] <= b[1]: continue
        seen.add(k); out.append((k, ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)))
    return out
def key(r): return hashlib.md5(re.sub(r"\d", "", "".join((e.get("text") or "") for e in r.iter("node"))).encode()).hexdigest()
def crash(path):
    c = adb("logcat", "-b", "crash", "-d").decode("utf8", "replace")
    if P in c:
        m = [l for l in c.splitlines() if "Exception" in l or "Error" in l or "at " + P in l][:6]
        print("::error::ABSTURZ " + " > ".join(path) + " :: " + " // ".join(x.split("AndroidRuntime: ")[-1] for x in m)); crashes.append(path)
        open(f"shots/{D}_crash{len(crashes)}.txt", "w").write(c); adb("logcat", "-b", "crash", "-c"); return True
    return False
def start(): sh(f"am force-stop {P}"); sh(f"am start -W -n {P}/.MainActivity"); time.sleep(2.5)
def tap(l):
    r = nodes()
    if r is None: return False
    c = dict(clicks(r)); k = next((x for x in c if x == l), None) or next((x for x in c if l in x), None)
    if not k: return False
    sh("input tap %d %d" % c[k]); time.sleep(1.3); return True
def prefs(design):
    sh(f"am force-stop {P}")
    sh(f"run-as {P} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/healthbuddy.xml'", ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name=\"plan_done\" value=\"true\" /><boolean name=\"listen_on_open\" value=\"false\" /><string name=\"design_choice\">" + design + "</string></map>").encode())
def flow(name, *labels):
    start(); done = []
    for l in labels:
        if l.startswith("="): sh("input text '" + l[1:] + "'"); time.sleep(1.5); done.append(l); continue
        if l == "@":
            e = next((e for e in nodes().iter("node") if e.get("class") == "android.widget.EditText"), None)
            if e is None: print(f"::warning::{D} {name}: kein Textfeld"); shot(name + "-fehlt"); return
            b = list(map(int, re.findall(r"\d+", e.get("bounds")))); sh("input tap %d %d" % (b[0] + 60, (b[1] + b[3]) // 2)); time.sleep(1.5); continue
        if l == "drag": sh("input swipe 850 1950 300 1950 400"); time.sleep(1.5); done.append(l); crash([name]); continue
        if l == "<": sh("input keyevent BACK"); time.sleep(1.2); continue
        ok = tap(l); done.append(l)
        if crash([name] + done): return
        if not ok: r = nodes(); print(f"::warning::{D} {name}: '{l}' nicht gefunden. Da ist: " + "; ".join(k for k, _ in clicks(r))[:700]); shot(name + "-fehlt"); return
    shot(name); print(f"::notice::{D} {name}: ok")

print(adb("install", "-g", "HealthBuddy.apk"))
sh(f"am start -n {P}/.MainActivity"); time.sleep(5); prefs(D)
for p in re.findall(r"android\.permission\.[\w.]+", open("app/src/main/AndroidManifest.xml").read()): sh(f"pm grant {P} {p}")
start(); time.sleep(3); shot("start"); crash(["start"])
F = {
"COCKPIT": [("tippen", "Essen eintragen", "@", "=lachs%s150%sbanane%s120", "Dazulegen"), ("speichern", "Essen eintragen", "Eintragen"), ("gewicht", "Gewicht |"), ("wiegen", "Gewicht |", "Gewicht eintragen"), ("schlaf", "Schlaf |"), ("erinnern", "Schlaf |", "Erinnere"), ("sport", "Training |"), ("training", "Training |", "Training eintragen"), ("woche", "Woche"), ("monat", "Woche", "Monat"), ("technik", "Technik"), ("sichern", "Technik", "Alle Einstellungen"), ("coach", "Coach", "Wie esse"), ("menue", "Menü"), ("koerper", "Menü", "Körper"), ("rezepte", "Menü", "Rezepte"), ("fasten", "Menü", "Fasten"), ("neues", "Menü", "Neues"), ("wasser", "250 ml")],
"DREHRAD": [("essen", "Essen eintragen"), ("tippen", "Essen eintragen", "Tippen"), ("tippen2", "Essen eintragen", "Tippen", "@", "=lachs%s150", "Dazulegen"), ("rad", "drag", "drag"), ("speichern", "Essen eintragen", "Eintragen"), ("gewicht", "Gewicht"), ("wiegen", "Gewicht", "Gewicht eintragen"), ("schlaf", "Schlaf"), ("sport", "Sport"), ("training", "Sport", "Training eintragen"), ("coach", "Coach", "Morgen 17:30"), ("verlauf", "Menü", "Verlauf"), ("woche", "Menü", "Woche"), ("einstellungen", "Menü", "Einstellungen")],
"BAUSTEINE": [("suchen", "Snack", "Suchen"), ("suchen2", "Snack", "Suchen", "@", "=lachs%s150", "Dazulegen"), ("speichern", "Snack", "Eintragen"), ("gewicht", "Gewicht"), ("plus", "Gewicht", "100 g mehr", "Eintragen"), ("schlaf", "Schlaf"), ("umbauen", "Umbauen"), ("weg", "Umbauen", "Schritte entfernen", "Fertig"), ("coach", "Coach", "Wie esse"), ("eiweiss", "Eiweiß"), ("woche", "Menü", "Woche"), ("fotos", "Menü", "Fotos"), ("einstellungen", "Menü", "Einstellungen")],
"WOCHENPLAN": [("vorschlag", "Vorschlagen"), ("planen", "Di | 29"), ("anders", "Doch anders"), ("tippen", "Essen eintragen", "Tippen", "@", "=lachs%s150", "Dazulegen"), ("speichern", "Essen eintragen", "Eintragen"), ("gegessen", "So gegessen"), ("einkauf", "Einkauf", "Zwiebeln"), ("ziel", "Ziel"), ("wiegen", "Ziel", "Gewicht eintragen"), ("bett", "Um 22"), ("bettan", "Um 22", "Schlafzeiten"), ("coach", "Coach", "Plan ändern"), ("sport", "Menü", "Sport"), ("einstellungen", "Menü", "Einstellungen")],
}
for f in F[D]: flow(*f)
# Wechsel zurück zum bisherigen Design
prefs(D); start(); r = nodes(); print("::notice::Knöpfe am Start: " + "; ".join(k for k, _ in clicks(r))[:600])
m = next((k for k, _ in clicks(r) if "Alles" in k or "Menü" in k), None)
if m and tap(m):
    sh("input swipe 500 1700 500 300"); time.sleep(1.5); ok = tap("Bisheriges Design"); shot("zurueck"); crash(["zurueck"])
    print("::notice::Zurück zum bisherigen Design: " + ("ok" if ok and "CLASSIC" in sh(f"run-as {P} cat shared_prefs/healthbuddy.xml") else "FEHLT"))
    start(); shot("bisher"); crash(["bisher"])
else: print("::error::Menü nicht gefunden")
sys.exit(1 if crashes else 0)
