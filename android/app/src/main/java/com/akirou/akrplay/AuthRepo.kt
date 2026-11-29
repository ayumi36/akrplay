package com.akirou.akrplay

import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

// Player accounts on the akrplays Firebase project.
// Firestore: players/{uid} = profile, usernames/{name} = uniqueness index.
object AuthRepo {
    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    suspend fun signIn(email: String, password: String) {
        require(email.isNotBlank()) { "Enter your email." }
        require(password.isNotEmpty()) { "Enter your password." }
        val r = auth.signInWithEmailAndPassword(email, password).await()
        loadProfile(r.user?.uid)
    }

    suspend fun signUp(email: String, password: String, username: String) {
        val name = username.trim().lowercase()
        require(Regex("^[a-z0-9_]{3,20}$").matches(name)) { "Username: 3-20 letters, numbers or _." }
        require(email.isNotBlank()) { "Enter your email." }
        require(password.length >= 6) { "Password must be at least 6 characters." }
        if (db.collection("usernames").document(name).get().await().exists()) {
            throw IllegalArgumentException("That username is taken.")
        }
        val r = auth.createUserWithEmailAndPassword(email, password).await()
        val user = r.user ?: throw IllegalStateException("Sign-up failed.")
        try {
            val batch = db.batch()
            batch.set(
                db.collection("players").document(user.uid),
                mapOf("username" to name, "provider" to "password", "createdAt" to FieldValue.serverTimestamp()),
            )
            batch.set(db.collection("usernames").document(name), mapOf("uid" to user.uid))
            batch.commit().await()
        } catch (e: Exception) {
            runCatching { user.delete().await() }
            throw e
        }
        Store.changeName(name)
    }

    suspend fun reset(email: String) {
        require(email.isNotBlank()) { "Enter your email first." }
        auth.sendPasswordResetEmail(email).await()
    }

    suspend fun google(context: android.content.Context) {
        val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result = try {
            CredentialManager.create(context).getCredential(context, request)
        } catch (e: GetCredentialCancellationException) {
            return
        } catch (e: GetCredentialException) {
            throw IllegalStateException("Google sign-in failed (" + e.javaClass.simpleName + "). " + (e.message ?: ""))
        }
        val cred = result.credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw IllegalStateException("Google sign-in failed.")
        }
        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val r = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        val user = r.user ?: throw IllegalStateException("Google sign-in failed.")
        ensureProfile(user.uid, user.displayName, user.email)
    }

    private suspend fun ensureProfile(uid: String, displayName: String?, email: String?) {
        runCatching {
            val ref = db.collection("players").document(uid)
            val saved = ref.get().await().getString("username")
            if (!saved.isNullOrBlank()) {
                Store.changeName(saved)
                return
            }
            val base = (displayName ?: email?.substringBefore('@') ?: "player")
                .lowercase().replace(Regex("[^a-z0-9_]"), "").take(14).ifEmpty { "player" }.padEnd(3, '0')
            var name = base
            var tries = 0
            while (tries < 10 && db.collection("usernames").document(name).get().await().exists()) {
                name = base + (100..9999).random()
                tries++
            }
            val batch = db.batch()
            batch.set(ref, mapOf("username" to name, "provider" to "google", "createdAt" to FieldValue.serverTimestamp()))
            batch.set(db.collection("usernames").document(name), mapOf("uid" to uid))
            batch.commit().await()
            Store.changeName(name)
        }
    }

    suspend fun guest() {
        val r = auth.signInAnonymously().await()
        val uid = r.user?.uid ?: return
        val name = "guest_" + (1000..9999).random()
        runCatching {
            db.collection("players").document(uid).set(
                mapOf("username" to name, "provider" to "guest", "createdAt" to FieldValue.serverTimestamp()),
            ).await()
        }
        Store.changeName(name)
    }

    fun signOut() {
        auth.signOut()
        Store.token = ""
        Store.changeName("")
    }

    private suspend fun loadProfile(uid: String?) {
        if (uid == null) return
        runCatching {
            val name = db.collection("players").document(uid).get().await().getString("username")
            if (!name.isNullOrBlank()) Store.changeName(name)
        }
    }

    fun errorText(e: Exception): String = errorBase(e).ifBlank { e.javaClass.simpleName.ifBlank { "Something went wrong." } }

    private fun errorBase(e: Exception): String = when (e) {
        is IllegalArgumentException -> e.message ?: "Check your details."
        is FirebaseNetworkException -> "No internet connection."
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_INVALID_EMAIL" -> "That email looks invalid."
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" -> "Wrong email or password."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "That email already has an account."
            "ERROR_WEAK_PASSWORD" -> "Password is too weak."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many tries. Try again later."
            "ERROR_OPERATION_NOT_ALLOWED" -> "This sign-in method isn't enabled yet."
            else -> e.message ?: "Sign-in failed."
        }
        else -> e.message ?: "Something went wrong."
    }
}
