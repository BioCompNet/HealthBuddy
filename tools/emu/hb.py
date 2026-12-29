"""Fernbedienung für die App auf dem Emulator. Beschreibung in tools/emu/README.md."""
import base64, os, re, subprocess, sys, time, traceback, xml.etree.ElementTree as ET
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
os.environ["TZ"] = "Europe/Berlin"; time.tzset()
import fixture
P = "de.healthbuddy.app"; OUT = "out"; N = 0; T0 = time.time(); os.makedirs(OUT, exist_ok=True)
def log(*a):
    s = "[%4d s] " % (time.time() - T0) + " ".join(map(str, a)); print(s, flush=True); open(f"{OUT}/log.txt", "a").write(s + "\n")
def adb(*a, inp=None, t=90):
    try: return subprocess.run(["adb", *a], input=inp, capture_output=True, timeout=t).stdout
    except subprocess.TimeoutExpired: log("!! adb hängt:", a[:4]); return b""
def sh(c, inp=None): return adb("shell", c, inp=inp).decode("utf8", "replace")
def shot(name="bild"):
    global N; N += 1; f = f"{OUT}/{N:03d}_{re.sub(r'[^A-Za-z0-9]+', '-', name)[:50]}"
    open(f + ".png", "wb").write(adb("exec-out", "screencap", "-p"))
    subprocess.run(["python3", "-c", "import sys\ntry:\n from PIL import Image\n import os\n Image.open(sys.argv[1]).convert('RGB').save(sys.argv[1][:-3]+'jpg',quality=80); os.remove(sys.argv[1])\nexcept Exception as e: print(e)", f + ".png"])
    log("   Bild", os.path.basename(f)); return f
def tree():
    for _ in range(4):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml"); x = adb("shell", "cat /sdcard/u.xml")
        try: return ET.fromstring(x)
        except Exception: time.sleep(1)
    log("!! Oberfläche nicht lesbar"); return ET.fromstring("<h/>")
def box(e):
    b = list(map(int, re.findall(r"-?\d+", e.get("bounds") or "[0,0][0,0]"))); return b
def own(e): return " / ".join(x for x in (e.get("text"), e.get("content-desc")) if x)
def full(e): return " | ".join(dict.fromkeys(own(c) for c in e.iter("node") if own(c)))
def see(what=""):
    """Schreibt alles Lesbare ins Protokoll: * = antippbar, Zahlen = Mitte."""
    r = tree(); out = []
    for e in r.iter("node"):
        b = box(e); c = e.get("clickable") == "true"
        if b[2] <= b[0] or b[3] <= b[1]: continue
        if own(e) or (c and not full(e)) or e.get("class", "").endswith("EditText"):
            out.append(("*" if c else "") + (own(e) or ("[Eingabefeld]" if "Edit" in e.get("class", "") else "[ohne Text]")) + f"@{(b[0]+b[2])//2},{(b[1]+b[3])//2}")
    log("   SEHE", what, ":", " ; ".join(out)); return [x for x in out]
def texts(): return " | ".join(own(e) for e in tree().iter("node") if own(e))
def find(label, nth=0, exact=False, clickable=None):
    """Bevorzugt genaue Treffer, dann Wortanfang, dann enthalten."""
    hits = []
    for e in tree().iter("node"):
        b = box(e)
        if b[2] <= b[0] or b[3] <= b[1]: continue
        for t in (e.get("text") or "", e.get("content-desc") or ""):
            if not t: continue
            k = 0 if t == label else 1 if t.lower().startswith(label.lower()) else 2 if label.lower() in t.lower() else 9
            if k == 9 or (exact and k): continue
            hits.append((k, len(hits), ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2), t)); break
    hits.sort(); return hits[nth] if len(hits) > nth else None
crashes = 0
def check():
    global crashes
    c = adb("logcat", "-b", "crash", "-d").decode("utf8", "replace")
    if P in c:
        crashes += 1; log("!!!! ABSTURZ", c[:2500]); open(f"{OUT}/absturz{crashes}.txt", "w").write(c); adb("logcat", "-b", "crash", "-c"); return True
    if "ANR in " + P in adb("logcat", "-d", "-t", "400").decode("utf8", "replace"): log("!!! App reagiert nicht (ANR)")
    return False
def after(name, pic, wait=1.0):
    time.sleep(wait); check()
    if pic: shot(name)
def tap(label, nth=0, exact=False, pic=True, wait=1.0):
    h = find(label, nth, exact)
    if not h: log(f"!! '{label}' NICHT GEFUNDEN"); see(); shot("fehlt-" + label); return False
    log(f"TIPPE '{label}' -> '{h[3][:60]}' @{h[2]}"); sh("input tap %d %d" % h[2]); after("tipp-" + label, pic, wait); return True
