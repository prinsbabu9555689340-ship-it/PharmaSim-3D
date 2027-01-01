package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseLabRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = try { Firebase.auth } catch (_: Exception) { null }
) {
    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firestore database is not configured in this build.")

    private fun requireUserId(): String =
        auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Student must be signed in with Google before accessing cloud storage.")

    fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val firestore = db ?: run { emit(null); return@flow }
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            firestore.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth?.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProfile(profile: StudentProfile): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Signed-in user mismatch; refusing cross-user write." }
            val firestore = requireDb()
            val docRef = firestore.collection("users").document(uid)
            val existing = docRef.get().await()

            val sanitizedCompleted = profile.completedPracticals.distinct().take(50)
            if (!existing.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "studentName" to profile.studentName.trim().take(80),
                    "email" to profile.email.trim().take(120),
                    "collegeName" to profile.collegeName.trim().take(120),
                    "rollNumber" to profile.rollNumber.trim().take(40),
                    "course" to profile.course,
                    "year" to profile.year,
                    "completedPracticals" to sanitizedCompleted,
                    "sandboxUnlocked" to profile.sandboxUnlocked,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "studentName" to profile.studentName.trim().take(80),
                    "collegeName" to profile.collegeName.trim().take(120),
                    "rollNumber" to profile.rollNumber.trim().take(40),
                    "course" to profile.course,
                    "year" to profile.year,
                    "completedPracticals" to sanitizedCompleted,
                    "sandboxUnlocked" to profile.sandboxUnlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markPracticalCompleted(
        userId: String,
        medicineId: String,
        currentCompleted: List<String>
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch; refusing cross-user write." }
            val updatedList = (currentCompleted + medicineId).distinct().take(50)
            requireDb().collection("users").document(uid)
                .update(
                    mapOf(
                        "completedPracticals" to updatedList,
                        "sandboxUnlocked" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeFormulations(userId: String): Flow<List<FormulationRecord>> = flow {
        val firestore = db ?: run { emit(emptyList()); return@flow }
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/formulations"
        emitAll(
            firestore.collection("users").document(userId)
                .collection("formulations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FormulationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth?.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveFormulation(record: FormulationRecord): Result<String> {
        var docPath = "users/${record.userId}/formulations"
        return try {
            val uid = requireUserId()
            check(uid == record.userId) { "Signed-in user mismatch; refusing cross-user write." }
            val docRef = requireDb().collection("users").document(uid)
                .collection("formulations").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "medicineId" to record.medicineId.take(64),
                "saltName" to record.saltName.take(100),
                "brandExample" to record.brandExample.take(100),
                "strengthMg" to record.strengthMg.coerceIn(0.1, 5000.0),
                "manufacturingMethod" to record.manufacturingMethod,
                "mode" to record.mode,
                "status" to record.status,
                "totalWeightMg" to record.totalWeightMg.coerceIn(0.1, 10000.0),
                "apiMg" to record.apiMg.coerceIn(0.0, 5000.0),
                "binderMg" to record.binderMg.coerceIn(0.0, 5000.0),
                "diluentMg" to record.diluentMg.coerceIn(0.0, 5000.0),
                "disintegrantMg" to record.disintegrantMg.coerceIn(0.0, 5000.0),
                "lubricantMg" to record.lubricantMg.coerceIn(0.0, 5000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
