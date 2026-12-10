package com.ali.customkeyboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFF1E1E2C.toInt())
        }

        val title = TextView(this).apply {
            text = "إعدادات كيبورد المطور علي"
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
        }

        val btnEnable = Button(this).apply {
            text = "1. تفعيل الكيبورد من إعدادات النظام"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }

        val btnSelect = Button(this).apply {
            text = "2. اختيار الكيبورد للاستخدام"
            setOnClickListener {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
        }

        // زر التواصل المباشر مع المطور علي عبر واتساب
        val btnContactDev = Button(this).apply {
            text = "تواصل مع المطور علي (واتساب)"
            setBackgroundColor(0xFF25D366.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                val phoneNumber = "967778408430"
                val message = Uri.encode("مرحباً أستاذ علي، أتواصل معك بخصوص تطبيق الكيبورد.")
                val url = "https://wa.me/$phoneNumber?text=$message"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                startActivity(intent)
            }
        }

        layout.addView(title)
        layout.addView(btnEnable)
        layout.addView(btnSelect)
        layout.addView(btnContactDev)

        setContentView(layout)
    }
}

