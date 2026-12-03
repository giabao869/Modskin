package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập Google để đồng bộ dữ liệu.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Phiên đăng nhập đã thay đổi." }
        }
        return uid
    }

    fun observeSavedMods(userId: String): Flow<List<SavedModEntity>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/saved_mods"
        emitAll(
            db.collection("users").document(uid).collection("saved_mods")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedModEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserSettings(userId: String): Flow<UserSettingsEntity?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/prefs"
        emitAll(
            db.collection("users").document(uid).collection("settings").document("prefs")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSettingsEntity::class.java,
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
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCustomMod(
        userId: String,
        title: String,
        category: ModCategoryKey,
        downloadUrl: String,
        fileName: String,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/saved_mods"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanUrl = downloadUrl.trim()
            val cleanFile = fileName.trim()
            require(cleanTitle.length in 1..80) { "Tên gói mod phải từ 1 đến 80 ký tự." }
            require(cleanUrl.length in 1..500) { "Liên kết tải không hợp lệ." }
            require(cleanFile.length in 1..150) { "Tên tệp không hợp lệ." }

            val docRef = db.collection("users").document(uid).collection("saved_mods").document()
            docPath = docRef.path
            val entity = SavedModEntity(
                userId = uid,
                title = cleanTitle,
                category = category.name,
                downloadUrl = cleanUrl,
                fileName = cleanFile,
                note = note,
                downloaded = false
            )
            docRef.set(entity.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markModDownloaded(userId: String, modId: String): Result<Unit> {
        var docPath = "users/$userId/saved_mods/$modId"
        return try {
            val uid = requireUserId(userId)
            require(modId.isNotBlank() && modId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "ID gói mod không hợp lệ."
            }
            val docRef = db.collection("users").document(uid).collection("saved_mods").document(modId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "downloaded" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedMod(userId: String, modId: String): Result<Unit> {
        var docPath = "users/$userId/saved_mods/$modId"
        return try {
            val uid = requireUserId(userId)
            require(modId.isNotBlank() && modId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "ID gói mod không hợp lệ."
            }
            val docRef = db.collection("users").document(uid).collection("saved_mods").document(modId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertUserSettings(
        userId: String,
        notifyOnComplete: Boolean,
        autoResolveDirectLink: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/settings/prefs"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("settings").document("prefs")
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "notifyOnComplete" to notifyOnComplete,
                        "autoResolveDirectLink" to autoResolveDirectLink,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "notifyOnComplete" to notifyOnComplete,
                        "autoResolveDirectLink" to autoResolveDirectLink,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
