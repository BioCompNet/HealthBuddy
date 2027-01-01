package de.healthbuddy.app.update

import android.content.Context
import androidx.annotation.DrawableRes
import de.healthbuddy.app.R
import java.time.LocalDate

/** Wohin „Ausprobieren“ führt. */
enum class NewsTarget { FRIDGE, SCAN, COACH, UPDATE, BACKUP, WEIGHT, PROTEIN, TREND, FASTING, PHOTOS, SUGGEST, RECOVERY, WEEK, WATER, BODY, DESIGN, RECIPES, MOOD, CYCLE, SPORT_CREDIT, STRETCH, GYM, TRAINER, START, GROQ }

/** Eine Neuerung. [id] bleibt für immer gleich, daran merkt sich die App, was schon gezeigt wurde. */
data class NewsItem(
    val id: String, val date: LocalDate, val emoji: String, val title: String, val text: String,
    val target: NewsTarget? = null, @DrawableRes val image: Int? = null,
)

/**
 * Alles, was die App dazubekommen hat, Neuestes zuerst.
 * Bei jeder neuen Funktion oben ergänzen, mit dem Datum der Veröffentlichung. NEUIGKEITEN.txt gehört zum
 * neuesten Datum; NewsTest prüft, dass jeder Punkt dort hier mit demselben Emoji vorkommt.
 */
object Changelog {
    private fun dec(day: Int) = LocalDate.of(2026, 12, day)

    private fun jan(day: Int) = LocalDate.of(2027, 1, day)

