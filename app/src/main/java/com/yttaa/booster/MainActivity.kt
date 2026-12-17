package com.yttaa.booster

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val errorText = intent.getStringExtra("error") ?: "Tidak ada detail error."

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#090514"))
            setPadding(40, 80, 40, 40)
        }

        val title = TextView(this).apply {
            text = "YTTA BOOSTER - ERROR LOG"
            setTextColor(Color.parseColor("#00D4FF"))
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }

        val copyBtn = Button(this).apply {
            text = "Salin Error Log"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("YTTA Crash Log", errorText))
                Toast.makeText(this@CrashActivity, "Error disalin!", Toast.LENGTH_SHORT).show()
            }
        }

        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = errorText
            setTextColor(Color.parseColor("#FF80AB"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(0, 24, 0, 24)
        }
        scroll.addView(body)

        root.addView(title)
        root.addView(copyBtn)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        setContentView(root)
    }
}
