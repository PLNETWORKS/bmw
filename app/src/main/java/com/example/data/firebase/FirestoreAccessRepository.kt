package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface AccessResolutionResult {
    data class Authorized(val user: AuthorizedUserRecord, val bootstrappedNow: Boolean = false) : AccessResolutionResult
    data class Denied(val email: String, val reason: String) : AccessResolutionResult
    data class Error(val message: String, val isOffline: Boolean) : AccessResolutionResult
}

object NamedFirestoreProvider {
    @Volatile
    private var configured = false

    fun getInstance(context: Context): FirebaseFirestore {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    runCatching {
                        val settings = firestoreSettings {
                            setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(50L * 1024L * 1024L)
                                    .build()
                            )
                        }
                        db.firestoreSettings = settings
                    }.onFailure { ex ->
                        Log.d("NamedFirestore", "Firestore settings already initialized: ${ex.message}")
                    }
                    configured = true
                }
            }
        }
        return db
    }
}

class FirestoreAccessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(NamedFirestoreProvider.getInstance(context))

    private fun requireSignedInEmail(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a Firestore.")
        val email = EmailValidation.normalize(user.email ?: "")
        check(EmailValidation.isValid(email)) { "La cuenta de Google no tiene un correo válido." }
        return user.uid to email
    }

    /**
     * Checks if the authenticated Google user exists and is active in `authorized_users`.
     * If `system_config/bootstrap` does not exist yet (first-ever setup), atomically registers
     * this verified Google account as the sole SUPERUSER and locks bootstrap permanently.
     */
    suspend fun resolveOrBootstrapCurrentUser(): AccessResolutionResult {
        val user = auth.currentUser ?: return AccessResolutionResult.Denied(
            email = "",
            reason = "No hay una sesión de Google activa."
        )
        val normalizedEmail = EmailValidation.normalize(user.email ?: "")
        if (!EmailValidation.isValid(normalizedEmail)) {
            return AccessResolutionResult.Denied(
                email = normalizedEmail,
                reason = "La cuenta de Google no proporcionó un correo válido."
            )
        }

        val userDocPath = "authorized_users/$normalizedEmail"
        val bootstrapPath = "system_config/bootstrap"

        return try {
            val userSnap = db.collection("authorized_users").document(normalizedEmail).get().await()
            if (userSnap.exists()) {
                val record = userSnap.toObject(
                    AuthorizedUserRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                return if (record != null && record.active) {
                    AccessResolutionResult.Authorized(record)
                } else {
                    AccessResolutionResult.Denied(
                        email = normalizedEmail,
                        reason = "Tu cuenta está desactivada. Contacta al Superusuario de Premiación La Primera."
                    )
                }
            }

            // User document does not exist yet — verify whether the app is uninitialized (no Superusuario yet)
            val bootstrapSnap = db.collection("system_config").document("bootstrap").get().await()
            if (!bootstrapSnap.exists()) {
                val displayName = user.displayName?.trim().takeIf { !it.isNullOrBlank() }
                    ?: normalizedEmail.substringBefore("@")
                val batch = db.batch()
                val bootstrapRef = db.collection("system_config").document("bootstrap")
                val superUserRef = db.collection("authorized_users").document(normalizedEmail)

                batch.set(
                    bootstrapRef,
                    mapOf(
                        "superuserEmail" to normalizedEmail,
                        "superuserUid" to user.uid,
                        "claimedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    superUserRef,
                    mapOf(
                        "email" to normalizedEmail,
                        "fullName" to displayName.take(120),
                        "whatsappPhone" to "",
                        "role" to AppUserRole.SUPERUSER.name,
                        "active" to true,
                        "createdByEmail" to normalizedEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()

                val created = AuthorizedUserRecord(
                    emailId = normalizedEmail,
                    email = normalizedEmail,
                    fullName = displayName.take(120),
                    whatsappPhone = "",
                    role = AppUserRole.SUPERUSER.name,
                    active = true,
                    createdByEmail = normalizedEmail
                )
                return AccessResolutionResult.Authorized(created, bootstrappedNow = true)
            }

            AccessResolutionResult.Denied(
                email = normalizedEmail,
                reason = "El correo $normalizedEmail no está registrado en authorized_users. Solicita acceso al Superusuario."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$userDocPath | $bootstrapPath")
            val firestoreEx = generateSequence<Throwable>(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            val isOffline = firestoreEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE
            AccessResolutionResult.Error(
                message = firestoreEx?.localizedMessage ?: e.localizedMessage ?: "Error verificando permisos en la nube",
                isOffline = isOffline
            )
        }
    }

    /**
     * Real-time observer on the currently signed-in user's authorization record.
     */
    fun observeCurrentUserAccess(email: String): Flow<AuthorizedUserRecord?> = flow {
        val (uid, normalized) = requireSignedInEmail()
        val target = EmailValidation.normalize(email).ifBlank { normalized }
        val path = "authorized_users/$target"
        emitAll(
            db.collection("authorized_users").document(target)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            AuthorizedUserRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Real-time list of all authorized users (SUPERUSER only per firestore.rules).
     */
    fun observeAllAuthorizedUsers(): Flow<List<AuthorizedUserRecord>> = flow {
        val (uid, _) = requireSignedInEmail()
        val path = "authorized_users"
        emitAll(
            db.collection("authorized_users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuthorizedUserRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<AuthorizedUserRecord> {
                            when (it.roleEnum()) {
                                AppUserRole.SUPERUSER -> 0
                                AppUserRole.SUPERVISOR -> 1
                                AppUserRole.OPERADOR -> 2
                            }
                        }.thenBy { it.fullName.lowercase() }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Creates or updates a Supervisor or Operador in `authorized_users`.
     * Strictly prevents creating any additional SUPERUSER.
     */
    suspend fun saveAuthorizedUser(
        rawEmail: String,
        fullName: String,
        whatsappPhone: String,
        role: AppUserRole,
        active: Boolean,
        isEditingExisting: Boolean
    ): Result<Unit> {
        val normalizedEmail = EmailValidation.normalize(rawEmail)
        val path = "authorized_users/$normalizedEmail"
        return try {
            val (_, actorEmail) = requireSignedInEmail()
            require(EmailValidation.isValid(normalizedEmail)) {
                "Ingresa un correo electrónico de Google válido."
            }
            val cleanName = fullName.trim().take(120)
            require(cleanName.isNotEmpty()) { "Ingresa el nombre completo del usuario." }
            val cleanPhone = whatsappPhone.trim().take(32)

            val docRef = db.collection("authorized_users").document(normalizedEmail)
            if (isEditingExisting) {
                val snap = docRef.get().await()
                val existingRole = AppUserRole.fromRaw(snap.getString("role"))
                if (existingRole == AppUserRole.SUPERUSER) {
                    docRef.update(
                        mapOf(
                            "fullName" to cleanName,
                            "whatsappPhone" to cleanPhone,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    require(role != AppUserRole.SUPERUSER) {
                        "Solo puede existir un único Superusuario en el sistema."
                    }
                    docRef.update(
                        mapOf(
                            "fullName" to cleanName,
                            "whatsappPhone" to cleanPhone,
                            "role" to role.name,
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                require(role != AppUserRole.SUPERUSER) {
                    "Solo puede existir un único Superusuario en el sistema."
                }
                val existingSnap = docRef.get().await()
                require(!existingSnap.exists()) {
                    "El correo $normalizedEmail ya está registrado. Edítalo desde la lista."
                }
                docRef.set(
                    mapOf(
                        "email" to normalizedEmail,
                        "fullName" to cleanName,
                        "whatsappPhone" to cleanPhone,
                        "role" to role.name,
                        "active" to active,
                        "createdByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isEditingExisting) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun setAuthorizedUserActive(rawEmail: String, active: Boolean): Result<Unit> {
        val normalizedEmail = EmailValidation.normalize(rawEmail)
        val path = "authorized_users/$normalizedEmail"
        return try {
            requireSignedInEmail()
            require(EmailValidation.isValid(normalizedEmail)) { "Correo inválido" }
            db.collection("authorized_users").document(normalizedEmail)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAuthorizedUser(rawEmail: String): Result<Unit> {
        val normalizedEmail = EmailValidation.normalize(rawEmail)
        val path = "authorized_users/$normalizedEmail"
        return try {
            requireSignedInEmail()
            require(EmailValidation.isValid(normalizedEmail)) { "Correo inválido" }
            db.collection("authorized_users").document(normalizedEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