    val items: List<NewsItem> = listOf(
        NewsItem("kochbuch-qr", jan(2), "📖", "Rezepte aus dem Kochbuch scannen", "Scanne den QR-Code im Familien-Kochbuch oder tippe auf den Link daneben. Du siehst Name und Nährwerte, stellst Portionen, halbe Portionen oder Gramm ein und trägst mit dem Haken ein. Fehlt ein Wert im Code, steht da „unbekannt“.", NewsTarget.SCAN),
        NewsItem("groq-anleitung", jan(1), "👋", "Kostenlose KI in drei Schritten", "Wer die App neu installiert, bekommt beim Start eine kurze Anleitung: bei Groq anmelden, Schlüssel kopieren, einfügen. Die App prüft ihn und schaltet Groq ein. Später findest du sie in den Einstellungen bei der KI.", NewsTarget.GROQ),
        NewsItem("startknopf", jan(1), "▶️", "Ein Knopf für alle Trainings", "Auf der Sportseite steht in der Mitte jetzt Start statt Plus. Dahinter liegen Dehnen, Laufen, Schwimmen und Gym, am Rad nach Sportart sortiert. Was du oft machst, bekommt einen Stern und steht vorn. Ohne Uhr trainiert? „Nachtragen“ liegt auf derselben Seite.", NewsTarget.START),
        NewsItem("jetzt-dran", jan(1), "⚡", "Die Sportseite ist aufgeräumt", "Oben steht, was gerade passt: das geplante Training, Dehnen nach dem Sport oder Kraft, wenn diese Woche noch etwas fehlt. Darunter nur noch heute, die Woche, dein Plan und die Erholung. Die anderen Kacheln holst du über „Umbauen“ zurück.", NewsTarget.START),
        NewsItem("edeka-baecker", jan(1), "🥐", "Edeka und Bäcker in der Suche", "Unter dem Suchfeld wählst du jetzt den Laden: Lidl, Aldi, Rewe, Penny, Netto, Edeka oder Bäcker. Hefezopf, Brezel, Zimtschnecke und mehr zählst du in Scheiben oder Stück. Die Werte vom Bäcker sind Durchschnittswerte, Geschätztes ist gekennzeichnet."),
        NewsItem("egym-foto", dec(31), "📲", "EGYM vom Bildschirmfoto und deine Maximalkraft", "Mach in der EGYM-App ein Bildschirmfoto und teile es mit HealthBuddy oder wähl es im Gym unter „Foto“ aus. Dein Handy liest Geräte und Gewichte, du prüfst sie und tippst auf den Haken. Unter „Kraft“ siehst du, wie sich die Werte aus deinen Krafttests über die Monate entwickeln.", NewsTarget.GYM),
        NewsItem("gym", dec(31), "🏋️", "Gym-Tracker", "Zwei fertige Pläne, dein eigener oder der EGYM-Zirkel. Das Gewicht vom letzten Mal steht schon da, du drehst es am Rad und tippst in die Mitte. Danach läuft die Pause ab und meldet sich. Die Figur zeigt jede Übung. Zeichnet deine Uhr mit, zählt das Training nur einmal.", NewsTarget.GYM),
        NewsItem("dehnen", dec(31), "🙆", "Dehnen zum Mitmachen", "Programme für morgens, fürs Büro, nach Gym, Schwimmen oder Volleyball, abends und für den Rücken, oder dein eigenes. Eine große Figur macht jede Übung vor, das Rad geht beim Einatmen auf und beim Ausatmen zu, eine Stimme sagt die Übungen an. Danach steht es als Training da.", NewsTarget.STRETCH),
        NewsItem("trainer", dec(31), "🎽", "Lauftrainer und Schwimmtrainer", "Vom Gehen zum Laufen, geführt mit Stimme und Vibration, auch mit dem Handy in der Tasche. Fürs Schwimmen gibt es fertige Einheiten, einen Merkzettel für den Beckenrand und Technikübungen. Beide teilen sich eine Woche und passen sich deinen Antworten an.", NewsTarget.TRAINER),
        NewsItem("trainingsseite", dec(31), "🏊", "Eine eigene Seite für jedes Training", "Tippe auf ein Training: Du siehst Strecke, Tempo und Puls im Vergleich zu deinen letzten Malen, deinen Fortschritt über 12 Wochen, deine Bestwerte und einen Vorschlag für das nächste Mal. Fehlt die Strecke, trägst du sie dort ein."),
        NewsItem("kcal-immer", dec(31), "🔥", "Gegessen von deinem Ziel, überall", "Jede Kachel mit Mahlzeiten zeigt jetzt „1.240 von 2.240 kcal“ für den Tag, dazu bei Früh, Mittag, Abend und Snacks den Anteil. Dieselbe Zeile steht über der Mahlzeitenliste und beim Eintragen, an vergangenen Tagen mit deren Werten."),
        NewsItem("schritte-sport", dec(31), "👟", "Schritte auf der Sportkachel", "Auf der Sportkachel stehen immer auch deine Schritte von heute, in jeder Größe und auch an Tagen ohne Training."),
        NewsItem("hand-am-rad", dec(31), "✍️", "Von Hand eintragen ohne Fenster", "Du tippst Kalorien und Nährwerte jetzt direkt auf der Essensseite, auf großen Ziffern an der Stelle des Rads. Danach erscheint dort das Rad für die Menge. In „Bausteine“ und „Cockpit“ sieht es passend dazu aus."),
        NewsItem("menge-einmal", dec(31), "🎯", "Menge nur noch einmal wählen", "Von Hand gibst du nur noch die Werte ein, die Menge stellst du danach am Rad, mit Plus und Minus oder als Zahl ein. Bekannte Lebensmittel und Gerichte führen direkt dorthin. „Gesamte Menge“ wird gleich eingetragen."),
        NewsItem("grosse-schrift", dec(30), "🔠", "Große Schrift ohne abgeschnittene Texte", "Bei großer Systemschrift werden Texte jetzt passend kleiner oder brechen um, statt mit „…“ zu enden. Das gilt für Kacheln, Listen, Knöpfe, Einstellungen und das Widget."),
        NewsItem("werte-stimmen", dec(30), "🛠️", "Genauere Werte", "Anderthalb Portionen vom Rezept zählen genau einmal. Zwei Trainings, die sich nur kurz überschneiden, bleiben beide stehen. Die Schlaf-Kachel zeigt die geschlafene Zeit ohne Wachzeiten, wie die Schlafseite."),
        NewsItem("fotos-kamera", dec(30), "📸", "Fotos direkt auf der Fotoseite", "Unter „Fotos“ kannst du jetzt gleich eins machen oder aus der Galerie wählen, auch wenn noch keins da ist."),
        NewsItem("mengen-masse", dec(29), "🤏", "Handvoll statt Gramm", "Beim Einstellen der Menge stehen jetzt passende Maße zum Antippen: Handvoll, Scheibe, Portion oder die ganze Packung. Noch einmal tippen macht zwei daraus. Ganz genau geht es weiter mit dem Rad."),
        NewsItem("suche-sofort", dec(29), "🔎", "Vorschläge schon beim Tippen", "Das Suchfeld steht jetzt immer oben auf der Essen-Seite. Beim Tippen erscheinen deine Lebensmittel, allgemeine und die von Lidl, Aldi, Rewe, Penny und Netto. Antippen, Menge einstellen, fertig."),
        NewsItem("rezept-screenshot", dec(29), "🧇", "Rezepte vom Screenshot, auch doppelt", "Die App liest Rezepte jetzt auch von Webseiten: Screenshot auswählen oder mit HealthBuddy teilen. Danach sagst du, ob du die halbe, doppelte oder dreifache Menge gemacht hast und wie viele Portionen es wurden.", NewsTarget.RECIPES),
        NewsItem("sport-prozent", dec(29), "🏃", "Sport-Kalorien in Prozent", "Stell frei ein, wie viel von deinen Sport-Kalorien zum Tagesbudget dazukommt: jeder Wert von 0 bis 100 %, mit dem Regler oder als Zahl. Dein bisheriger Wert bleibt.", NewsTarget.SPORT_CREDIT),
        NewsItem("supermarkt", dec(29), "🛒", "Supermarkt-Produkte beim Tippen", "Tippe „skyr“ oder „lidl skyr“: Unter den allgemeinen Lebensmitteln stehen jetzt auch Marken und Produkte von Lidl, Aldi und Rewe, mit den Werten der Packung. Die Produkte liegen auf dem Handy. Was fehlt, suchst du im Internet oder scannst es."),
        NewsItem("coach-stimme", dec(29), "🎤", "Coach per Stimme fragen", "Tippe beim Coach auf das Mikrofon und sag deine Frage. Sie geht direkt los, ohne Bestätigen. Sobald du tippst, wird aus dem Mikrofon „Senden“.", NewsTarget.COACH),
        NewsItem("rezeptfoto", dec(29), "📖", "Rezept fotografieren", "Kochbuch oder Zettel fotografieren: Die App liest die Zutaten, rechnet Kalorien und alle Nährwerte aus und fragt, wie viele Portionen es werden. Danach steht es in „Meine Rezepte“.", NewsTarget.RECIPES, R.drawable.news_rezeptfoto),
        NewsItem("essen-tag", dec(29), "🥪", "Essen nach Mahlzeiten", "Die Essen-Seite zeigt deinen Tag nach Frühstück, Mittag, Abend und Snacks, mit allem, was du gegessen hast. Zum Ändern antippen."),
        NewsItem("nachtragen", dec(29), "⏪", "Essen und Sport nachtragen", "Beim Eintragen wählst du oben heute, gestern oder einen Tag aus dem Kalender, für Sagen, Foto, Scan und Suche. Hat die Uhr das Training schon, fragt die App nach."),
        NewsItem("stimmung", dec(29), "🙂", "Wie geht’s dir?", "Einmal am Tag antippen, wie es dir geht. Gefühle, Energie, Stress und eine Notiz nur, wenn du magst. Nach 14 Tagen siehst du, was dir guttut: Schlaf, Sport oder weniger Stress.", NewsTarget.MOOD),
        NewsItem("gut-fuer-dich", dec(29), "🌬️", "Gut für dich", "Durchatmen, Muskeln lösen, drei gute Dinge oder Gedanken loswerden: kurze Übungen für schwere Tage, und eine Nummer, wenn du lieber mit einem Menschen redest.", NewsTarget.MOOD),
        NewsItem("zyklus", dec(29), "🩸", "Zyklus und Periode", "Periode und Beschwerden eintragen, Kalender ansehen, und die nächste Periode als Zeitraum geschätzt. Bei „weiblich“ ist der Bereich da, sonst schaltest du ihn bei „Deine Daten“ ein.", NewsTarget.CYCLE),
        NewsItem("kachelgroessen", dec(29), "🧩", "Größere Kachel, mehr Info", "Klein zeigt nur das Wichtigste. Hoch, breit oder groß kommen Schlafphasen, Wochenbalken, Mahlzeiten und mehr dazu, im Kachelrad und in den Bausteinen.", NewsTarget.DESIGN),
        NewsItem("kacheln-halten", dec(29), "👆", "Kacheln direkt verschieben", "Halte eine Kachel gedrückt und zieh sie an ihren Platz. Die Größe wählst du danach unten.", NewsTarget.DESIGN),
        NewsItem("tage-am-rad", dec(29), "🗂️", "Rad halten zeigt die Tage", "Halte Essen, Sport, Schlaf oder Körper auf dem Rad gedrückt: Du blätterst durch genau diese Tage, mit zwei Wochen als Übersicht.", NewsTarget.DESIGN),
        NewsItem("kachelrad", dec(29), "🎡", "Neues Design: Kachelrad", "Unten drehst du am Rad, oben stehen Kacheln. Jeder Bereich hat eigene: verschieben, größer machen, wegnehmen oder neue vom Rad holen. Es ersetzt den Wochenplan.", NewsTarget.DESIGN),
        NewsItem("koerper-rad", dec(29), "📏", "Körper messen mit dem Rad", "Im Kachelrad und im Drehrad wird das Rad zum Maßband für Gewicht und alle sieben Umfänge. Der letzte Wert ist schon eingestellt.", NewsTarget.DESIGN),
        NewsItem("koerper-vorhersage", dec(29), "🔮", "Statistiken und Vorhersagen", "Dreh in die Zukunft: Gewicht, Bauch und Zieltag, immer mit Spanne. Dazu Bauch im Verhältnis zur Größe, Fettanteil und wie viel Umfang schon weg ist.", NewsTarget.DESIGN),
        NewsItem("ueberblick", dec(29), "👀", "Überblick auf einen Blick", "In den neuen Designs siehst du Schlaf, Sport, Eiweiß, Gewicht und mehr sofort auf dem Start. Das Drehrad hat dafür ein eigenes Feld und zeigt die Werte schon auf dem Rad.", NewsTarget.DESIGN),
        NewsItem("vortage", dec(29), "📅", "Vortage ansehen und ändern", "Tippe in einem neuen Design auf einen Tag: Du siehst Essen, Sport, Schlaf, Schritte und Gewicht und kannst Mahlzeiten ändern oder löschen.", NewsTarget.DESIGN),
        NewsItem("alle-trainings", dec(29), "🏅", "Alle Trainings und Nächte", "Die letzten 12 Wochen Sport nach Wochen sortiert, mit Filter nach Sportart. Bei den Nächten klappst du jede einzeln auf.", NewsTarget.DESIGN),
        NewsItem("designs", dec(29), "🎨", "Vier neue Designs", "Cockpit, Drehrad, Bausteine und Kachelrad: Wechsle in den Einstellungen, sooft du willst. Deine Daten bleiben gleich, und das bisherige Design ist weiter da.", NewsTarget.DESIGN),
        NewsItem("wochenplan", dec(29), "🗓️", "Woche planen", "Im Design „Kachelrad“ planst du Abendessen und Sport, tauschst Tage durch Ziehen und bekommst die Einkaufsliste dazu.", NewsTarget.DESIGN),
        NewsItem("ans-bett", dec(29), "🌙", "Erinnerung ans Bett", "Auf den Schlafseiten der neuen Designs kannst du dich eine halbe Stunde vor deiner Schlafenszeit erinnern lassen.", NewsTarget.DESIGN),
        NewsItem("update-fragen", dec(29), "📲", "Die App fragt nach Updates", "Beim Öffnen sieht die App selbst nach, ob es eine neue Version gibt, und fragt dich dann einmal.", NewsTarget.UPDATE),

        NewsItem("sammeln", dec(28), "🧺", "Mehrere Sachen auf einmal", "Leg beim Eintragen alles nacheinander dazu, prüfe es und trag es am Ende mit einem Knopf ein."),
        NewsItem("meine-gerichte", dec(28), "🍽️", "Meine Gerichte", "Was du einmal eingetragen hast, bleibt gemerkt. Beim Eintragen führt „Alle ansehen“ zur ganzen Liste mit Suche."),
        NewsItem("gerichte-sagen", dec(28), "🎙️", "Deine Gerichte beim Sagen", "Nennst du ein Gericht, das du als ganze Portion eingetragen hast, oder einen Favoriten, nimmt die App deine eigenen Werte."),
        NewsItem("scan-merken", dec(28), "🏷️", "Gescanntes steht oben", "Produkte, die du scannst oder selbst anlegst, merkt sich die App. In der Suche kommen sie vor allen anderen, mit deiner letzten Menge."),
        NewsItem("was-ist-neu", dec(27), "✨", "Was ist neu?", "Nach jedem Update siehst du kurz, was dazugekommen ist. Die ganze Liste findest du in den Einstellungen bei „App-Version“."),
        NewsItem("umzug", dec(27), "💾", "Umzug aufs neue Handy", "Die Sicherung enthält jetzt auch Essen, Sport, Gewicht und Fortschrittsfotos. Beim Einlesen wird nichts doppelt.", NewsTarget.BACKUP, image = R.drawable.news_sicherung),

        NewsItem("kuehlschrank", dec(23), "🧊", "Kühlschrankfoto", "Fotografiere Kühlschrank oder Vorrat. Die App sagt dir, was heute noch passt, oder ehrlich, dass nichts passt.", NewsTarget.FRIDGE, image = R.drawable.news_kuehlschrank),
        NewsItem("scan", dec(23), "🏷️", "Barcode scannen", "Kennt die App ein Produkt nicht, fotografierst du einmal die Nährwerttabelle. Danach reicht der Barcode.", NewsTarget.SCAN, image = R.drawable.news_scan),
        NewsItem("coach-experte", dec(23), "💬", "Coach als Experte", "Frag zu Ernährung, Fitness, Schlaf, Gesundheit oder Routine. Die Antworten zeigen ihre Quellen.", NewsTarget.COACH, image = R.drawable.news_coach),
        NewsItem("update-knopf", dec(23), "📲", "Update per Knopf", "Neue Versionen lädst du direkt in der App. Deine Daten bleiben erhalten.", NewsTarget.UPDATE),

        NewsItem("pro-100g", dec(22), "🥫", "Eigene Lebensmittel pro 100 g", "Werte einmal von der Packung abtippen, danach nur noch die Menge wählen. Du findest sie beim Eintragen unter „Meine Lebensmittel“.", image = R.drawable.news_lebensmittel),
        NewsItem("antippen", dec(22), "👆", "Alles lässt sich antippen", "Tippe auf eine Zahl und du siehst mehr dazu, zum Beispiel beim Gewicht.", NewsTarget.WEIGHT, image = R.drawable.news_gewicht),

        NewsItem("eiweiss-ampel", dec(21), "🥚", "Eiweiß-Ampel", "Zeigt bei jedem Essen und jeder Mahlzeit, ob genug Eiweiß drin ist.", NewsTarget.PROTEIN, image = R.drawable.news_eiweiss),
        NewsItem("prognose", dec(21), "📈", "Bedarf & Prognose", "Rechnet aus deinen echten Werten, wie viel du verbrauchst und wann du dein Ziel erreichst.", NewsTarget.TREND, image = R.drawable.news_prognose),
        NewsItem("was-noch", dec(21), "🍽️", "Was esse ich noch?", "Vorschläge, die heute noch zu deinen Kalorien und deinem Eiweiß passen.", NewsTarget.SUGGEST),
        NewsItem("rezepte", dec(21), "🍳", "Rezepte und Speisekarte", "Eigene Rezepte portionsweise eintragen, im Restaurant die Speisekarte fotografieren. Beides findest du beim Eintragen einer Mahlzeit.", image = R.drawable.news_rezepte),
        NewsItem("fasten", dec(21), "⏱️", "Fastenfenster", "Zeigt, wie lange du schon fastest. Du schaltest es nur ein, wenn du es möchtest.", NewsTarget.FASTING, image = R.drawable.news_fasten),
        NewsItem("fortschrittsfotos", dec(21), "📸", "Fortschrittsfotos", "Fotos von dir mit dem Gewicht des Tages, nebeneinander zum Vergleichen.", NewsTarget.PHOTOS),
        NewsItem("figur", dec(21), "🧍", "Figur und Farben", "Deine Figur passt sich deinem Gewicht an. In den Einstellungen gibt es mehrere Farbschemas.", NewsTarget.BODY),

        NewsItem("erholung", dec(20), "🚦", "Erholungs-Ampel", "Vergleicht Schlaf und Puls mit deinem eigenen Normalbereich, mit Hinweis, falls du krank wirst.", NewsTarget.RECOVERY),
        NewsItem("wochenbericht", dec(20), "🗓️", "Wochenbericht", "Deine Woche auf einer Seite.", NewsTarget.WEEK, image = R.drawable.news_woche),
        NewsItem("trinken", dec(20), "💧", "Trinken", "Ein Tipp trägt ein Glas ein. An Sporttagen steigt das Ziel.", NewsTarget.WATER),
    )

