package com.familyfinder.app.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.familyfinder.app.FamilyFinderApplication
import com.familyfinder.app.R
import com.familyfinder.app.main.MainActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class AuthActivity : AppCompatActivity() {
    private lateinit var editName: TextInputEditText
    private lateinit var editEmail: TextInputEditText
    private lateinit var editPassword: TextInputEditText
    private lateinit var buttonSignIn: Button
    private lateinit var buttonCreateAccount: Button
    private lateinit var progress: ProgressBar
    private lateinit var textError: TextView

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auth)
        bindViews()

        if (!FamilyFinderApplication.isFirebaseConfigured()) {
            buttonSignIn.isEnabled = false
            buttonCreateAccount.isEnabled = false
            showError("Firebase is not configured. Add the keys to local.properties.")
            return
        }

        if (auth.currentUser != null) {
            openMain()
            return
        }

        buttonSignIn.setOnClickListener { signIn() }
        buttonCreateAccount.setOnClickListener { createAccount() }
    }

    private fun bindViews() {
        editName = findViewById(R.id.editName)
        editEmail = findViewById(R.id.editEmail)
        editPassword = findViewById(R.id.editPassword)
        buttonSignIn = findViewById(R.id.buttonSignIn)
        buttonCreateAccount = findViewById(R.id.buttonCreateAccount)
        progress = findViewById(R.id.progressAuth)
        textError = findViewById(R.id.textAuthError)
    }

    private fun signIn() {
        val email = editEmail.text?.toString()?.trim() ?: ""
        val password = editPassword.text?.toString() ?: ""
        if (!validCredentials(email, password)) return

        setLoading(true)
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { openMain() }
            .addOnFailureListener { showError(it.localizedMessage ?: "Sign in failed") }
            .addOnCompleteListener { setLoading(false) }
    }

    private fun createAccount() {
        val name = editName.text?.toString()?.trim() ?: ""
        val email = editEmail.text?.toString()?.trim() ?: ""
        val password = editPassword.text?.toString() ?: ""
        if (name.isBlank()) {
            showError("Name is required")
            return
        }
        if (!validCredentials(email, password)) return

        setLoading(true)
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    showError("Could not create user")
                    return@addOnSuccessListener
                }
                val profile = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                user.updateProfile(profile).addOnCompleteListener {
                    val data = hashMapOf<String, Any>(
                        "uid" to user.uid,
                        "email" to (user.email ?: email),
                        "displayName" to name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    db.collection("users").document(user.uid).set(data)
                        .addOnCompleteListener { openMain() }
                }
            }
            .addOnFailureListener { showError(it.localizedMessage ?: "Could not create account") }
            .addOnCompleteListener { setLoading(false) }
    }

    private fun validCredentials(email: String, password: String): Boolean {
        if (!email.contains("@")) {
            showError("Enter a valid email address")
            return false
        }
        if (password.length < 6) {
            showError("Password must be at least 6 characters")
            return false
        }
        textError.visibility = View.GONE
        return true
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        buttonSignIn.isEnabled = !loading
        buttonCreateAccount.isEnabled = !loading
    }

    private fun showError(message: String) {
        textError.text = message
        textError.visibility = View.VISIBLE
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
