package com.leafvibe.leafconvert

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Base commune Leaf : interface vues Android natives, aucune dépendance externe.
 *  Données locales uniquement, journal de crash, thèmes, export/import JSON. */
abstract class LeafBase : Activity() {
    abstract val prefsName: String
    abstract val appTitle: String
    abstract val versionLabel: String
    abstract val defaultAccent: Int
    protected val prefs: SharedPreferences by lazy { getSharedPreferences(prefsName, MODE_PRIVATE) }
    protected var backAction: (() -> Unit)? = null
    private var exportText: String = ""
    private var importCallback: ((String) -> Unit)? = null

    protected val dark: Boolean get() = prefs.getBoolean("ui_dark", true)
    protected val accent: Int get() = ACCENTS.getOrElse(prefs.getInt("ui_accent", -1)) { defaultAccent }
    protected val ts: Float get() = floatArrayOf(0.9f, 1f, 1.15f, 1.3f).getOrElse(prefs.getInt("ui_text", 1)) { 1f }
    protected val bg: Int get() = if (dark) Color.rgb(13, 20, 32) else Color.rgb(244, 247, 242)
    protected val cardBg: Int get() = if (dark) Color.rgb(24, 36, 54) else Color.WHITE
    protected val ink: Int get() = if (dark) Color.WHITE else Color.rgb(24, 34, 28)
    protected val muted: Int get() = if (dark) Color.rgb(178, 192, 208) else Color.rgb(92, 108, 98)
    /** Mode calme : aucune animation. Le mode sûr l'implique. */
    protected val calm: Boolean get() = prefs.getBoolean("ui_calm", false) || prefs.getBoolean("ui_safe", false)
    /** Densité compacte : cartes plus serrées, plus de contenu visible d'un coup. */
    protected val compact: Boolean get() = prefs.getBoolean("ui_compact", false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashJournal()
    }

