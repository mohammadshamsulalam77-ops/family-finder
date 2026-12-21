package com.familyfinder.app.auth

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.familyfinder.app.FamilyFinderApplication
import com.familyfinder.app.R
import com.familyfinder.app.main.MainActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream

class AuthActivity : AppCompatActivity() {
    private lateinit var nameInputLayout: TextInputLayout
    private lateinit var editName: TextInputEditText
    private lateinit var editEmail: TextInputEditText
    private lateinit var editPassword: TextInputEditText
    private lateinit var phoneInputLayout: TextInputLayout
    private lateinit var editPhone: TextInputEditText
    private lateinit var authModeToggle: MaterialButtonToggleGroup
    private lateinit var buttonSignIn: MaterialButton
    private lateinit var buttonCreateAccount: MaterialButton
    private lateinit var buttonAuthSubmit: Button
    private lateinit var buttonForgotPassword: Button
    private lateinit var buttonChoosePhoto: Button
    private lateinit var photoPreview: ImageView
    private lateinit var progress: ProgressBar
    private lateinit var textError: TextView

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var signUpMode = false
    private var photoData: String? = null
    private val photoPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val bitmap = contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            }
            if (bitmap == null) {
                showError("Could not read photo")
                return@registerForActivityResult
            }
            val maxSize = 256
            val scale = minOf(1f, maxSize.toFloat() / bitmap.width, maxSize.toFloat() / bitmap.height)
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
            val output = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, output)
            photoData = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            photoPreview.setImageBitmap(scaled)
            photoPreview.visibility = View.VISIBLE
        } catch (error: Exception) {
            showError(error.localizedMessage ?: "Could not read photo")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auth)
        bindViews()
        buttonChoosePhoto.setOnClickListener { photoPicker.launch("image/*") }
        buttonForgotPassword.setOnClickListener { resetPassword() }

        buttonSignIn.isChecked = true
        authModeToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                signUpMode = checkedId == R.id.buttonCreateAccount
                updateAuthMode()
            }
        }
        updateAuthMode()

        if (!FamilyFinderApplication.isFirebaseConfigured()) {
            val message = "Firebase is not configured. Authentication is unavailable until setup is complete."
            buttonAuthSubmit.setOnClickListener { showError(message) }
            return
        }

        buttonAuthSubmit.setOnClickListener {
            if (signUpMode) createAccount() else signIn()
        }
        if (auth.currentUser != null) {
            openMain()
            return
        }
    }

    private fun bindViews() {
        nameInputLayout = findViewById(R.id.nameInputLayout)
        editName = findViewById(R.id.editName)
        editEmail = findViewById(R.id.editEmail)
        editPassword = findViewById(R.id.editPassword)
        phoneInputLayout = findViewById(R.id.phoneInputLayout)
        editPhone = findViewById(R.id.editPhone)
        authModeToggle = findViewById(R.id.authModeToggle)
        buttonSignIn = findViewById(R.id.buttonSignIn)
        buttonCreateAccount = findViewById(R.id.buttonCreateAccount)
        buttonAuthSubmit = findViewById(R.id.buttonAuthSubmit)
        buttonForgotPassword = findViewById(R.id.buttonForgotPassword)
        buttonChoosePhoto = findViewById(R.id.buttonChoosePhoto)
        photoPreview = findViewById(R.id.photoPreview)
        progress = findViewById(R.id.progressAuth)
        textError = findViewById(R.id.textAuthError)
    }

    private fun updateAuthMode() {
        nameInputLayout.visibility = if (signUpMode) View.VISIBLE else View.GONE
        phoneInputLayout.visibility = if (signUpMode) View.VISIBLE else View.GONE
        buttonChoosePhoto.visibility = if (signUpMode) View.VISIBLE else View.GONE
        buttonForgotPassword.visibility = if (signUpMode) View.GONE else View.VISIBLE
        photoPreview.visibility = if (signUpMode && photoData != null) View.VISIBLE else View.GONE
        buttonAuthSubmit.text = if (signUpMode) {
            getString(R.string.create_account)
        } else {
            getString(R.string.sign_in)
        }
        textError.visibility = View.GONE
    }

    private fun resetPassword() {
        val email = editEmail.text?.toString()?.trim() ?: ""
        if (!email.contains("@")) {
            showError("Enter your email address first")
            return
        }
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                Toast.makeText(this, "Password reset email sent", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener { showError(it.localizedMessage ?: "Could not send reset email") }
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
                    photoData?.let { data["photoData"] = it }
                    editPhone.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let {
                        data["phoneNumber"] = it
                    }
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
        buttonAuthSubmit.isEnabled = !loading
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
