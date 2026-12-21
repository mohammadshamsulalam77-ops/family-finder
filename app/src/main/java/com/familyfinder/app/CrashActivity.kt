package com.familyfinder.app

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CrashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crash)
        val error = intent.getStringExtra(EXTRA_ERROR) ?: "Unknown error"
        findViewById<TextView>(R.id.textCrashError).text = error
        findViewById<Button>(R.id.buttonCopyCrash).setOnClickListener {
            val clipboard = getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("Family Finder error", error))
            Toast.makeText(this, "Error copied", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_ERROR = "error"
    }
}