    private fun installCrashJournal() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val stamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())
                val entry = "$stamp · ${error.javaClass.simpleName} : ${error.message ?: ""}\n" +
                    error.stackTrace.take(6).joinToString("\n") { "  at $it" }
                val old = prefs.getString("crash_journal", "") ?: ""
                prefs.edit().putString("crash_journal", (entry + "\n\n" + old).take(12000)).commit()
            } catch (_: Exception) { }
            previous?.uncaughtException(thread, error)
        }
    }

    @Deprecated("Retour géré par l'écran courant")
    override fun onBackPressed() {
        val action = backAction
        if (action != null) { backAction = null; action() } else super.onBackPressed()
    }

    protected fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    protected fun rounded(fill: Int, radius: Int = 16, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    protected fun tv(text: String, size: Float = 15f, bold: Boolean = false, color: Int = ink): TextView =
        TextView(this).apply {
            this.text = text; textSize = size * ts; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(3), 0, dp(3)); setLineSpacing(0f, 1.12f)
        }

    protected fun btn(text: String, primary: Boolean = false, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text; isAllCaps = false; textSize = 14f * ts
            setTextColor(if (primary) Color.WHITE else ink)
            background = rounded(if (primary) accent else cardBg, 14, if (primary) null else accent)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, dp(3), dp(6), dp(3)) }
            setOnClickListener { try { action() } catch (e: Exception) { toast("Oups : " + (e.message ?: e.javaClass.simpleName)) } }
        }

    protected fun wideBtn(text: String, primary: Boolean = false, action: () -> Unit): Button =
        btn(text, primary, action).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
        }

    protected fun chip(text: String, selected: Boolean, action: () -> Unit): Button =
        btn(text, selected, action).apply { textSize = 13f * ts }

    protected fun chipRow(items: List<String>, selected: String, onPick: (String) -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEach { row.addView(chip(it, it == selected) { onPick(it) }) }
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    protected fun card(build: LinearLayout.() -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 18)
            setPadding(dp(16), dp(if (compact) 8 else 12), dp(16), dp(if (compact) 8 else 12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(if (compact) 3 else 5), 0, dp(if (compact) 3 else 5)) }
            build()
        }

    protected fun input(hint: String, value: String = "", numeric: Boolean = false, multi: Boolean = false): EditText =
        EditText(this).apply {
            this.hint = hint; setText(value); setTextColor(ink); setHintTextColor(muted)
            textSize = 15f * ts
            background = rounded(cardBg, 14, accent)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
            inputType = when {
                numeric -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
                multi -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> InputType.TYPE_CLASS_TEXT
            }
            if (multi) minLines = 3
        }

    protected fun onTextChanged(field: EditText, action: (String) -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { action(s?.toString() ?: "") }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private val debounceHandler = Handler(Looper.getMainLooper())
    private var debounceToken: Runnable? = null
    /** Comme onTextChanged, mais attend une courte pause de frappe (fluidité). */
    protected fun onTextChangedDebounced(field: EditText, delayMs: Long = 180, action: (String) -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                debounceToken?.let { debounceHandler.removeCallbacks(it) }
                val text = s?.toString() ?: ""
                val token = Runnable { action(text) }
                debounceToken = token
                debounceHandler.postDelayed(token, delayMs)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    /** Travail lourd hors du fil d'affichage, résultat revenu sur l'écran. */
    protected fun <T> runBackground(work: () -> T, done: (T) -> Unit) {
        Thread {
            val result = try { work() } catch (_: Exception) { null }
            if (result != null) runOnUiThread { if (!isFinishing && !isDestroyed) done(result) }
        }.start()
    }

    /** Écran racine : en-tête + zone défilante. Tout le contenu est visible dès l'entrée. */
    protected fun screen(subtitle: String, build: LinearLayout.() -> Unit) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(bg)
            setPadding(dp(16), dp(18), dp(16), dp(10))
        }
        root.addView(tv("🌿 $appTitle", 27f, true))
        root.addView(tv(subtitle, 14f, false, muted))
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(20)) }
        content.build()
        content.addView(tv("$appTitle · $versionLabel · données 100 % locales, aucun compte", 11f, false, muted).apply { gravity = Gravity.CENTER })
        root.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (!calm) {
            root.alpha = 0f; root.translationY = dp(10).toFloat()
            root.animate().alpha(1f).translationY(0f).setDuration(180).start()
        }
    }

    protected fun section(container: LinearLayout, title: String) {
        container.addView(tv(title, 13f, true, accent).apply { setPadding(0, dp(14), 0, dp(2)) })
    }

    protected fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    protected fun shareText(title: String, text: String) {
        try {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text), "Partager"))
        } catch (_: Exception) { toast("Partage indisponible sur cet appareil.") }
    }

    protected fun copyText(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(appTitle, text))
        toast("Copié dans le presse-papiers.")
    }

    protected fun confirm(title: String, message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Oui") { _, _ -> action() }.show()
    }

    protected fun prompt(title: String, hint: String, initial: String = "", action: (String) -> Unit) {
        val field = input(hint, initial)
        AlertDialog.Builder(this).setTitle(title).setView(field)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Enregistrer") { _, _ -> action(field.text.toString().trim()) }.show()
    }

    protected fun choose(title: String, options: List<String>, action: (String) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(options.toTypedArray()) { _, which -> action(options[which]) }.show()
    }

    // ---- Export / import JSON via le sélecteur Android (fichiers originaux intacts) ----
    protected fun exportJson(fileName: String, json: String) {
        exportText = json
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        try { startActivityForResult(intent, REQ_EXPORT) } catch (_: Exception) { toast("Export indisponible.") }
    }

    protected fun importJson(action: (String) -> Unit) {
        importCallback = action
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivityForResult(intent, REQ_IMPORT) } catch (_: Exception) { toast("Sélecteur de fichiers indisponible.") }
    }

    open fun onExtraResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean = false

    @Deprecated("API résultat d'activité")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (onExtraResult(requestCode, resultCode, data)) return
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!
        try {
            when (requestCode) {
                REQ_EXPORT -> {
                    contentResolver.openOutputStream(uri)?.use { it.write(exportText.toByteArray(Charsets.UTF_8)) }
                    toast("Sauvegarde JSON exportée.")
                }
                REQ_IMPORT -> {
                    val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                    if (text.isBlank()) toast("Fichier vide ou illisible.") else importCallback?.invoke(text)
                }
            }
        } catch (e: Exception) { toast("Échec : " + (e.message ?: "fichier illisible")) }
    }

    /** Bloc Réglages commun : thème, couleur, taille de texte, journal de crash, mode sûr. */
    protected fun settingsBlock(container: LinearLayout, rebuild: () -> Unit) {
        section(container, "⚙ RÉGLAGES & PERSONNALISATION")
        container.addView(card {
            addView(tv("Apparence", 16f, true))
            val row = LinearLayout(this@LeafBase).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(btn(if (dark) "☀ Thème clair" else "🌙 Thème sombre") {
                prefs.edit().putBoolean("ui_dark", !dark).apply(); rebuild()
            })
            row.addView(btn("A−") {
                prefs.edit().putInt("ui_text", (prefs.getInt("ui_text", 1) - 1).coerceIn(0, 3)).apply(); rebuild()
            })
            row.addView(btn("A+") {
                prefs.edit().putInt("ui_text", (prefs.getInt("ui_text", 1) + 1).coerceIn(0, 3)).apply(); rebuild()
            })
            addView(row)
            addView(tv("Couleur d'accent", 13f, false, muted))
            val colors = LinearLayout(this@LeafBase).apply { orientation = LinearLayout.HORIZONTAL }
            ACCENTS.forEachIndexed { index, color ->
                colors.addView(Button(this@LeafBase).apply {
                    text = if (accent == color) "✓" else "●"; isAllCaps = false
                    setTextColor(if (accent == color) Color.WHITE else color)
                    background = rounded(color, 20)
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(0, dp(3), dp(7), dp(3)) }
                    setOnClickListener { prefs.edit().putInt("ui_accent", index).apply(); rebuild() }
                })
            }
            addView(HorizontalScrollView(this@LeafBase).apply { isHorizontalScrollBarEnabled = false; addView(colors) })
            val safe = prefs.getBoolean("ui_safe", false)
            addView(wideBtn(if (safe) "🛡 Mode sûr : activé (toucher pour désactiver)" else "🛡 Mode sûr : désactivé") {
                prefs.edit().putBoolean("ui_safe", !safe).apply(); rebuild()
            })
            addView(tv("Le mode sûr coupe les effets et garde l'écran simple si quelque chose se ferme.", 12f, false, muted))
            val calmOn = prefs.getBoolean("ui_calm", false)
            addView(wideBtn(if (calmOn) "🍃 Mode calme : activé, aucune animation (toucher pour désactiver)" else "🍃 Mode calme : désactivé (animations légères)") {
                prefs.edit().putBoolean("ui_calm", !calmOn).apply(); rebuild()
            })
            addView(wideBtn(if (compact) "▦ Densité compacte : activée (plus de contenu visible)" else "▦ Densité compacte : désactivée") {
                prefs.edit().putBoolean("ui_compact", !compact).apply(); rebuild()
            })
        })
        container.addView(card {
            addView(tv("🩺 Journal de crash", 16f, true))
            val journal = prefs.getString("crash_journal", "") ?: ""
            addView(tv(if (journal.isBlank()) "Aucun plantage enregistré. Si l'app se ferme, la cause s'écrira ici au lieu de disparaître."
                       else journal.take(1500), 12f, false, muted))
            if (journal.isNotBlank()) {
                val row = LinearLayout(this@LeafBase).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("Copier le journal") { copyText(journal) })
                row.addView(btn("Effacer") { prefs.edit().remove("crash_journal").apply(); rebuild() })
                addView(row)
            }
        })
    }

    protected fun jsonArrayPref(key: String): JSONArray =
        try { JSONArray(prefs.getString(key, "[]")) } catch (_: Exception) { JSONArray() }

    protected fun saveJsonArrayPref(key: String, array: JSONArray) {
        prefs.edit().putString(key, array.toString()).apply()
    }

    protected fun stringListPref(key: String): MutableList<String> {
        val array = jsonArrayPref(key)
        return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.toMutableList()
    }

    protected fun saveStringListPref(key: String, list: List<String>) {
        val array = JSONArray(); list.forEach { array.put(it) }
        saveJsonArrayPref(key, array)
    }

    /** Ancien format historique (StringSet) relu exactement, sans perte ni réordonnancement forcé. */
    protected fun legacyHistory(): List<String> =
        try { prefs.getStringSet("history", emptySet())?.toList() ?: emptyList() } catch (_: Exception) { emptyList() }

    companion object {
        const val REQ_EXPORT = 7101
        const val REQ_IMPORT = 7102
        val ACCENTS = listOf(
            Color.rgb(34, 197, 94), Color.rgb(56, 189, 248), Color.rgb(167, 139, 250),
            Color.rgb(244, 114, 182), Color.rgb(251, 191, 36), Color.rgb(248, 113, 113),
            Color.rgb(45, 212, 191), Color.rgb(251, 146, 60)
        )
    }
}

/** Formatage nombre à la française, sans zéros inutiles. */
fun fmtNum(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "—"
    val abs = kotlin.math.abs(value)
    val text = when {
        abs != 0.0 && (abs >= 1e12 || abs < 1e-6) -> String.format(Locale.FRANCE, "%.6g", value)
        abs == kotlin.math.floor(abs) && abs < 1e15 -> String.format(Locale.FRANCE, "%,.0f", value)
        else -> String.format(Locale.FRANCE, "%,.6f", value).trimEnd('0').trimEnd(',').trimEnd('.')
    }
    return text
}

fun parseNum(text: String): Double? =
    text.trim().replace(" ", "").replace("\u202F", "").replace(',', '.').toDoubleOrNull()

