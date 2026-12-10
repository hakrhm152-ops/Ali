package com.ali.customkeyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.MotionEvent
import android.view.View
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.concurrent.thread

class CustomKeyboardService : InputMethodService() {

    private var isArabic = true
    private var isArabicNumbers = true
    private var isSymbols = false
    private val clipboardHistory = mutableListOf<String>()
    private var lastTouchX = 0f

    // مصفوفات الحروف والأرقام والتجويد والرموز
    private val arNumbers = listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠")
    private val enNumbers = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    private val arRow1 = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د")
    private val arRow2 = listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط")
    private val arRow3 = listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ", "ذ")

    private val enRow1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
    private val enRow2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    private val enRow3 = listOf("z", "x", "c", "v", "b", "n", "m")

    private val symRow1 = listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")")
    private val symRow2 = listOf("-", "_", "=", "+", "[", "]", "{", "}", "\\", "|")
    private val symRow3 = listOf(";", ":", " ", "\"", "<", ">", "/", "?", "~", "`")

    // علامات التشكيل والتجويد والرموز القرآنية
    private val tajweedMarks = listOf(
        "َ", "ً", "ُ", "ٌ", "ِ", "ٍ", "ْ", "ّ", "ٰ", "ٓ",
        "ۖ", "ۗ", "ۘ", "ۙ", "ۚ", "ۛ", "ۜ", "۞", "۩", "﷽",
        "ﷺ", "ﷻ", "﴿", "﴾", "ـ"
    )

    // توليد نطاق واسع من الإيموجيات تلقائياً
    private val allEmojis: List<String> by lazy {
        val list = mutableListOf<String>()
        val ranges = listOf(
            0x1F600..0x1F64F, // وجوه تعبيرية
            0x1F300..0x1F5FF, // رموز وأشياء
            0x1F680..0x1F6FF, // مواصلات وأماكن
            0x1F900..0x1F9FF, // إيموجيات إضافية
            0x2700..0x27BF    // رموز زخرفية
        )
        for (range in ranges) {
            for (code in range) {
                if (Character.isDefined(code)) {
                    list.add(String(Character.toChars(code)))
                }
            }
        }
        list
    }

    override fun onCreateInputView(): View {
        val root = layoutInflater.inflate(R.layout.keyboard_layout, null)
        setupClipboardListener()
        setupKeys(root)
        setupToolbar(root)
        setupCalculator(root)
        setupSpaceTrackpad(root)
        return root
    }

    // مراقبة الحافظة لحفظ النصوص المنسوخة تلقائياً
    private fun setupClipboardListener() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.addPrimaryClipChangedListener {
            val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
            if (!text.isNullOrBlank() && !clipboardHistory.contains(text)) {
                clipboardHistory.add(0, text)
                if (clipboardHistory.size > 30) clipboardHistory.removeAt(clipboardHistory.size - 1)
            }
        }
    }

    private fun setupKeys(root: View) {
        val rowNum = root.findViewById<LinearLayout>(R.id.row_numbers)
        val r1 = root.findViewById<LinearLayout>(R.id.row_1)
        val r2 = root.findViewById<LinearLayout>(R.id.row_2)
        val r3 = root.findViewById<LinearLayout>(R.id.row_3)

        rowNum.removeAllViews(); r1.removeAllViews(); r2.removeAllViews(); r3.removeAllViews()

        val nums = if (isArabicNumbers) arNumbers else enNumbers
        populateRow(rowNum, nums)

        when {
            isSymbols -> {
                populateRow(r1, symRow1)
                populateRow(r2, symRow2)
                populateRow(r3, symRow3)
            }
            isArabic -> {
                populateRow(r1, arRow1)
                populateRow(r2, arRow2)
                populateRow(r3, arRow3)
            }
            else -> {
                populateRow(r1, enRow1)
                populateRow(r2, enRow2)
                populateRow(r3, enRow3)
            }
        }

        // أزرار التحكم السفلية
        root.findViewById<Button>(R.id.btn_lang).setOnClickListener {
            isArabic = !isArabic
            isSymbols = false
            setupKeys(root)
        }
        root.findViewById<Button>(R.id.btn_symbols).setOnClickListener {
            isSymbols = !isSymbols
            setupKeys(root)
        }
        root.findViewById<Button>(R.id.btn_comma).setOnClickListener { commitText(if (isArabic) "،" else ",") }
        root.findViewById<Button>(R.id.btn_dot).setOnClickListener { commitText(".") }
        root.findViewById<Button>(R.id.btn_enter).setOnClickListener { commitText("\n") }
        root.findViewById<Button>(R.id.btn_backspace).setOnClickListener {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }
    }

    private fun populateRow(container: LinearLayout, keys: List<String>) {
        for (key in keys) {
            val btn = Button(this).apply {
                text = key
                textSize = 16f
                setTextColor(0xFFFFFFFF.toInt())
                setBackgroundColor(0xFF2D2D44.toInt())
                isAllCaps = false
                val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                params.setMargins(2, 2, 2, 2)
                layoutParams = params
                setOnClickListener { commitText(key) }
            }
            container.addView(btn)
        }
    }

    private fun setupToolbar(root: View) {
        val mainKeys = root.findViewById<LinearLayout>(R.id.main_keys_container)
        val grid = root.findViewById<GridView>(R.id.dynamic_grid)
        val calc = root.findViewById<LinearLayout>(R.id.calc_container)
        val trans = root.findViewById<LinearLayout>(R.id.translate_container)

        fun showOnly(target: View) {
            mainKeys.visibility = View.GONE
            grid.visibility = View.GONE
            calc.visibility = View.GONE
            trans.visibility = View.GONE
            target.visibility = View.VISIBLE
        }

        // فتح الإعدادات والتواصل مع المطور
        root.findViewById<Button>(R.id.btn_settings).setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }

        // زر الإيموجي
        root.findViewById<Button>(R.id.btn_emoji).setOnClickListener {
            if (grid.visibility == View.VISIBLE && grid.numColumns == 7) {
                showOnly(mainKeys)
            } else {
                grid.numColumns = 7
                grid.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, allEmojis)
                grid.setOnItemClickListener { _, _, pos, _ -> commitText(allEmojis[pos]) }
                showOnly(grid)
            }
        }

        // زر الحافظة
        root.findViewById<Button>(R.id.btn_clipboard).setOnClickListener {
            if (grid.visibility == View.VISIBLE && grid.numColumns == 1) {
                showOnly(mainKeys)
            } else {
                grid.numColumns = 1
                val items = if (clipboardHistory.isEmpty()) listOf("الحافظة فارغة حالياً") else clipboardHistory
                grid.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, items)
                grid.setOnItemClickListener { _, _, pos, _ ->
                    if (clipboardHistory.isNotEmpty()) commitText(clipboardHistory[pos])
                }
                showOnly(grid)
            }
        }

        // زر علامات التجويد والتشكيل
        root.findViewById<Button>(R.id.btn_tajweed).setOnClickListener {
            if (grid.visibility == View.VISIBLE && grid.numColumns == 5) {
                showOnly(mainKeys)
            } else {
                grid.numColumns = 5
                grid.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, tajweedMarks)
                grid.setOnItemClickListener { _, _, pos, _ -> commitText(tajweedMarks[pos]) }
                showOnly(grid)
            }
        }

        // زر تبديل الأرقام العربية والإنجليزية
        root.findViewById<Button>(R.id.btn_numbers).setOnClickListener {
            isArabicNumbers = !isArabicNumbers
            setupKeys(root)
        }

        // زر الآلة الحاسبة
        root.findViewById<Button>(R.id.btn_calc).setOnClickListener {
            if (calc.visibility == View.VISIBLE) showOnly(mainKeys) else showOnly(calc)
        }

        // زر الترجمة الفورية
        root.findViewById<Button>(R.id.btn_translate).setOnClickListener {
            trans.visibility = if (trans.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        root.findViewById<Button>(R.id.btn_do_translate).setOnClickListener {
            val input = root.findViewById<EditText>(R.id.et_translate_input)
            val textToTranslate = input.text.toString()
            if (textToTranslate.isNotBlank()) {
                translateText(textToTranslate) { translated ->
                    input.post {
                        commitText(translated)
                        input.setText("")
                        trans.visibility = View.GONE
                    }
                }
            }
        }

        // زر مسح النص بالكامل من حقل الكتابة
        root.findViewById<Button>(R.id.btn_clear_all).setOnClickListener {
            val ic = currentInputConnection ?: return@setOnClickListener
            val before = ic.getTextBeforeCursor(1000, 0)?.length ?: 0
            val after = ic.getTextAfterCursor(1000, 0)?.length ?: 0
            ic.deleteSurroundingText(before, after)
        }
    }

    // ميزة مسار المسافة (السحب يميناً ويساراً لتحريك المؤشر)
    private fun setupSpaceTrackpad(root: View) {
        val spaceBtn = root.findViewById<Button>(R.id.btn_space)
        spaceBtn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> lastTouchX = event.x
                MotionEvent.ACTION_MOVE -> {
                    val diff = event.x - lastTouchX
                    if (diff > 25) {
                        moveCursor(1)
                        lastTouchX = event.x
                    } else if (diff < -25) {
                        moveCursor(-1)
                        lastTouchX = event.x
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (Math.abs(event.x - lastTouchX) < 15) commitText(" ")
                }
            }
            true
        }
    }

    private fun moveCursor(offset: Int) {
        val ic = currentInputConnection ?: return
        val textBefore = ic.getTextBeforeCursor(100, 0) ?: return
        val newPos = (textBefore.length + offset).coerceAtLeast(0)
        ic.setSelection(newPos, newPos)
    }

    // برمجة الآلة الحاسبة المدمجة
    private fun setupCalculator(root: View) {
        val display = root.findViewById<TextView>(R.id.tv_calc_display)
        val grid = root.findViewById<GridLayout>(R.id.calc_grid)
        val buttons = listOf(
            "7", "8", "9", "/",
            "4", "5", "6", "*",
            "1", "2", "3", "-",
            "C", "0", "=", "+"
        )
        var currentExpr = ""

        for (label in buttons) {
            val btn = Button(this).apply {
                text = label
                setTextColor(0xFFFFFFFF.toInt())
                setBackgroundColor(0xFF3A3A52.toInt())
                setOnClickListener {
                    when (label) {
                        "C" -> { currentExpr = ""; display.text = "0" }
                        "=" -> {
                            currentExpr = evalSimpleMath(currentExpr)
                            display.text = currentExpr
                        }
                        else -> { currentExpr += label; display.text = currentExpr }
                    }
                }
            }
            grid.addView(btn)
        }

        root.findViewById<Button>(R.id.btn_calc_insert).setOnClickListener {
            commitText(display.text.toString())
        }
    }

    private fun evalSimpleMath(expr: String): String {
        return try {
            val ops = listOf("+", "-", "*", "/")
            val op = ops.firstOrNull { expr.contains(it) } ?: return expr
            val parts = expr.split(op)
            val a = parts[0].toDouble()
            val b = parts[1].toDouble()
            val res = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b != 0.0) a / b else 0.0
                else -> 0.0
            }
            if (res % 1 == 0.0) res.toInt().toString() else res.toString()
        } catch (e: Exception) {
            "خطأ"
        }
    }

    // ترجمة مجانية عبر API
    private fun translateText(text: String, onResult: (String) -> Unit) {
        thread {
            try {
                val encoded = URLEncoder.encode(text, "UTF-8")
                val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&q=$encoded")
                val conn = url.openConnection() as HttpURLConnection
                val response = conn.inputStream.bufferedReader().readText()
                val translated = response.substringAfter("\"").substringBefore("\"")
                onResult(translated)
            } catch (e: Exception) {
                onResult(text)
            }
        }
    }

    private fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }
}

