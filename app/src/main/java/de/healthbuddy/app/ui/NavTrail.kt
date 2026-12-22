package de.healthbuddy.app.ui

/** Ein Ort in der App: Reiter und (falls offen) die Seite darüber. [id] ist je Besuch eindeutig. */
data class Place(val tab: Int = 0, val detail: String? = null, val id: Int = 0)

/** Der Weg durch die App, damit „Zurück“ dorthin führt, wo man herkam, und nicht immer zur Startseite. */
data class NavTrail(val here: Place = Place(), private val past: List<Place> = emptyList(), private val lastId: Int = 0) {
    val canGoBack: Boolean get() = past.isNotEmpty()

    /** Reiter unten angetippt: neuer Anfang, der alte Weg ist vergessen. */
    fun start(tab: Int) = NavTrail(Place(tab, null, lastId + 1), emptyList(), lastId + 1)

    fun go(tab: Int, detail: String?): NavTrail =
        if (here.tab == tab && here.detail == detail) this
        else NavTrail(Place(tab, detail, lastId + 1), past + here, lastId + 1)

    fun back(): NavTrail = if (past.isEmpty()) this else NavTrail(past.last(), past.dropLast(1), lastId)
}