/** Minuscules sans accents : « geometrie » trouve « Géométrie ». */
fun normalizeText(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(Locale.FRANCE), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

fun matchesQuery(haystack: String, query: String): Boolean {
    if (query.isBlank()) return true
    val hay = normalizeText(haystack)
    return normalizeText(query).split(Regex("\\s+")).filter { it.isNotBlank() }.all { hay.contains(it) }
}

data class UnitDef(val name: String, val factor: Double)
data class CategoryDef(val name: String, val icon: String, val units: List<UnitDef>)

val CATEGORIES = listOf(
    CategoryDef("Longueur", "📏", listOf(
        UnitDef("mm", 0.001), UnitDef("cm", 0.01), UnitDef("m", 1.0), UnitDef("km", 1000.0),
        UnitDef("pouce", 0.0254), UnitDef("pied", 0.3048), UnitDef("yard", 0.9144),
        UnitDef("mile", 1609.344), UnitDef("mile nautique", 1852.0),
        UnitDef("unité astronomique", 1.495978707e11), UnitDef("année-lumière", 9.4607304725808e15),
        UnitDef("dm", 0.1), UnitDef("µm", 0.000001), UnitDef("parsec", 3.08567758149137e16))),
    CategoryDef("Masse", "⚖", listOf(
        UnitDef("mg", 0.000001), UnitDef("g", 0.001), UnitDef("kg", 1.0), UnitDef("tonne", 1000.0),
        UnitDef("once", 0.028349523125), UnitDef("livre", 0.45359237), UnitDef("stone", 6.35029318),
        UnitDef("quintal", 100.0), UnitDef("carat", 0.0002))),
    CategoryDef("Volume", "🧪", listOf(
        UnitDef("mL", 0.001), UnitDef("cL", 0.01), UnitDef("L", 1.0), UnitDef("m³", 1000.0),
        UnitDef("gallon US", 3.785411784), UnitDef("gallon UK", 4.54609), UnitDef("pinte US", 0.473176473),
        UnitDef("tasse", 0.2365882365), UnitDef("cuillère à soupe", 0.0147867648), UnitDef("cuillère à café", 0.00492892159),
        UnitDef("cm³", 0.001), UnitDef("dm³", 1.0), UnitDef("once liquide US", 0.0295735295625))),
    CategoryDef("Température", "🌡", listOf(UnitDef("°C", 1.0), UnitDef("°F", 1.0), UnitDef("K", 1.0), UnitDef("°Rankine", 1.0))),
    CategoryDef("Vitesse", "🚀", listOf(
        UnitDef("m/s", 1.0), UnitDef("km/h", 1.0 / 3.6), UnitDef("mph", 0.44704),
        UnitDef("nœud", 0.514444444), UnitDef("Mach (approx.)", 343.0),
        UnitDef("cm/s", 0.01), UnitDef("pied/s", 0.3048))),
    CategoryDef("Données", "💾", listOf(
        UnitDef("bit", 0.125), UnitDef("octet", 1.0), UnitDef("Ko", 1024.0), UnitDef("Mo", 1048576.0),
        UnitDef("Go", 1073741824.0), UnitDef("To", 1099511627776.0), UnitDef("Po", 1125899906842624.0),
        UnitDef("ko décimal", 1000.0), UnitDef("Mo décimal", 1000000.0), UnitDef("Go décimal", 1000000000.0),
        UnitDef("Eo", 1152921504606846976.0))),
    CategoryDef("Surface", "⬛", listOf(
        UnitDef("cm²", 0.0001), UnitDef("m²", 1.0), UnitDef("are", 100.0), UnitDef("hectare", 10000.0),
        UnitDef("km²", 1000000.0), UnitDef("acre", 4046.8564224), UnitDef("pied²", 0.09290304),
        UnitDef("mm²", 0.000001), UnitDef("pouce²", 0.00064516), UnitDef("mile²", 2589988.110336))),
    CategoryDef("Temps", "⏱", listOf(
        UnitDef("ms", 0.001), UnitDef("s", 1.0), UnitDef("min", 60.0), UnitDef("h", 3600.0),
        UnitDef("jour", 86400.0), UnitDef("semaine", 604800.0), UnitDef("année (365,25 j)", 31557600.0),
        UnitDef("µs", 0.000001), UnitDef("mois (moyen)", 2629746.0), UnitDef("siècle", 3155760000.0))),
    CategoryDef("Énergie", "🔋", listOf(
        UnitDef("J", 1.0), UnitDef("kJ", 1000.0), UnitDef("cal", 4.184), UnitDef("kcal", 4184.0),
        UnitDef("Wh", 3600.0), UnitDef("kWh", 3600000.0), UnitDef("BTU", 1055.05585),
        UnitDef("MJ", 1000000.0), UnitDef("eV", 1.602176634e-19), UnitDef("thermie", 4186800.0))),
    CategoryDef("Puissance", "⚡", listOf(
        UnitDef("W", 1.0), UnitDef("kW", 1000.0), UnitDef("cheval (ch)", 735.49875), UnitDef("horsepower (hp)", 745.699872),
        UnitDef("mW", 0.001), UnitDef("MW", 1000000.0), UnitDef("GW", 1000000000.0))),
    CategoryDef("Pression", "🎈", listOf(
        UnitDef("Pa", 1.0), UnitDef("hPa", 100.0), UnitDef("bar", 100000.0), UnitDef("atm", 101325.0),
        UnitDef("psi", 6894.75729), UnitDef("mmHg", 133.322387),
        UnitDef("kPa", 1000.0), UnitDef("MPa", 1000000.0), UnitDef("Torr", 133.322368))),
    CategoryDef("Angle", "📐", listOf(
        UnitDef("degré", 1.0), UnitDef("radian", 57.29577951308232), UnitDef("grade", 0.9),
        UnitDef("tour", 360.0), UnitDef("minute d'arc", 1.0 / 60), UnitDef("seconde d'arc", 1.0 / 3600))),
    CategoryDef("Consommation", "⛽", listOf(
        UnitDef("L/100 km", 1.0), UnitDef("km/L", 1.0), UnitDef("mpg US", 1.0), UnitDef("mpg UK", 1.0))),
    CategoryDef("Force", "💪", listOf(
        UnitDef("N", 1.0), UnitDef("kN", 1000.0), UnitDef("kgf", 9.80665),
        UnitDef("lbf", 4.4482216152605), UnitDef("dyne", 0.00001))),
    CategoryDef("Couple", "🔩", listOf(
        UnitDef("N·m", 1.0), UnitDef("kgf·m", 9.80665), UnitDef("lbf·ft", 1.3558179483314),
        UnitDef("lbf·in", 0.1129848290276167))),
    CategoryDef("Débit", "🚰", listOf(
        UnitDef("L/s", 1.0), UnitDef("L/min", 1.0 / 60), UnitDef("m³/h", 1000.0 / 3600),
        UnitDef("m³/s", 1000.0), UnitDef("gallon/min US", 3.785411784 / 60))),
    CategoryDef("Fréquence", "📻", listOf(
        UnitDef("Hz", 1.0), UnitDef("kHz", 1000.0), UnitDef("MHz", 1000000.0),
        UnitDef("GHz", 1000000000.0), UnitDef("tour/min", 1.0 / 60), UnitDef("rad/s", 0.15915494309189535))),
    CategoryDef("Densité", "🧱", listOf(
        UnitDef("kg/m³", 1.0), UnitDef("g/cm³", 1000.0), UnitDef("kg/L", 1000.0),
        UnitDef("lb/pied³", 16.01846337396014))),
    CategoryDef("Éclairement", "💡", listOf(
        UnitDef("lux", 1.0), UnitDef("foot-candle", 10.763910416709722), UnitDef("phot", 10000.0)))
)

/** Outils de formats : id stable + libellé affiché. */
val TOOLS = listOf(
    "bases" to "🔢 Bases (binaire, hexa…)",
    "romain" to "🏛 Chiffres romains",
    "morse" to "📡 Code Morse",
    "base64" to "🧬 Base64",
    "couleur" to "🎨 Couleur HEX / RGB / HSL",
    "date" to "🕰 Date ↔ timestamp Unix",
    "coord" to "🧭 Coordonnées degrés / DMS",
    "fraction" to "🍕 Fraction / décimal / %",
    "texte" to "🔤 Texte & codes Unicode",
    "pointure" to "👟 Pointures chaussures",
    "pourcentage" to "％ Pourcentages & variations",
    "echelle" to "🗺 Échelle de carte / maquette",
    "fuseaux" to "🌍 Fuseaux horaires",
    "cesar" to "🔐 Chiffre de César / ROT13",
    "url" to "🔗 Encodage URL",
    "json" to "🧾 JSON : formater & vérifier"
)

fun caesar(text: String, shift: Int): String = text.map { ch ->
    when {
        ch in 'A'..'Z' -> 'A' + (ch - 'A' + shift % 26 + 26) % 26
        ch in 'a'..'z' -> 'a' + (ch - 'a' + shift % 26 + 26) % 26
        else -> ch
    }
}.joinToString("")

/** Conversion pure, testable hors Android. */
fun convertValue(category: String, from: String, to: String, x: Double): Double? {
    val cat = CATEGORIES.firstOrNull { it.name == category } ?: return null
    val f = cat.units.firstOrNull { it.name == from } ?: return null
    val t = cat.units.firstOrNull { it.name == to } ?: return null
    return when (category) {
        "Température" -> {
            val celsius = when (from) {
                "°F" -> (x - 32) * 5 / 9
                "K" -> x - 273.15
                "°Rankine" -> (x - 491.67) * 5 / 9
                else -> x
            }
            when (to) {
                "°F" -> celsius * 9 / 5 + 32
                "K" -> celsius + 273.15
                "°Rankine" -> (celsius + 273.15) * 9 / 5
                else -> celsius
            }
        }
        "Consommation" -> {
            if (x == 0.0) return null
            val litresPer100 = when (from) {
                "km/L" -> 100.0 / x
                "mpg US" -> 235.214583 / x
                "mpg UK" -> 282.480936 / x
                else -> x
            }
            if (litresPer100 == 0.0) return null
            when (to) {
                "km/L" -> 100.0 / litresPer100
                "mpg US" -> 235.214583 / litresPer100
                "mpg UK" -> 282.480936 / litresPer100
                else -> litresPer100
            }
        }
        else -> x * f.factor / t.factor
    }
}

fun toRoman(number: Int): String? {
    if (number !in 1..3999) return null
    val table = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
        50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var rest = number; val out = StringBuilder()
    for ((value, symbol) in table) while (rest >= value) { out.append(symbol); rest -= value }
    return out.toString()
}

fun fromRoman(text: String): Int? {
    val values = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
    val clean = text.trim().uppercase(Locale.ROOT)
    if (clean.isEmpty() || clean.any { it !in values }) return null
    var total = 0
    for (i in clean.indices) {
        val current = values[clean[i]]!!
        val next = if (i + 1 < clean.length) values[clean[i + 1]]!! else 0
        total += if (current < next) -current else current
    }
    return if (total in 1..3999 && toRoman(total) == clean) total else null
}

val MORSE = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.",
    'H' to "....", 'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.",
    'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-", 'U' to "..-",
    'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--", 'Z' to "--..",
    '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-", '5' to ".....",
    '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----."
)