def xy(x, y, pic=True): log(f"TIPPE @{x},{y}"); sh(f"input tap {x} {y}"); after(f"tipp-{x}-{y}", pic)
def hold(label, nth=0, pic=True):
    h = find(label, nth) if isinstance(label, str) else (0, 0, label, str(label))
    if not h: log(f"!! '{label}' NICHT GEFUNDEN"); see(); return False
    log(f"HALTE '{h[3][:60]}'"); sh("input swipe %d %d %d %d 900" % (*h[2], *h[2])); after("halte-" + str(label), pic); return True
def drag(x1, y1, x2, y2, ms=500, pic=True): sh(f"input swipe {x1} {y1} {x2} {y2} {ms}"); log("ZIEHE", x1, y1, x2, y2); after("ziehe", pic)
def move(x1, y1, x2, y2, pic=True):
    """Gedrückt halten, dann ziehen, loslassen."""
    sh(f"input motionevent DOWN {x1} {y1}"); time.sleep(.9)
    for i in range(1, 9): sh(f"input motionevent MOVE {x1+(x2-x1)*i//8} {y1+(y2-y1)*i//8}")
    time.sleep(.5)
    if pic: shot("mitten-im-ziehen")
    sh(f"input motionevent UP {x2} {y2}"); log("VERSCHIEBE", x1, y1, x2, y2); after("verschoben", pic)
def down(pic=True, d=900): drag(480, 1450, 480, 1450 - d, 600, pic)   # weiter nach unten lesen
def up(pic=True, d=900): drag(480, 650, 480, 650 + d, 600, pic)
def back(pic=True): log("ZURÜCK"); sh("input keyevent BACK"); after("zurueck", pic)
def home(): sh("input keyevent HOME"); time.sleep(1)
def write(text, clear=False):
    """Tippt ins fokussierte Feld. Umlaute gehen über eine Hilfs-Tastatur, danach ist die echte wieder da."""
    if clear: sh("input keyevent MOVE_END"); sh("input keyevent " + " ".join(["DEL"] * 40))
    log(f"SCHREIBE '{text}'")
    if text.isascii() and "'" not in text and "%" not in text: sh("input text '" + text.replace(" ", "%s") + "'")
    else:
        old = sh("settings get secure default_input_method").strip(); sh("ime set hbtest.seeder/.TypeIme"); time.sleep(1.5)
        sh("am broadcast -a hbtest.TYPE --es t " + base64.b64encode(text.encode()).decode()); time.sleep(.7); sh(f"ime set {old}")
    time.sleep(1.8); check(); shot("geschrieben-" + text)
