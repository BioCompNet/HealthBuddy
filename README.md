# HealthBuddy

Persönliche Android-App zum Abnehmen: Essen und Sport schnell eintragen (auch per Sprache),
Fitness-Tracker-Daten über **Health Connect** auslesen und die Kalorienbilanz im Blick behalten.

## Was die App kann

- **Heute:** Kalorien-Ring (Budget + Sport − Gegessen), Schritte, Essen und Training des Tages, Gewicht.
- **Essen per Sprache:** „Hey Google, öffne HealthBuddy“ → App hört sofort zu → „2 Brötchen mit Salami“ →
  die KI zerlegt das in Lebensmittel mit Kalorien, liest das Ergebnis vor → „Ja“ trägt es ein.
- **Essen per Foto:** Kamera-Knopf, Galerie, „Teilen → HealthBuddy“ aus Google Fotos, oder automatisch:
  neue Kamerafotos werden lokal (ML Kit, ohne Internet) auf Essen geprüft, dann kommt eine Benachrichtigung.
- **KI umschaltbar:** Gemini Nano direkt auf dem Pixel (kostenlos, offline) oder Gemini Cloud
  (API-Schlüssel aus Google AI Studio). „Automatisch“ nimmt lokal und fällt sonst auf die Cloud zurück.
  Für Nano ergänzt eine kleine Nährwerttabelle die Kalorien häufiger Lebensmittel.
- **Supermarkt-Produkte beim Tippen:** Marken und Eigenmarken (Lidl, Aldi, Rewe, Penny, Netto, Edeka) aus einem Auszug von
  [Open Food Facts](https://world.openfoodfacts.org) (Lizenz [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)).
  Die Datei wird mit `scripts/build_products.py` gebaut, liegt im Ordner `produkte` und wird von der App getrennt geladen.
- **Bäcker:** lose Backwaren in `app/src/main/assets/baecker.tsv`, Durchschnittswerte aus dem BLS mit üblichen Größen.
- **Kostentracker:** jede Cloud-Anfrage wird mit den Tokenzahlen aus der Antwort berechnet;
  heute/Monat, Monatslimit mit Warnung ab 80 % und Rückfrage ab 100 %. Preise in den Einstellungen anpassbar.
- **Health Connect:** liest Schritte, Kalorien, Trainings und Gewicht deiner Uhr (Zepp/Amazfit) und speichert
  eigene Einträge (Essen mit Makros, Sport, Gewicht) dort.
- **Verlauf:** Kalorien-Balken der letzten 14 Tage, Gewichtskurve 90 Tage, Trend und Zielprognose.
- **Schnellzugriff:** Homescreen-Widget (Sprechen/Foto), Schnellkachel „Essen eintragen“,
  App-Shortcuts (lange aufs Symbol drücken).

- **Gemini-Anbindung vorbereitet (AppFunctions):** Funktion „Mahlzeit eintragen“ ist eingebaut. Damit
  Gemini sie nutzen darf, braucht es die Freischaltung im Google-Programm
  (https://connected.google.com/console/help/?apply). Lokal prüfen:
  `adb shell cmd app_function list-app-functions --package de.healthbuddy.app`

## Installieren

### Variante A: fertige APK von GitHub (ohne Android Studio)

1. Am Handy [HealthBuddy.apk](https://github.com/BioCompNet/HealthBuddy/releases/download/app/HealthBuddy.apk) laden und öffnen.
   Android fragt einmal, ob die Quelle Apps installieren darf: erlauben.
2. Danach meldet die App neue Versionen selbst („Neue Version da“ auf der Startseite). Angeboten wird,
   was auf `main` zusammengeführt ist; den Text dazu liefert `NEUIGKEITEN.txt`.

Signiert wird in GitHub Actions mit dem Secret `SIGNING_KEY` (`scripts/sign-apk.sh`). Ohne diesen Schlüssel
lassen sich keine Updates mehr bauen, die über die installierte App passen: gut aufbewahren, nie einchecken.
Eine selbst gebaute APK (Variante B) hat eine andere Signatur und passt nicht über die installierte App.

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
3. Tab **Einstellungen**: Kalorienbudget und Zielgewicht setzen, KI wählen.
   - Gemini Nano: Status prüfen, ggf. „herunterladen“ tippen (läuft über den Systemdienst AICore).
   - Gemini Cloud (optional): API-Schlüssel von https://aistudio.google.com/apikey eintragen,
     „Schlüssel testen und Modelle laden“, dann **Speichern**.
4. Optional „Neue Kamerafotos automatisch prüfen“ einschalten (fragt nach Foto- und Benachrichtigungs-Zugriff).
5. Widget hinzufügen: Startbildschirm lange drücken → Widgets → HealthBuddy.