fun morseEncode(text: String): String =
    text.uppercase(Locale.ROOT).map { ch ->
        when {
            ch == ' ' -> "/"
            MORSE.containsKey(ch) -> MORSE[ch] ?: ""
            else -> ""
        }
    }.filter { it.isNotEmpty() }.joinToString(" ")

fun morseDecode(text: String): String {
    val reverse = MORSE.entries.associate { (k, v) -> v to k }
    return text.trim().split(Regex("\\s+")).map { token ->
        when (token) { "/" -> " "; else -> reverse[token]?.toString() ?: "?" }
    }.joinToString("")
}

fun gcd(a: Long, b: Long): Long = if (b == 0L) kotlin.math.abs(a) else gcd(b, a % b)

class MainActivity : LeafBase() {
    override val prefsName = "leafconvert"
    override val appTitle = "LeafConvert"
    override val versionLabel = "version 0.3.0"
    override val defaultAccent = Color.rgb(45, 212, 191)

    private var category = "Longueur"
    private var fromUnit = "m"
    private var toUnit = "km"
    private var valueText = "1000"
    private var query = ""
    private var histShown = 20

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        category = prefs.getString("ui_category", "Longueur") ?: "Longueur"
        val cat = CATEGORIES.firstOrNull { it.name == category } ?: CATEGORIES[0]
        category = cat.name
        fromUnit = prefs.getString("ui_from", cat.units.first().name) ?: cat.units.first().name
        toUnit = prefs.getString("ui_to", cat.units.getOrElse(1) { cat.units.first() }.name) ?: cat.units.first().name
        if (cat.units.none { it.name == fromUnit }) fromUnit = cat.units.first().name
        if (cat.units.none { it.name == toUnit }) toUnit = cat.units.getOrElse(1) { cat.units.first() }.name
        showHome()
    }

    private fun favorites(): MutableList<String> = stringListPref("favorites_v2")
    private fun toolRecents(): MutableList<String> = stringListPref("tool_recents_v3")
    private fun history(): MutableList<String> {
        val current = stringListPref("history_v2")
        return (current + legacyHistory().filter { it !in current }).toMutableList()
    }

    private fun persistSelection() {
        prefs.edit().putString("ui_category", category).putString("ui_from", fromUnit).putString("ui_to", toUnit).apply()
    }

    private fun showHome() {
        backAction = null
        val cat = CATEGORIES.first { it.name == category }
        screen("Convertisseur universel : unités et formats, tout est visible dès l'entrée. Distinct de LeafStats : ici, seulement convertir.") {
            addView(tv("${CATEGORIES.size} catégories d'unités · ${CATEGORIES.sumOf { it.units.size }} unités · ${TOOLS.size} outils de formats · ${history().size} conversion(s) en historique", 13f, true, accent))
            val search = input("🔎 Rechercher une unité (ex. mile, kcal, hectare)…", query)
            addView(search)
            val searchBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            addView(searchBox)
            fun refreshSearch() {
                searchBox.removeAllViews()
                if (query.isBlank()) return
                var found = 0
                CATEGORIES.forEach { c ->
                    c.units.filter { matchesQuery(it.name + " " + c.name, query) }
                        .forEach { unit ->
                            if (found >= 30) return@forEach
                            found++
                            searchBox.addView(btn("${c.icon} ${unit.name} · ${c.name}") {
                                category = c.name; fromUnit = unit.name
                                toUnit = c.units.firstOrNull { it.name != unit.name }?.name ?: unit.name
                                query = ""; persistSelection(); showHome()
                            })
                        }
                }
                if (found == 0) searchBox.addView(tv("Aucune unité trouvée pour « $query ».", 13f, false, muted))
            }
            onTextChangedDebounced(search) { query = it; refreshSearch() }
            refreshSearch()
            addView(chipRow(CATEGORIES.map { "${it.icon} ${it.name}" }, "${cat.icon} ${cat.name}") { picked ->
                val name = picked.substringAfter(" ")
                val newCat = CATEGORIES.first { it.name == name }
                category = name; fromUnit = newCat.units.first().name
                toUnit = newCat.units.getOrElse(1) { newCat.units.first() }.name
                persistSelection(); showHome()
            })
            addView(card {
                addView(tv("${cat.icon} $category", 19f, true))
                val value = input("Valeur à convertir", valueText, numeric = true)
                addView(value)
                addView(chipRow(listOf("1", "10", "100", "1000", "0,5", "42"), "") { picked ->
                    value.setText(picked); valueText = picked
                })
                addView(tv("Unité de départ", 13f, true, accent))
                addView(chipRow(cat.units.map { it.name }, fromUnit) { fromUnit = it; valueText = value.text.toString(); persistSelection(); showHome() })
                addView(btn("⇄ Inverser (le résultat devient la valeur)") {
                    val x = parseNum(value.text.toString())
                    val y = if (x != null) convertValue(category, fromUnit, toUnit, x) else null
                    val tmp = fromUnit; fromUnit = toUnit; toUnit = tmp
                    valueText = if (y != null) fmtNum(y).replace(" ", "").replace("\u202F", "") else value.text.toString()
                    persistSelection(); showHome()
                })
                addView(tv("Unité d'arrivée", 13f, true, accent))
                addView(chipRow(cat.units.map { it.name }, toUnit) { toUnit = it; valueText = value.text.toString(); persistSelection(); showHome() })
                val resultBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                fun compute(save: Boolean) {
                    valueText = value.text.toString()
                    resultBox.removeAllViews()
                    val x = parseNum(valueText)
                    if (x == null) {
                        resultBox.addView(tv("⚠ Valeur invalide : nombres uniquement, virgule ou point acceptés.", 15f, true))
                        return
                    }
                    val y = convertValue(category, fromUnit, toUnit, x)
                    if (y == null) {
                        resultBox.addView(tv("⚠ Conversion impossible avec cette valeur (division par zéro).", 15f, true))
                        return
                    }
                    val text = "${fmtNum(x)} $fromUnit = ${fmtNum(y)} $toUnit"
                    resultBox.addView(tv(text, 21f, true, accent))
                    val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                    row.addView(btn("Copier") { copyText(text) })
                    row.addView(btn("Partager") { shareText("LeafConvert", text) })
                    val pair = "$category|$fromUnit|$toUnit"
                    row.addView(btn(if (pair in favorites()) "⭐ Favori" else "☆ Favori") {
                        val favs = favorites()
                        if (pair in favs) favs.remove(pair) else favs.add(0, pair)
                        saveStringListPref("favorites_v2", favs); showHome()
                    })
                    resultBox.addView(row)
                    resultBox.addView(tv("Dans toutes les unités de $category :", 13f, true, accent))
                    cat.units.forEach { unit ->
                        val converted = convertValue(category, fromUnit, unit.name, x)
                        if (converted != null) resultBox.addView(tv("• ${fmtNum(x)} $fromUnit = ${fmtNum(converted)} ${unit.name}", 13f, unit.name == toUnit))
                    }
                    if (save) {
                        val hist = history(); hist.remove(text); hist.add(0, text)
                        saveStringListPref("history_v2", hist.take(100))
                        val structured = stringListPref("history_struct_v3")
                        val entry = "$category|$fromUnit|$toUnit|${valueText.trim()}"
                        structured.remove(entry); structured.add(0, entry)
                        saveStringListPref("history_struct_v3", structured.take(100))
                    }
                }
                addView(wideBtn("🔄 Convertir et enregistrer", true) { compute(true) })
                addView(resultBox)
                compute(false)
                onTextChangedDebounced(value, 200) { compute(false) }
            })
            val favs = favorites()
            if (favs.isNotEmpty()) {
                section(this, "⭐ CONVERSIONS FAVORITES")
                addView(chipRow(favs.map { pair ->
                    val p = pair.split("|"); if (p.size == 3) "${p[1]} → ${p[2]}" else pair
                }, "") { picked ->
                    val pair = favs.firstOrNull { p ->
                        val parts = p.split("|"); parts.size == 3 && "${parts[1]} → ${parts[2]}" == picked
                    }
                    if (pair != null) {
                        val p = pair.split("|"); category = p[0]; fromUnit = p[1]; toUnit = p[2]
                        persistSelection(); showHome()
                    }
                })
            }
            section(this, "🧰 FORMATS & CODES (${TOOLS.size} outils)")
            val recentTools = toolRecents().mapNotNull { id -> TOOLS.firstOrNull { it.first == id } }
            if (recentTools.isNotEmpty()) {
                addView(tv("🕘 Outils récents", 12f, true, accent))
                addView(chipRow(recentTools.map { it.second }, "") { picked ->
                    TOOLS.firstOrNull { it.second == picked }?.let { showTool(it.first) }
                })
            }
            addView(card {
                addView(wideBtn("🎲 Outil au hasard", true) { showTool(TOOLS.random().first) })
                TOOLS.forEach { (id, label) -> addView(wideBtn(label) { showTool(id) }) }
            })
            section(this, "🕘 HISTORIQUE")
            val histSearch = input("🔎 Rechercher dans l'historique…")
            addView(histSearch)
            val histBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            addView(histBox)
            fun refreshHistory(q: String) {
                histBox.removeAllViews()
                val structured = stringListPref("history_struct_v3")
                val hist = history().filter { matchesQuery(it, q) }
                if (hist.isEmpty()) histBox.addView(tv("Aucune conversion correspondante pour le moment.", 14f, false, muted))
                hist.take(histShown).forEach { entry ->
                    histBox.addView(card {
                        addView(tv(entry, 13f))
                        val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                        row.addView(btn("Copier") { copyText(entry) })
                        val match = structured.firstOrNull { s ->
                            val parts = s.split("|")
                            parts.size == 4 && entry.startsWith(parts[3].replace('.', ',').trimStart('0').ifBlank { "0" }.take(4))
                        }
                        if (match != null) row.addView(btn("↩ Recharger") {
                            val parts = match.split("|")
                            category = parts[0]; fromUnit = parts[1]; toUnit = parts[2]; valueText = parts[3]
                            persistSelection(); showHome()
                        })
                        row.addView(btn("🗑") {
                            val updated = history(); updated.remove(entry)
                            saveStringListPref("history_v2", updated)
                            prefs.edit().remove("history").apply()
                            refreshHistory(q)
                        })
                        addView(row)
                    })
                }
                if (hist.size > histShown) histBox.addView(wideBtn("⬇ Afficher plus (${hist.size - histShown} restantes)", true) {
                    histShown += 20; refreshHistory(q)
                })
            }
            onTextChangedDebounced(histSearch) { histShown = 20; refreshHistory(it) }
            refreshHistory("")
            addView(card {
                val hist = history()
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("⬇ Exporter JSON") { exportJson("LeafConvert-sauvegarde.json", exportData()) })
                row.addView(btn("⬆ Importer JSON") { importJson { text -> importData(text) } })
                if (hist.isNotEmpty()) row.addView(btn("Effacer l'historique") {
                    confirm("Effacer l'historique ?", "Tes conversions enregistrées seront retirées.") {
                        prefs.edit().remove("history_v2").remove("history").apply(); showHome()
                    }
                })
                addView(row)
            })
            settingsBlock(this) { showHome() }
        }
    }

    private fun toolScreen(title: String, build: LinearLayout.() -> Unit) {
        backAction = { showHome() }
        screen(title) {
            addView(wideBtn("← Retour au convertisseur") { showHome() })
            build()
        }
    }

    private fun showTool(id: String) {
        val recents = toolRecents(); recents.remove(id); recents.add(0, id)
        saveStringListPref("tool_recents_v3", recents.take(6))
        when (id) {
            "bases" -> toolScreen("Bases numériques") {
                var base = 10
                val field = input("Nombre à convertir", "255")
                addView(field)
                val baseBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(baseBox)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                fun drawBases() {
                    baseBox.removeAllViews()
                    baseBox.addView(tv("Base du nombre saisi", 13f, true, accent))
                    baseBox.addView(chipRow(listOf("Binaire (2)", "Octal (8)", "Décimal (10)", "Hexadécimal (16)"),
                        when (base) { 2 -> "Binaire (2)"; 8 -> "Octal (8)"; 16 -> "Hexadécimal (16)"; else -> "Décimal (10)" }) { picked ->
                        base = when { picked.startsWith("Binaire") -> 2; picked.startsWith("Octal") -> 8; picked.startsWith("Hexa") -> 16; else -> 10 }
                        drawBases()
                    })
                }
                drawBases()
                addView(wideBtn("Convertir", true) {
                    result.removeAllViews()
                    val parsed = field.text.toString().trim().toLongOrNull(base)
                    if (parsed == null) result.addView(tv("⚠ Nombre invalide dans cette base.", 15f, true))
                    else result.addView(card {
                        addView(tv("Décimal : $parsed", 16f, true))
                        addView(tv("Binaire : ${parsed.toString(2)}", 15f))
                        addView(tv("Octal : ${parsed.toString(8)}", 15f))
                        addView(tv("Hexadécimal : ${parsed.toString(16).uppercase(Locale.ROOT)}", 15f))
                        addView(btn("Copier") { copyText("Décimal $parsed · Binaire ${parsed.toString(2)} · Hexa ${parsed.toString(16).uppercase(Locale.ROOT)}") })
                    })
                })
                addView(result)
            }
            "romain" -> toolScreen("Chiffres romains") {
                val field = input("Nombre (1 à 3999) ou chiffres romains (ex. XIV)", "2026")
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir", true) {
                    result.removeAllViews()
                    val text = field.text.toString().trim()
                    val asNumber = text.toIntOrNull()
                    val output = if (asNumber != null) toRoman(asNumber)?.let { "$asNumber = $it" }
                        else fromRoman(text)?.let { "${text.uppercase(Locale.ROOT)} = $it" }
                    result.addView(card { addView(tv(output ?: "⚠ Entre un nombre de 1 à 3999 ou des chiffres romains valides.", 17f, true, accent)) })
                })
                addView(result)
            }
            "morse" -> toolScreen("Code Morse") {
                val field = input("Texte à encoder, ou Morse à décoder (ex. ... --- ...)", "SOS", multi = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("Encoder → Morse", true) {
                    result.removeAllViews()
                    val out = morseEncode(field.text.toString())
                    result.addView(card { addView(tv(out.ifBlank { "⚠ Rien à encoder (lettres et chiffres)." }, 17f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                row.addView(btn("Décoder Morse → texte") {
                    result.removeAllViews()
                    val out = morseDecode(field.text.toString())
                    result.addView(card { addView(tv(out, 17f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                addView(row); addView(result)
                addView(tv("Astuce : / sépare les mots en Morse.", 12f, false, muted))
            }
            "base64" -> toolScreen("Base64") {
                val field = input("Texte ou Base64", "LeafConvert", multi = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("Encoder", true) {
                    result.removeAllViews()
                    val out = java.util.Base64.getEncoder().encodeToString(field.text.toString().toByteArray(Charsets.UTF_8))
                    result.addView(card { addView(tv(out, 15f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                row.addView(btn("Décoder") {
                    result.removeAllViews()
                    val out = try { String(java.util.Base64.getDecoder().decode(field.text.toString().trim()), Charsets.UTF_8) }
                        catch (_: Exception) { "⚠ Base64 invalide." }
                    result.addView(card { addView(tv(out, 15f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                addView(row); addView(result)
            }
            "couleur" -> toolScreen("Couleur HEX / RGB / HSL") {
                val field = input("Couleur hexadécimale, ex. #22C55E", "#22C55E")
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir la couleur", true) {
                    result.removeAllViews()
                    val clean = field.text.toString().trim().removePrefix("#")
                    val value = clean.toLongOrNull(16)
                    if (value == null || clean.length != 6) {
                        result.addView(tv("⚠ Format attendu : #RRGGBB, ex. #22C55E.", 15f, true)); return@wideBtn
                    }
                    val r = ((value shr 16) and 0xFF).toInt()
                    val g = ((value shr 8) and 0xFF).toInt()
                    val b = (value and 0xFF).toInt()
                    val hsv = FloatArray(3)
                    Color.RGBToHSV(r, g, b, hsv)
                    result.addView(card {
                        addView(View(this@MainActivity).apply {
                            setBackgroundColor(Color.rgb(r, g, b))
                            layoutParams = LinearLayout.LayoutParams(-1, dp(72))
                        })
                        addView(tv("HEX : #${clean.uppercase(Locale.ROOT)}", 16f, true))
                        addView(tv("RGB : rgb($r, $g, $b)", 15f))
                        addView(tv("TSV/HSL approché : teinte ${fmtNum(hsv[0].toDouble())}° · saturation ${fmtNum(hsv[1] * 100.0)} % · valeur ${fmtNum(hsv[2] * 100.0)} %", 15f))
                        addView(btn("Copier le HEX") { copyText("#" + clean.uppercase(Locale.ROOT)) })
                    })
                })
                addView(result)
            }
            "date" -> toolScreen("Date ↔ timestamp Unix") {
                val field = input("Timestamp Unix en secondes, ou vide pour maintenant", "")
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir", true) {
                    result.removeAllViews()
                    val seconds = field.text.toString().trim().toLongOrNull() ?: (System.currentTimeMillis() / 1000)
                    val date = Date(seconds * 1000)
                    val format = SimpleDateFormat("EEEE d MMMM yyyy · HH:mm:ss", Locale.FRANCE)
                    result.addView(card {
                        addView(tv(format.format(date), 16f, true, accent))
                        addView(tv("Timestamp : $seconds s · ${seconds * 1000} ms", 14f))
                        addView(btn("Copier le timestamp") { copyText(seconds.toString()) })
                    })
                })
                addView(result)
            }
            "coord" -> toolScreen("Coordonnées degrés / DMS") {
                val field = input("Degrés décimaux, ex. 48,8566", "48,8566", numeric = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir en degrés-minutes-secondes", true) {
                    result.removeAllViews()
                    val value = parseNum(field.text.toString())
                    if (value == null) { result.addView(tv("⚠ Valeur invalide.", 15f, true)); return@wideBtn }
                    val sign = if (value < 0) "−" else ""
                    val abs = kotlin.math.abs(value)
                    val degrees = abs.toInt()
                    val minutesFull = (abs - degrees) * 60
                    val minutes = minutesFull.toInt()
                    val seconds = (minutesFull - minutes) * 60
                    result.addView(card {
                        addView(tv("$sign$degrees° $minutes′ ${fmtNum(seconds)}″", 19f, true, accent))
                        addView(tv("Depuis ${fmtNum(value)}° décimaux", 13f, false, muted))
                    })
                })
                addView(result)
            }
            "fraction" -> toolScreen("Fraction / décimal / pourcentage") {
                val num = input("Numérateur", "3", numeric = true)
                val den = input("Dénominateur", "4", numeric = true)
                addView(num); addView(den)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir", true) {
                    result.removeAllViews()
                    val n = num.text.toString().trim().toLongOrNull()
                    val d = den.text.toString().trim().toLongOrNull()
                    if (n == null || d == null || d == 0L) { result.addView(tv("⚠ Entiers uniquement, dénominateur non nul.", 15f, true)); return@wideBtn }
                    val divisor = gcd(n, d).coerceAtLeast(1)
                    val decimal = n.toDouble() / d.toDouble()
                    result.addView(card {
                        addView(tv("$n/$d = ${n / divisor}/${d / divisor} simplifiée", 16f, true))
                        addView(tv("Décimal : ${fmtNum(decimal)}", 15f))
                        addView(tv("Pourcentage : ${fmtNum(decimal * 100)} %", 15f))
                    })
                })
                addView(result)
            }
            "texte" -> toolScreen("Texte & codes Unicode") {
                val field = input("Ton texte", "Leaf", multi = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Analyser et transformer", true) {
                    result.removeAllViews()
                    val text = field.text.toString()
                    result.addView(card {
                        addView(tv("${text.length} caractère(s) · ${text.split(Regex("\\s+")).count { it.isNotBlank() }} mot(s)", 15f, true))
                        addView(tv("MAJUSCULES : ${text.uppercase(Locale.FRANCE)}", 14f))
                        addView(tv("minuscules : ${text.lowercase(Locale.FRANCE)}", 14f))
                        addView(tv("Inversé : ${text.reversed()}", 14f))
                        addView(tv("Codes Unicode : " + text.take(40).map { "U+" + it.code.toString(16).uppercase(Locale.ROOT) }.joinToString(" "), 12f, false, muted))
                        addView(btn("Copier le texte inversé") { copyText(text.reversed()) })
                    })
                })
                addView(result)
            }
            "pointure" -> toolScreen("Pointures chaussures (approx.)") {
                val field = input("Pointure européenne (EU), ex. 42", "42", numeric = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir", true) {
                    result.removeAllViews()
                    val eu = parseNum(field.text.toString())
                    if (eu == null || eu < 15 || eu > 55) { result.addView(tv("⚠ Pointure EU entre 15 et 55.", 15f, true)); return@wideBtn }
                    val cm = eu * 2.0 / 3.0 - 1.5
                    result.addView(card {
                        addView(tv("EU ${fmtNum(eu)} ≈ ${fmtNum(cm)} cm de pied", 16f, true, accent))
                        addView(tv("US homme ≈ ${fmtNum(eu - 33)} · US femme ≈ ${fmtNum(eu - 31.5)} · UK ≈ ${fmtNum(eu - 33.5)}", 15f))
                        addView(tv("Approximatif : chaque marque taille un peu différemment, essaie toujours si possible.", 12f, false, muted))
                    })
                })
                addView(result)
            }
            "pourcentage" -> toolScreen("Pourcentages & variations") {
                val a = input("Première valeur (ex. prix de départ)", "80", numeric = true)
                val b = input("Deuxième valeur (ex. prix d'arrivée) ou pourcentage", "100", numeric = true)
                addView(a); addView(b)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Calculer", true) {
                    result.removeAllViews()
                    val x = parseNum(a.text.toString()); val y = parseNum(b.text.toString())
                    if (x == null || y == null || x == 0.0) {
                        result.addView(tv("⚠ Deux nombres, le premier non nul.", 15f, true)); return@wideBtn
                    }
                    result.addView(card {
                        addView(tv("${fmtNum(y)} % de ${fmtNum(x)} = ${fmtNum(x * y / 100)}", 16f, true, accent))
                        addView(tv("De ${fmtNum(x)} à ${fmtNum(y)} : ${if (y >= x) "+" else ""}${fmtNum((y - x) / x * 100)} %", 15f))
                        addView(tv("${fmtNum(x)} augmenté de ${fmtNum(y)} % = ${fmtNum(x * (1 + y / 100))}", 15f))
                        addView(tv("${fmtNum(x)} diminué de ${fmtNum(y)} % = ${fmtNum(x * (1 - y / 100))}", 15f))
                    })
                })
                addView(result)
            }
            "echelle" -> toolScreen("Échelle de carte / maquette") {
                val scale = input("Échelle 1 : … (ex. 25000 pour une carte, 87 pour un train HO)", "25000", numeric = true)
                val measured = input("Mesure sur la carte / maquette (cm)", "4", numeric = true)
                addView(scale); addView(measured)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Convertir", true) {
                    result.removeAllViews()
                    val e = parseNum(scale.text.toString()); val m = parseNum(measured.text.toString())
                    if (e == null || m == null || e <= 0) {
                        result.addView(tv("⚠ Échelle positive et mesure en cm.", 15f, true)); return@wideBtn
                    }
                    val realCm = m * e
                    result.addView(card {
                        addView(tv("${fmtNum(m)} cm à l'échelle 1:${fmtNum(e)} = ${fmtNum(realCm)} cm réels", 16f, true, accent))
                        addView(tv("= ${fmtNum(realCm / 100)} m · ${fmtNum(realCm / 100000)} km", 15f))
                        addView(tv("À l'inverse, 1 km réel mesure ${fmtNum(100000 / e)} cm sur la carte.", 13f, false, muted))
                    })
                })
                addView(result)
            }
            "fuseaux" -> toolScreen("Fuseaux horaires") {
                addView(tv("Heure actuelle dans les grandes zones (heure du téléphone comme référence).", 13f, false, muted))
                val zones = listOf("Europe/Paris", "Europe/London", "America/New_York", "America/Los_Angeles",
                    "Asia/Tokyo", "Australia/Sydney", "Africa/Casablanca", "America/Sao_Paulo", "Asia/Dubai", "Pacific/Auckland")
                val format = SimpleDateFormat("HH:mm · EEEE d MMM", Locale.FRANCE)
                addView(card {
                    zones.forEach { zone ->
                        format.timeZone = java.util.TimeZone.getTimeZone(zone)
                        addView(tv("${zone.substringAfter("/").replace("_", " ")} : ${format.format(Date())}", 15f, zone == "Europe/Paris"))
                    }
                })
                addView(wideBtn("↻ Actualiser", true) { showTool("fuseaux") })
            }
            "cesar" -> toolScreen("Chiffre de César / ROT13") {
                val field = input("Texte à coder ou décoder", "Leaf", multi = true)
                addView(field)
                var shift = 13
                val shiftBox = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                fun drawShift() {
                    shiftBox.removeAllViews()
                    shiftBox.addView(tv("Décalage : $shift (13 = ROT13)", 13f, true, accent))
                    shiftBox.addView(chipRow(listOf("1", "3", "7", "13", "25"), shift.toString()) { shift = it.toInt(); drawShift() })
                }
                drawShift(); addView(shiftBox)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("Coder →", true) {
                    result.removeAllViews()
                    val out = caesar(field.text.toString(), shift)
                    result.addView(card { addView(tv(out, 16f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                row.addView(btn("Décoder ←") {
                    result.removeAllViews()
                    val out = caesar(field.text.toString(), -shift)
                    result.addView(card { addView(tv(out, 16f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                addView(row); addView(result)
                addView(tv("Seules les lettres A-Z sont décalées ; accents et chiffres restent tels quels.", 12f, false, muted))
            }
            "url" -> toolScreen("Encodage URL") {
                val field = input("Texte ou URL encodée", "café leaf", multi = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(btn("Encoder", true) {
                    result.removeAllViews()
                    val out = java.net.URLEncoder.encode(field.text.toString(), "UTF-8").replace("+", "%20")
                    result.addView(card { addView(tv(out, 15f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                row.addView(btn("Décoder") {
                    result.removeAllViews()
                    val out = try { java.net.URLDecoder.decode(field.text.toString(), "UTF-8") }
                        catch (_: Exception) { "⚠ Encodage URL invalide." }
                    result.addView(card { addView(tv(out, 15f, true, accent)); addView(btn("Copier") { copyText(out) }) })
                })
                addView(row); addView(result)
            }
            "json" -> toolScreen("JSON : formater & vérifier") {
                val field = input("Colle ton JSON ici", "{\"leaf\": true}", multi = true)
                addView(field)
                val result = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                addView(wideBtn("Formater et vérifier", true) {
                    result.removeAllViews()
                    val text = field.text.toString().trim()
                    val formatted = try {
                        when {
                            text.startsWith("{") -> JSONObject(text).toString(2)
                            text.startsWith("[") -> JSONArray(text).toString(2)
                            else -> null
                        }
                    } catch (_: Exception) { null }
                    if (formatted == null) {
                        result.addView(tv("⚠ JSON invalide : vérifie les accolades, crochets et guillemets.", 15f, true))
                    } else {
                        result.addView(card {
                            addView(tv("✅ JSON valide · ${formatted.length} caractères", 15f, true, accent))
                            addView(tv(formatted.take(4000), 12f).apply { typeface = Typeface.MONOSPACE })
                            addView(btn("Copier le JSON formaté") { copyText(formatted) })
                        })
                    }
                })
                addView(result)
            }
        }
    }

    private fun exportData(): String {
        val root = JSONObject()
        root.put("app", "LeafConvert").put("version", 3)
        root.put("history", JSONArray(history()))
        root.put("favorites", JSONArray(favorites()))
        root.put("history_struct", JSONArray(stringListPref("history_struct_v3")))
        root.put("tool_recents", JSONArray(toolRecents()))
        return root.toString(2)
    }

    private fun importData(text: String) {
        try {
            val root = JSONObject(text.trim())
            val hist = history()
            val imported = root.optJSONArray("history") ?: JSONArray()
            var added = 0
            for (i in 0 until imported.length()) {
                val entry = imported.optString(i)
                if (entry.isNotBlank() && entry !in hist) { hist.add(entry); added++ }
            }
            saveStringListPref("history_v2", hist.take(100))
            val favs = favorites()
            val importedFavs = root.optJSONArray("favorites") ?: JSONArray()
            for (i in 0 until importedFavs.length()) {
                val pair = importedFavs.optString(i)
                if (pair.isNotBlank() && pair !in favs) favs.add(pair)
            }
            saveStringListPref("favorites_v2", favs)
            val structured = stringListPref("history_struct_v3")
            val importedStruct = root.optJSONArray("history_struct") ?: JSONArray()
            for (i in 0 until importedStruct.length()) {
                val entry = importedStruct.optString(i)
                if (entry.isNotBlank() && entry !in structured) structured.add(entry)
            }
            saveStringListPref("history_struct_v3", structured.take(100))
            toast("$added conversion(s) importée(s), sans écraser ton historique.")
            showHome()
        } catch (_: Exception) { toast("Fichier JSON non reconnu pour LeafConvert.") }
    }
}
