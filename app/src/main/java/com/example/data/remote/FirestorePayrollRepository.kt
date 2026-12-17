package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.AttendanceDayEntity
import com.example.data.local.BackupBundle
import com.example.data.local.CompanyEntity
import com.example.data.local.CompanySettingsEntity
import com.example.data.local.LeaveTypeEntity
import com.example.data.local.PayPeriodEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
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
import java.time.LocalDate

class FirestorePayrollRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String): DocumentReference =
        db.collection("users").document(uid)

    private fun companyDoc(uid: String, companyId: Long): DocumentReference =
        userDoc(uid).collection("companies").document(FirestoreMappers.companyDocId(companyId))

    fun observeUserProfile(userId: String): Flow<CloudUserProfile?> = flow {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank() && uid == userId) {
            "User must be signed in with matching UID to observe profile."
        }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        CloudUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudCompanies(userId: String): Flow<List<CloudCompany>> = flow {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank() && uid == userId) {
            "User must be signed in with matching UID to observe companies."
        }
        val path = "users/$userId/companies"
        emitAll(
            userDoc(userId).collection("companies")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudCompany::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private suspend fun upsertPreservingCreatedAt(
        docRef: DocumentReference,
        createMap: Map<String, Any>,
        updateMap: Map<String, Any>
    ) {
        val existing = docRef.get().await()
        if (!existing.exists()) {
            docRef.set(createMap).await()
        } else {
            docRef.update(updateMap).await()
        }
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        markSynced: Boolean = false
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val cleanName = displayName.trim().take(120)
            val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanEmail != null) createMap["email"] = cleanEmail
                if (markSynced) createMap["lastSyncedAt"] = FieldValue.serverTimestamp()
                ref.set(createMap).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "email" to (cleanEmail ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (markSynced) updateMap["lastSyncedAt"] = FieldValue.serverTimestamp()
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncCompany(company: CompanyEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(company.id > 0L) { "Company ID must be positive" }
            val ref = companyDoc(uid, company.id)
            path = ref.path
            upsertPreservingCreatedAt(
                ref,
                FirestoreMappers.companyToCreateMap(uid, company),
                FirestoreMappers.companyToUpdateMap(company)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSettings(settings: CompanySettingsEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(settings.companyId > 0L) { "Company ID must be positive" }
            val ref = companyDoc(uid, settings.companyId).collection("settings").document("default")
            path = ref.path
            upsertPreservingCreatedAt(
                ref,
                FirestoreMappers.settingsToCreateMap(uid, settings),
                FirestoreMappers.settingsToUpdateMap(settings)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncLeaveType(leaveType: LeaveTypeEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(leaveType.companyId > 0L && leaveType.id > 0L) { "IDs must be positive" }
            val ref = companyDoc(uid, leaveType.companyId)
                .collection("leaveTypes")
                .document(FirestoreMappers.leaveTypeDocId(leaveType.id))
            path = ref.path
            upsertPreservingCreatedAt(
                ref,
                FirestoreMappers.leaveTypeToCreateMap(uid, leaveType),
                FirestoreMappers.leaveTypeToUpdateMap(leaveType)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLeaveType(companyId: Long, leaveTypeId: Long): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(companyId > 0L && leaveTypeId > 0L) { "IDs must be positive" }
            val ref = companyDoc(uid, companyId)
                .collection("leaveTypes")
                .document(FirestoreMappers.leaveTypeDocId(leaveTypeId))
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPeriod(period: PayPeriodEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(period.companyId > 0L && period.id > 0L) { "IDs must be positive" }
            val ref = companyDoc(uid, period.companyId)
                .collection("periods")
                .document(FirestoreMappers.periodDocId(period.id))
            path = ref.path
            upsertPreservingCreatedAt(
                ref,
                FirestoreMappers.periodToCreateMap(uid, period),
                FirestoreMappers.periodToUpdateMap(period)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncAttendanceDay(day: AttendanceDayEntity): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(day.companyId > 0L && day.id > 0L) { "IDs must be positive" }
            val ref = companyDoc(uid, day.companyId)
                .collection("attendanceDays")
                .document(FirestoreMappers.dayDocId(day.date))
            path = ref.path
            upsertPreservingCreatedAt(
                ref,
                FirestoreMappers.dayToCreateMap(uid, day),
                FirestoreMappers.dayToUpdateMap(day)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendanceDay(companyId: Long, date: LocalDate): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            require(companyId > 0L) { "Company ID must be positive" }
            val ref = companyDoc(uid, companyId)
                .collection("attendanceDays")
                .document(FirestoreMappers.dayDocId(date))
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCompanyCascade(companyId: Long): Result<Unit> {
        val docId = FirestoreMappers.companyDocId(companyId)
        return deleteCompanyDocCascade(docId)
    }

    private suspend fun deleteCompanyDocCascade(companyDocId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies/$companyDocId"
        return try {
            val uid = requireUserId()
            val cRef = userDoc(uid).collection("companies").document(companyDocId)
            path = cRef.path
            for (sub in listOf("settings", "leaveTypes", "periods", "attendanceDays")) {
                val snap = cRef.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            cRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushFullBundle(
        bundle: BackupBundle,
        displayName: String,
        email: String?
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            ensureUserProfile(displayName, email, markSynced = false).getOrThrow()

            val targetCompanyDocIds = bundle.companies.map { FirestoreMappers.companyDocId(it.id) }.toSet()
            path = "users/$uid/companies"
            val existingCloudCompanies = userDoc(uid).collection("companies").get().await()
            for (cloudDoc in existingCloudCompanies.documents) {
                if (cloudDoc.id !in targetCompanyDocIds) {
                    deleteCompanyDocCascade(cloudDoc.id).getOrThrow()
                }
            }

            for (company in bundle.companies) {
                syncCompany(company).getOrThrow()
            }
            for (settings in bundle.settings) {
                syncSettings(settings).getOrThrow()
            }
            for (lt in bundle.leaveTypes) {
                syncLeaveType(lt).getOrThrow()
            }
            for (period in bundle.periods) {
                syncPeriod(period).getOrThrow()
            }
            for (day in bundle.attendanceDays) {
                if (day.id > 0L) {
                    syncAttendanceDay(day).getOrThrow()
                }
            }

            ensureUserProfile(displayName, email, markSynced = true).getOrThrow()
            Result.success(bundle.companies.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pullFullBundle(): Result<BackupBundle> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companies"
        return try {
            val uid = requireUserId()
            val companiesRef = userDoc(uid).collection("companies")
            path = companiesRef.path
            val companySnap = companiesRef.get().await()

            val companies = mutableListOf<CompanyEntity>()
            val settings = mutableListOf<CompanySettingsEntity>()
            val leaveTypes = mutableListOf<LeaveTypeEntity>()
            val periods = mutableListOf<PayPeriodEntity>()
            val days = mutableListOf<AttendanceDayEntity>()

            for (cDoc in companySnap.documents) {
                val cloudCompany = cDoc.toObject(
                    CloudCompany::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: continue
                val entity = FirestoreMappers.companyFromCloud(cloudCompany) ?: continue
                companies.add(entity)

                path = "${cDoc.reference.path}/settings"
                val sDocs = cDoc.reference.collection("settings").get().await()
                val sEntity = sDocs.documents.firstOrNull()?.toObject(
                    CloudCompanySettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let { FirestoreMappers.settingsFromCloud(it, entity.id) }
                    ?: CompanySettingsEntity(companyId = entity.id)
                settings.add(sEntity)

                path = "${cDoc.reference.path}/leaveTypes"
                val ltDocs = cDoc.reference.collection("leaveTypes").get().await()
                for (ltDoc in ltDocs.documents) {
                    ltDoc.toObject(
                        CloudLeaveType::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { FirestoreMappers.leaveTypeFromCloud(it, entity.id) }
                        ?.let { leaveTypes.add(it) }
                }

                path = "${cDoc.reference.path}/periods"
                val pDocs = cDoc.reference.collection("periods").get().await()
                for (pDoc in pDocs.documents) {
                    pDoc.toObject(
                        CloudPayPeriod::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { FirestoreMappers.periodFromCloud(it, entity.id) }
                        ?.let { periods.add(it) }
                }

                path = "${cDoc.reference.path}/attendanceDays"
                val dDocs = cDoc.reference.collection("attendanceDays").get().await()
                for (dDoc in dDocs.documents) {
                    dDoc.toObject(
                        CloudAttendanceDay::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.let { FirestoreMappers.dayFromCloud(it, entity.id) }
                        ?.let { days.add(it) }
                }
            }

            Result.success(
                BackupBundle(
                    companies = companies.sortedBy { it.createdAt },
                    settings = settings,
                    leaveTypes = leaveTypes.sortedBy { it.sortOrder },
                    periods = periods.sortedByDescending { it.startDate },
                    attendanceDays = days.sortedBy { it.date }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }
}