def field(nth=0, pic=True):
    f = [e for e in tree().iter("node") if e.get("class", "").endswith("EditText")]
    if len(f) <= nth: log("!! kein Eingabefeld"); see(); return False
    b = box(f[nth]); log(f"FELD {nth} '{f[nth].get('text')}'"); sh("input tap %d %d" % ((b[0]+b[2])//2, (b[1]+b[3])//2)); after("feld", pic); return True
def key_enter(): sh("input keyevent ENTER"); after("enter", True)
def hide_keyboard():
    if "mInputShown=true" in sh("dumpsys input_method"): sh("input keyevent BACK"); time.sleep(.7)
def say(text):
    """Was die Spracheingabe beim nächsten Mal versteht; None = Abbruch."""
    sh("settings put global hb_say " + (base64.b64encode(text.encode()).decode() if text else "null")); log("SPRACHE liefert:", text)
def wait(label, s=30):
    e = time.time() + s
    while time.time() < e:
        if find(label): log(f"   '{label}' ist da"); return True
        time.sleep(1)
    log(f"!! '{label}' kam nicht in {s} s"); shot("wartet-" + label); return False
def start(pic=True, wait_s=5):
    sh(f"am force-stop {P}"); sh(f"am start -W -n {P}/.MainActivity"); after("start", pic, wait_s)
def font(scale): sh(f"settings put system font_scale {scale}"); log("SCHRIFT", scale); time.sleep(3)
def prefs(**kv):
    """Einstellung direkt setzen (App wird beendet, danach start()). Werte: str, int, float, bool."""
    sh(f"am force-stop {P}"); f = "shared_prefs/healthbuddy.xml"; x = sh(f"run-as {P} cat {f}")
    r = ET.fromstring(x)
    for k, v in kv.items():
        for e in [e for e in r if e.get("name") == k]: r.remove(e)
        tag = "boolean" if isinstance(v, bool) else "int" if isinstance(v, int) else "float" if isinstance(v, float) else "string"
        e = ET.SubElement(r, tag, name=k)
        if tag == "string": e.text = v
        else: e.set("value", str(v).lower())
    adb("shell", f"run-as {P} sh -c 'cat > {f}'", inp=b"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n" + ET.tostring(r, encoding="unicode").encode()); log("PREFS", kv)
def pref(k):
    r = ET.fromstring(sh(f"run-as {P} cat shared_prefs/healthbuddy.xml")); e = next((e for e in r if e.get("name") == k), None)
    return None if e is None else (e.text if e.tag == "string" else e.get("value"))
def design(name): prefs(design_choice=name); start()   # CLASSIC COCKPIT DREHRAD BAUSTEINE KACHELRAD
def share(path):
    """Bild (im Repo) an die App teilen, wie aus Google Fotos."""
    adb("push", path, "/sdcard/Pictures/" + os.path.basename(path)); sh("content call --method scan_volume --uri content://media --arg external_primary"); time.sleep(2)
    q = sh("content query --uri content://media/external/images/media --projection _id:_display_name"); i = re.findall(r"_id=(\d+), _display_name=" + re.escape(os.path.basename(path)), q)
    sh(f"am start -W -a android.intent.action.SEND -t image/jpeg --eu android.intent.extra.STREAM content://media/external/images/media/{i[-1]} --grant-read-uri-permission -n {P}/.MainActivity"); after("geteilt", True, 4)
def step(title): log("=" * 8, title)

def grant():
    m = open("app/src/main/AndroidManifest.xml").read()
    for p in re.findall(r"uses-permission\s+android:name=\"([\w.]+)", m): sh(f"pm grant {P} {p}")
def install(perms=True):
    log(adb("install", "HealthBuddy.apk", t=300).decode()[-200:])
    if perms: grant()
def prepare(design="KACHELRAD", sex="MALE", watch=True, days=30, scale=1.3, **over):
    """App mit 30 Tagen Essen, Gewicht, Sport, Stimmung (und Uhrdaten) wie bei einem echten Nutzer."""
    install()
    if watch:
        log(adb("install", "-g", "test-seeder.apk", t=120).decode()[-100:])
        for p in re.findall(r"android.permission.health.\w+", open("seeder/src/main/AndroidManifest.xml").read()): sh(f"pm grant hbtest.seeder {p}")
        sh(f"am start -W -n hbtest.seeder/.SeedActivity --ei days {days}")
        for _ in range(60):
            s = adb("logcat", "-d", "-s", "SEED").decode()
            if "FERTIG" in s or "FEHLER" in s: break
            time.sleep(1)
        log("UHRDATEN", s[-300:])
    sh("ime enable hbtest.seeder/.TypeIme")
    open("/tmp/sicherung.json", "w").write(fixture.build(design, sex, days, **over)); adb("push", "/tmp/sicherung.json", "/sdcard/Download/sicherung.json")
    sh(f"am start -W -n {P}/.MainActivity"); time.sleep(6)
    prefs(plan_done=True, listen_on_open=False, design_choice="CLASSIC"); start(True)
    tap("Einstellungen", pic=False)
    for _ in range(6): sh("input swipe 480 1700 480 300 180"); time.sleep(.3)
    for _ in range(14):
        if find("Einlesen", exact=True): break
        down(False, 1000)
    tap("Einlesen", exact=True, wait=3)
    if not find("sicherung.json"): tap("Root-Verzeichnis", pic=False); tap("Downloads", wait=2)
    tap("sicherung.json", wait=3)
    time.sleep(15); shot("eingelesen"); log("Backup eingelesen, Stand:", re.findall(r"foods|Mittag", texts())[:1], "Design", pref("design_choice"))
    font(scale); start(); see("Startseite")
def setup():
    for c in ("root",): adb(c); time.sleep(3)
    adb("wait-for-device")
    sh("wm size 960x2142; wm density 360; settings put global hide_error_dialogs 1; settings put secure show_ime_with_hard_keyboard 1; settings put secure immersive_mode_confirmations confirmed")
    sh("setprop persist.sys.timezone Europe/Berlin; service call alarm 3 s16 Europe/Berlin; settings put system time_12_24 24")
    sh("settings put global auto_time 0; setprop persist.sys.locale de-DE; setprop ctl.restart zygote"); time.sleep(20)
    for _ in range(90):
        if sh("getprop sys.boot_completed").strip() == "1" and "Displays" in sh("dumpsys window displays | head -3") + "Displays" and sh("pm path android").strip(): break
        time.sleep(1)
    time.sleep(12); sh("pm disable-user com.google.android.googlequicksearchbox; pm disable-user com.google.android.tts"); sh("input keyevent 82")
    sh("cmd alarm set-timezone Europe/Berlin; settings put global auto_time 0; settings put global auto_time_zone 0"); time.sleep(1)
    sh(f"cmd alarm set-time {fixture.ms(fixture.dt.date(2026, 12, 29), 18, 30)}"); time.sleep(1)
    log("GERÄT", sh("wm size; wm density; date; getprop persist.sys.locale").replace("\n", " "))

if __name__ == "__main__":
    sys.modules["hb"] = sys.modules["__main__"]
    subprocess.run("pip install -q pillow --break-system-packages", shell=True)
    try:
        setup(); exec(compile(open("tools/emu/user_script.py").read(), "user_script.py", "exec"), globals())
    except BaseException: log("!!!! SKRIPTFEHLER", traceback.format_exc())
    check(); log("ENDE, Abstürze:", crashes)
