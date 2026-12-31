# App auf dem Emulator durchklicken (vorübergehend)
`/home/user/emu.sh NAME skript.py` (dauert 6 bis 12 min; NAME eindeutig je Lauf) führt dein Python-Skript in GitHub Actions auf einem Android-15-Emulator
gegen die veröffentlichte APK (Build 590) aus. Ergebnis: `/home/user/runs/NAME/out/` mit `log.txt` und nummerierten JPG (960x2142, wie Pixel 9 Pro, 427 dp breit).
Bash-Timeout beachten: mit `timeout: 600000` starten oder im Hintergrund, Lauf darf höchstens ~27 min dauern (etwa 250 Schritte).

Gerätezeit: Di 29.12.2026, 18:30, deutsch. Kein Gemini Nano, kein KI-Schlüssel: KI-Antworten gibt es nicht, nur Fehlermeldungen und Offline-Wege.

Im Skript ohne import verfügbar (siehe hb.py):
- `prepare(design="KACHELRAD", sex="MALE", watch=True, scale=1.3)` zuerst: installiert, 30 Tage erfundene Daten, Schriftgröße (Pixel-Stufen 0.85 1.0 1.15 1.3 1.5 1.8 2.0). Dauert ~3 min.
- `install()` allein = frische App ohne Daten (`install(perms=False)` ohne Rechte), danach `start()`.
- `see()` schreibt alle Texte/Tippziele mit Koordinaten ins Log; `shot("name")`; `step("Überschrift")`.
- `tap("Text", nth=0, exact=False)` (sucht Text und Bildbeschreibung, False wenn nicht da, dann steht im Log, was da ist), `xy(x,y)`, `hold("Text"|(x,y))`, `move(x1,y1,x2,y2)` (halten+ziehen), `drag(...)`, `down()`/`up()` scrollen, `back()`, `home()`.
- `field(nth)` Eingabefeld antippen, `write("Käse", clear=False)`, `key_enter()`, `hide_keyboard()`.
- `say("2 Brötchen mit Salami")` legt fest, was die nächste Spracheingabe versteht (`say(None)` = abgebrochen); das Mikrofon dann selbst antippen.
- `font(1.5)`, `design("COCKPIT")` (CLASSIC COCKPIT DREHRAD BAUSTEINE KACHELRAD), `prefs(key=wert)`+`start()`, `pref("key")`, `share("pfad.jpg")`, `wait("Text", sek)`, `sh("...")`.
- Eigene Bilder für `share`/Galerie im Skript mit Pillow erzeugen. Abstürze stehen als `ABSTURZ` im Log.
Normales Python geht auch (Schleifen, if). Es gibt kein Zwischenergebnis: erst mit `see()` erkunden, dann im nächsten Lauf gezielt.

Zweig statt veröffentlichter App testen (31.12.2026): `tmp-design-test-zweig.yml` als `.github/workflows/tmp-design-test.yml` nehmen, es baut App und Hilfs-App selbst (etwa 4 min länger, dafür kann kein anderer Push die APK austauschen). Diese App hat eine kleine Build-Nummer, deshalb liegt beim ersten Start das Fenster „Neues Update“ über allem und `prepare()` findet „Einstellungen“ nicht: `pre.py` vorn an das Skript hängen und `prep2(design, schrift)` statt `prepare()` nehmen (Uhrdaten ja, eingetragenes Essen nein). Der Seeder schreibt jetzt auch Schwimmen um 15:00 (heute, vor 7, 14, 21, 28 Tagen) mit Strecke, Bahnen und Stil, vor 14 Tagen nur die Zeit.
