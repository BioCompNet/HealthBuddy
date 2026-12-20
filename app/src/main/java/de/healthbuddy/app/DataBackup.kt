package de.healthbuddy.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sichert Profil, Ziele, Körpermaße und Kostenverlauf als JSON-Datei und liest sie wieder ein.
 * Essen, Sport und Gewicht liegen in Health Connect und bleiben dort ohnehin erhalten.
 * Der Gemini-Schlüssel wird bewusst nicht exportiert.
 */
object DataBackup {
    private val FILES = listOf("healthbuddy", "healthbuddy_costs", "healthbuddy_body")
    private val SECRET_KEYS = setOf("gemini_key", "groq_key")

    fun toJson(context: Context): String {
        val root = JSONObject().put("app", "HealthBuddy").put("version", 1)
        val files = JSONObject()
        for (name in FILES) {
            val obj = JSONObject()
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (k, v) ->
                if (k in SECRET_KEYS || v == null) return@forEach
                val typed = JSONObject()
                when (v) {
                    is Boolean -> typed.put("t", "b").put("v", v)
                    is Int -> typed.put("t", "i").put("v", v)
                    is Long -> typed.put("t", "l").put("v", v)
                    is Float -> typed.put("t", "f").put("v", v.toDouble())
                    is String -> typed.put("t", "s").put("v", v)
                    is Set<*> -> typed.put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                    else -> return@forEach
                }
                obj.put(k, typed)
            }
            files.put(name, obj)
        }
        return root.put("prefs", files).toString(2)
    }

    /** Liest eine Sicherung ein. Gibt die Zahl der übernommenen Werte zurück. */
    fun fromJson(context: Context, json: String): Int {
        val root = JSONObject(json)
        require(root.optString("app") == "HealthBuddy") { "Das ist keine HealthBuddy-Sicherung." }
        val files = root.getJSONObject("prefs")
        var count = 0
        for (name in FILES) {
            val obj = files.optJSONObject(name) ?: continue
            val ed = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            obj.keys().forEach { k ->
                if (k in SECRET_KEYS) return@forEach
                val typed = obj.getJSONObject(k)
                when (typed.getString("t")) {
                    "b" -> ed.putBoolean(k, typed.getBoolean("v"))
                    "i" -> ed.putInt(k, typed.getInt("v"))
                    "l" -> ed.putLong(k, typed.getLong("v"))
                    "f" -> ed.putFloat(k, typed.getDouble("v").toFloat())
                    "s" -> ed.putString(k, typed.getString("v"))
                    "set" -> {
                        val arr = typed.getJSONArray("v")
                        ed.putStringSet(k, (0 until arr.length()).map { arr.getString(it) }.toSet())
                    }
                    else -> return@forEach
                }
                count++
            }
            ed.commit()
        }
        return count
    }

    fun write(context: Context, uri: Uri) {
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(toJson(context).toByteArray()) }
    }

    fun read(context: Context, uri: Uri): Int {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        return fromJson(context, text)
    }
}
