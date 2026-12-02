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

// Player accounts on the akrplays Firebase project (Google and Guest sign-in only).
// Firestore: players/{uid} = profile, usernames/{name} = uniqueness index.
object AuthRepo {
    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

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
        Store.gamesCache = ""
        Store.clearLinkToken()
        Store.changeName("")
    }

    fun errorText(e: Exception): String = errorBase(e).ifBlank { e.javaClass.simpleName.ifBlank { "Something went wrong." } }

    private fun errorBase(e: Exception): String = when (e) {
        is FirebaseNetworkException -> "No internet connection."
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_TOO_MANY_REQUESTS" -> "Too many tries. Try again later."
            "ERROR_OPERATION_NOT_ALLOWED" -> "This sign-in method isn't enabled yet."
            else -> e.message ?: "Sign-in failed."
        }
        else -> e.message ?: "Something went wrong."
    }
}
