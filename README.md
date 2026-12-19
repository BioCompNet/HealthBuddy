# HealthBuddy

Persönliche Android-App zum Abnehmen: Essen und Sport schnell eintragen (auch per Sprache),
Fitness-Tracker-Daten über **Health Connect** auslesen und die Kalorienbilanz im Blick behalten.

## Stand (Schritt 1 von 4)

- Health Connect: liest Schritte, verbrannte Kalorien, Trainings, Gewicht und Ernährung
  (z. B. von der Zepp-App einer Amazfit-Uhr) und speichert eigene Einträge dort.
- Startseite „Heute“: übrige Kalorien, gegessen, verbrannt, Schritte, Gewichtsverlauf (30 Tage).
- Essen, Sport und Gewicht von Hand eintragen, eigene Einträge löschen.
- Sprache: „Hey Google, öffne HealthBuddy“ öffnet die App direkt im Zuhör-Modus
  (abschaltbar in den Einstellungen). Langes Drücken aufs App-Symbol bietet „Essen sprechen“.
  Der erkannte Text landet im Essens-Dialog; die Kalorien trägt man in Schritt 1 noch selbst ein.

Geplant: 2. KI-Erfassung (Text/Foto → Kalorien, umschaltbar lokal Gemini Nano / Gemma / Gemini-Cloud,
mit Kostentracker), 3. Sprachsteuerung ausbauen (Widget, Schnellkachel, AppFunctions für Gemini),
4. Abnehmziel und Auswertung.

## Installieren

### Variante A: fertige APK von GitHub (ohne Android Studio)

1. Im Repo auf **Actions → Android build** gehen, den neuesten grünen Lauf öffnen.
2. Unten unter *Artifacts* `HealthBuddy-debug-apk` herunterladen und entpacken.
3. Die `.apk` aufs Handy kopieren (z. B. über Google Drive oder USB) und antippen.
   Android fragt einmal, ob die Quelle Apps installieren darf: erlauben.

### Variante B: selbst bauen mit Android Studio (Windows)

1. [Android Studio](https://developer.android.com/studio) installieren.
2. Repo klonen oder als ZIP laden, in Android Studio **Open** → Ordner `HealthBuddy` wählen.
   Beim ersten Öffnen lädt Android Studio das SDK und alle Bibliotheken (einige Minuten).
3. Am Handy **Entwickleroptionen** aktivieren (Einstellungen → Über das Telefon →
   7× auf „Build-Nummer“ tippen), dann **USB-Debugging** einschalten.
4. Handy per USB verbinden, oben das Gerät auswählen und auf ▶ **Run** klicken.

## Erster Start

1. Zugriff auf Health Connect erlauben (alle Häkchen setzen).
2. In der **Zepp-App**: Profil → Datenaustausch / Health Connect → Synchronisation einschalten,
   damit die Uhr-Daten in Health Connect landen.
3. Oben rechts ⚙️: Kalorienbudget und Zielgewicht setzen.