    /** Was noch nicht gezeigt wurde. [seen] = null: diese App kennt das Fenster noch nicht, dann zählt nur das neueste Datum. */
    fun unseen(seen: Set<String>?, freshInstall: Boolean, all: List<NewsItem> = items): List<NewsItem> = when {
        seen != null -> all.filter { it.id !in seen }
        freshInstall -> emptyList()
        else -> all.filter { it.date == all.first().date }
    }
}

/** Merkt sich, welche Neuerungen das Fenster nach einem Update schon gezeigt hat. */
class NewsStore(context: Context) {
    private val sp = context.getSharedPreferences("healthbuddy_update", Context.MODE_PRIVATE)

    /** Neu seit dem letzten Update; bleibt bis zum Beenden der App gleich, damit die Liste „neu“ zeigen kann. */
    val fresh: List<NewsItem>

    /** Das Fenster wurde noch nicht gezeigt. */
    var pending: Boolean
        private set

    init {
        val seen = sp.getStringSet(KEY, null)?.toSet()
        val freshInstall = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).let { it.firstInstallTime == it.lastUpdateTime }
        }.getOrDefault(true)
        fresh = Changelog.unseen(seen, freshInstall)
        pending = fresh.isNotEmpty()
        if (!pending) markSeen()
    }

    fun markSeen() {
        pending = false
        sp.edit().putStringSet(KEY, Changelog.items.map { it.id }.toSet()).apply()
    }

    private companion object { const val KEY = "news_seen" }
}
