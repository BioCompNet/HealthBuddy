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
        if l == "<": sh("input keyevent BACK"); time.sleep(1.2); continue
        ok = tap(l); done.append(l)
        if crash([name] + done): return
        if not ok: r = nodes(); print(f"::warning::{D} {name}: '{l}' nicht gefunden. Da ist: " + "; ".join(k for k, _ in clicks(r))[:700]); shot(name + "-fehlt"); return
    shot(name); print(f"::notice::{D} {name}: ok")

print(adb("install", "-g", "HealthBuddy.apk"))
sh(f"am start -n {P}/.MainActivity"); time.sleep(5); prefs(D)
for p in re.findall(r"android\.permission\.[\w.]+", open("app/src/main/AndroidManifest.xml").read()): sh(f"pm grant {P} {p}")
start(); time.sleep(3); shot("start"); crash(["start"])
if D == "COCKPIT":
    flow("tippen", "Essen eintragen", "lachs", "=apfel%s150%sbanane", "Dazulegen", "eintragen")
if D == "WOCHENPLAN":
    flow("vorschlag", "Vorschlagen"); flow("gegessen", "So gegessen"); flow("einkauf", "Einkauf")
if D == "BAUSTEINE":
    flow("umbauen", "Umbauen", "Sport", "Fertig")
# alles antippen, Bildschirm für Bildschirm
SKIP = ("Bisheriges Design", "Cockpit", "Drehrad", "Bausteine", "Wochenplan", "Daten sichern", "löschen", "Löschen", "Zurücksetzen")
queue = [[]]; known = set(); taps = 0
while queue and time.time() < END:
    path = queue.pop(0); start(); ok = all(tap(l) for l in path); r = nodes()
    if crash(path) or not ok or r is None: continue
    k = key(r)
    if k in known: continue
    known.add(k)
    if path: shot("-".join(path[-1:]))
    todo = [l for l, _ in clicks(r) if not any(s in l for s in SKIP)][:26]
    for l in todo:
        if time.time() > END: break
        if not tap(l):
            start(); [tap(x) for x in path]
            if not tap(l): continue
        taps += 1; q = nodes()
        if crash(path + [l]): start(); [tap(x) for x in path]; continue
        own = q is not None and any(e.get("package") == P for e in q.iter("node"))
        if own and key(q) not in known and len(path) < 2: queue.append(path + [l])
        if q is not None and key(q) == k: continue
        sh("input keyevent BACK"); time.sleep(.9); q = nodes()
        if q is None or key(q) != k: start(); [tap(x) for x in path]
print(f"::notice::{D}: {len(known)} Bildschirme, {taps} Tipper, {len(crashes)} Abstürze, offen {len(queue)}")
# Wechsel zurück zum bisherigen Design
prefs(D); start(); r = nodes(); print("::notice::Knöpfe am Start: " + "; ".join(k for k, _ in clicks(r))[:600])
m = next((k for k, _ in clicks(r) if "Alles" in k or "Menü" in k), None)
if m and tap(m):
    sh("input swipe 500 1700 500 300"); time.sleep(1.5); ok = tap("Bisheriges Design"); shot("zurueck"); crash(["zurueck"])
    print("::notice::Zurück zum bisherigen Design: " + ("ok" if ok and "CLASSIC" in sh(f"run-as {P} cat shared_prefs/healthbuddy.xml") else "FEHLT"))
    start(); shot("bisher"); crash(["bisher"])
else: print("::error::Menü nicht gefunden")
sys.exit(1 if crashes else 0)
