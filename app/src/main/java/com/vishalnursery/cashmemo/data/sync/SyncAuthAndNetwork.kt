package com.vishalnursery.cashmemo.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.FirebaseTooManyRequestsException
import com.vishalnursery.cashmemo.domain.sync.SyncAuthState
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class FirebaseAuthClient(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val _authState = MutableStateFlow(readCurrentAuthState())
    val authState: StateFlow<SyncAuthState> = _authState.asStateFlow()

    private val listener = FirebaseAuth.AuthStateListener {
        _authState.value = readCurrentAuthState()
    }

    init {
        auth.addAuthStateListener(listener)
    }

    fun isSignedIn(): Boolean = auth.currentUser != null

    fun currentEmail(): String? = auth.currentUser?.email

    suspend fun signIn(email: String, password: String): Result<String> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            val msg = "Enter both email and password."
            _authState.value = SyncAuthState.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        return try {
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val signedInEmail = result.user?.email ?: cleanEmail
            _authState.value = SyncAuthState.SignedIn(signedInEmail)
            Result.success(signedInEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = mapAuthError(e)
            _authState.value = SyncAuthState.Error(message)
            Result.failure(IllegalStateException(message, e))
        }
    }

    fun signOut() {
        auth.signOut()
        _authState.value = SyncAuthState.SignedOut
    }

    private fun readCurrentAuthState(): SyncAuthState {
        val user = auth.currentUser ?: return SyncAuthState.SignedOut
        return SyncAuthState.SignedIn(user.email.orEmpty().ifBlank { user.uid })
    }

    companion object {
        fun mapAuthError(error: Throwable): String = when (error) {
            is FirebaseAuthInvalidUserException ->
                "Account not found or disabled. Check the Firebase Auth user."
            is FirebaseAuthInvalidCredentialsException ->
                "Incorrect email or password."
            is FirebaseTooManyRequestsException ->
                "Too many sign-in attempts. Please wait a minute and try again."
            is FirebaseNetworkException ->
                "No internet connection. Connect to the internet and try again."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Sign-in failed. Please try again."
        }
    }
}

class NetworkConnectivityMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _connectionState = MutableStateFlow(checkCurrentConnection())
    val connectionState: StateFlow<SyncConnectionState> = _connectionState.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _connectionState.value = checkCurrentConnection()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _connectionState.value = checkCurrentConnection()
        }

        override fun onLost(network: Network) {
            _connectionState.value = checkCurrentConnection()
        }

        override fun onUnavailable() {
            _connectionState.value = SyncConnectionState.Offline
        }
    }

    init {
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }
    }

    fun isOnline(): Boolean = checkCurrentConnection() == SyncConnectionState.Online

    private fun checkCurrentConnection(): SyncConnectionState {
        val active = connectivityManager.activeNetwork ?: return SyncConnectionState.Offline
        val caps = connectivityManager.getNetworkCapabilities(active) ?: return SyncConnectionState.Offline
        return if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            SyncConnectionState.Online
        } else {
            SyncConnectionState.Offline
        }
    }
}
