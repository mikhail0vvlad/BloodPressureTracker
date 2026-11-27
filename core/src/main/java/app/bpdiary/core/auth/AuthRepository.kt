package app.bpdiary.core.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(private val auth: FirebaseAuth) : AutoCloseable {
    private val status = MutableStateFlow(auth.currentUser != null)
    val signedIn: StateFlow<Boolean> = status.asStateFlow()
    private val listener = FirebaseAuth.AuthStateListener { status.value = it.currentUser != null }

    init {
        auth.addAuthStateListener(listener)
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = try {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Result.success(Unit)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    fun signOut() = auth.signOut()

    override fun close() = auth.removeAuthStateListener(listener)
}
