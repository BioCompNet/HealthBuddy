"""Tippt sich durch ein Design und meldet Abstürze. Einmaliger Test, kommt wieder raus."""
import subprocess, sys, time, re, os, hashlib, xml.etree.ElementTree as ET
D = sys.argv[1]; P = "de.healthbuddy.app"; END = time.time() + 15 * 60
os.makedirs("shots", exist_ok=True); n = 0; crashes = []
import builtins
def print(*a):
    builtins.print(*a, flush=True); open("shots/log.txt", "a").write(" ".join(map(str, a)) + "\n")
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
    c = dict(clicks(r)); k = next((x for x in c if x == l), None) or next((x for x in c if l in x), None) or next((x for o in l.split('|') if len(o.strip()) > 3 for x in c if o in x), None)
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
        if l == "up": sh("input swipe 540 1150 540 350 500"); time.sleep(1.2); done.append(l); crash([name]); continue
        if l == "ziehen": sh("input draganddrop 330 1010 800 1010 1500"); time.sleep(1.5); done.append(l); crash([name]); continue
        if l == "< Tag": sh("input tap 270 2230"); time.sleep(1.5); done.append(l); crash([name]); continue
        if l == "drag": sh("input swipe 850 1950 300 1950 400"); time.sleep(1.5); done.append(l); crash([name]); continue
        if l == "<": sh("input keyevent BACK"); time.sleep(1.2); continue
        if l.startswith("shot:"): shot(l[5:]); continue
        if l.startswith("board"): print(f"::notice::{D} {name}: " + " ".join(re.findall(r'name="(?:wheel_boards|board[^"]*|tiles[^"]*)">([^<]*)', sh(f"run-as {P} cat shared_prefs/healthbuddy.xml")))[:600]); continue
        if l.startswith(("hold:", "rad:", "move:")):
            w = l.split(":"); c = clicks(nodes())
            f = lambda t: next((v for k, v in (c[::-1] if w[0] == "rad" else c) if t in k and (w[0] != "rad" or "eintragen" not in k)), None)
            p1 = f(w[1]); p2 = f(w[2]) if w[0] == "move" else p1; done.append(l)
            if not p1 or not p2: print(f"::warning::{D} {name}: '{l}' nicht gefunden: " + "; ".join(f"{k}@{v}" for k, v in c)[:900]); shot(name + "-fehlt"); return
            if w[0] == "move":
                sh("input motionevent DOWN %d %d" % p1); time.sleep(.9)
                for i in range(1, 9): sh("input motionevent MOVE %d %d" % (p1[0] + (p2[0] - p1[0]) * i // 8, p1[1] + (p2[1] - p1[1]) * i // 8))
                time.sleep(.6); shot(name + "-mitten"); sh("input motionevent UP %d %d" % p2)
            else: sh("input swipe %d %d %d %d 900" % (*p1, *p1))
            time.sleep(1.4)
            if crash([name] + done): return
            continue
        ok = tap(l); done.append(l)
        if crash([name] + done): return
        if not ok: r = nodes(); print(f"::warning::{D} {name}: '{l}' nicht gefunden. Da ist: " + "; ".join(k for k, _ in clicks(r))[:700]); shot(name + "-fehlt"); return
    shot(name); print(f"::notice::{D} {name}: ok")

sh("settings put global hide_error_dialogs 1"); sh("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
print(adb("install", "-g", "HealthBuddy.apk"))
sh(f"am start -n {P}/.MainActivity"); time.sleep(5); prefs(D)
for p in re.findall(r"android\.permission\.[\w.]+", open("app/src/main/AndroidManifest.xml").read()): sh(f"pm grant {P} {p}")
start(); time.sleep(3); shot("start"); crash(["start"])
ADD = {"COCKPIT": ["Essen eintragen", "@", "=lachs%s150", "Dazulegen", "Eintragen"], "DREHRAD": ["Essen eintragen", "Tippen", "@", "=lachs%s150", "Dazulegen", "Eintragen"],
  "BAUSTEINE": ["Frühstück|Mittag|Abend|Snack", "Suchen", "@", "=lachs%s150", "Dazulegen", "Eintragen"], "KACHELRAD": ["Essen eintragen", "Tippen", "@", "=lachs%s150", "Dazulegen", "Eintragen"]}[D]
FOOD = ADD[:1]
F = {D: [("essen-dazu", *ADD), ("start-voll", "up"), ("start-unten", "up", "up"), ("vortage", "Menü", "Vortage"), ("heute", "Menü", "Vortage", "Heute", "up"), ("aendern", "Menü", "Vortage", "Heute", "Lachs"),
  ("trainings", "Menü", "Alle Trainings"), ("training-dazu", "Menü", "Alle Trainings", "Training eintragen", "Gym", "Gym eintragen"), ("trainings-voll", "Menü", "Alle Trainings"), ("session", "Menü", "Alle Trainings", "min"),
  ("naechte", "Menü", "Alle Nächte"), ("von-hand", *FOOD, "Von Hand"), ("lebensmittel", *FOOD, "Meine Lebensmittel"), ("serie", "up", "up", "Serie"), ("ideen", "up", "up", "Was kann ich"), ("schritt", "up", "up", "Geschafft"),
  ("tag-zurueck", "Menü", "Vortage", "< Tag"), ("loeschen", "Menü", "Vortage", "Heute", "Lachs löschen"), ("rad", "drag", "drag"), ("wochentag", "Mo | 28")]}
BODY = [("koerper", "Körper"), ("messen", "Körper", "Messen", "drag", "Gewicht übernehmen", "Hals übernehmen", "Brust übernehmen", "speichern"), ("koerper-danach", "Körper"),
  ("tippen", "Körper", "Bauch", "Tippen", "@", "=98", "Übernehmen", "Speichern"), ("koerper-bauch", "Körper", "up"), ("nicht-speichern", "Körper", "Bauch", "drag", "<", "Nein"),
  ("statistik", "Körper", "up", "Statistiken"), ("vorhersage", "Körper", "up", "Vorhersage", "drag"), ("so-rechne-ich", "Körper", "up", "Vorhersage", "So rechne ich")]
F["DREHRAD"] = [(f[0], *[("Gewicht" if x == "Körper" else x) for x in f[1:]]) for f in BODY]
RAD = [("rad-essen", "rad:Essen", "shot:rad-essen-heute", "< Tag", "shot:rad-essen-gestern", "< Tag", "Sport", "shot:rad-sport", "Schlaf", "shot:rad-schlaf", "Körper", "shot:rad-koerper", "Alles"), ("rad-sport", "rad:Sport", "< Tag"), ("rad-koerper", "rad:Körper"), ("rad-zu", "rad:Sport", "<"), ("kalender-24", "rad:Essen", "24")]
F["DREHRAD"] = [("essen-dazu", *ADD)] + RAD + [("gewicht", "Gewicht")]
F["KACHELRAD"] = [("essen-dazu", *ADD), ("halten", "hold:Eiweiß", "board"), ("gross", "hold:Eiweiß", "Groß", "board"), ("hoch", "hold:Eiweiß", "Hoch", "board"), ("breit", "hold:Eiweiß", "Breit", "Fertig", "board"),
  ("ziehen", "move:Gewicht:Wasser", "board"), ("ziehen-hoch", "move:Schritte:Schlaf", "Fertig", "board"), ("weg", "hold:Wasser", "Weg", "board"), ("neue", "hold:Schritte", "Neue", "shot:neue", "dazuholen", "board"), ("zurueck", "hold:Schritte", "Groß", "Zurück", "board"), ("anfang", "Umbauen", "Anfang", "Fertig", "board"),
  ("scrollen", "up"), ("tippen", "Eiweiß"), ("zurueck-taste", "hold:Eiweiß", "<", "<")] + RAD
F["BAUSTEINE"] = [("halten", "hold:Eiweiß", "board"), ("gross", "hold:Eiweiß", "Groß", "board"), ("breit", "hold:Eiweiß", "Breit", "Fertig", "board"), ("ziehen", "move:Schlaf:Wasser", "board"), ("weg", "hold:Wasser", "Weg", "board"), ("neue", "Umbauen", "Fasten", "board"), ("zurueck", "hold:Eiweiß", "Klein", "Zurück", "Fertig", "board"), ("scrollen", "up"), ("tippen", "Eiweiß")]
for f in F[D]: flow(*f)
print('::notice::Bretter: ' + ' '.join(re.findall(r'name="wheel_boards">([^<]*)', sh(f'run-as {P} cat shared_prefs/healthbuddy.xml'))))
# Wechsel zurück zum bisherigen Design
prefs(D); start(); r = nodes(); print("::notice::Knöpfe am Start: " + "; ".join(k for k, _ in clicks(r))[:600])
m = next((k for k, _ in clicks(r) if "Alles" in k or "Menü" in k), None)
if m and tap(m):
    sh("input swipe 500 1700 500 300"); time.sleep(1.5); ok = tap("Bisheriges Design"); shot("zurueck"); crash(["zurueck"])
    print("::notice::Zurück zum bisherigen Design: " + ("ok" if ok and "CLASSIC" in sh(f"run-as {P} cat shared_prefs/healthbuddy.xml") else "FEHLT"))
    start(); shot("bisher"); crash(["bisher"])
else: print("::error::Menü nicht gefunden")
sys.exit(1 if crashes else 0)
