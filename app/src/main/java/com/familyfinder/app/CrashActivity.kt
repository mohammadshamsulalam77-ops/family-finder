package com.familyfinder.app

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CrashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val error = intent.getStringExtra(EXTRA_ERROR) ?: "Unknown error"
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.rgb(7, 27, 51))
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val title = TextView(this).apply {
            text = "Family Finder error"
            textSize = 22f
            setTextColor(Color.rgb(245, 185, 66))
            setTypeface(null, Typeface.BOLD)
        }
        val details = TextView(this).apply {
            text = error
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 16, 0, 16)
        }
        val copy = Button(this).apply {
            text = "Copy error"
            setOnClickListener {
                val clipboard = getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText("Family Finder error", error))
                Toast.makeText(this@CrashActivity, "Error copied", Toast.LENGTH_SHORT).show()
            }
        }
        container.addView(title)
        container.addView(details)
        container.addView(copy)
        scroll.addView(container)
        setContentView(scroll)
    }

    companion object {
        const val EXTRA_ERROR = "error"
    }
}
