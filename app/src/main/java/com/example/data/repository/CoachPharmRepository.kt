package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.biometric.FaceEmbeddingEngine
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AuditLog
import com.example.data.model.ConsultationRequest
import com.example.data.model.ConsultationStatus
import com.example.data.model.DoctorProfile
import com.example.data.model.FaceEmbedding
import com.example.data.model.PassStatus
import com.example.data.model.PatientDirectoryEntry
import com.example.data.model.PharmacyPass
import com.example.data.model.PharmacyProfile
import com.example.data.model.PharmacyVerificationBundle
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionStatus
import com.example.data.model.PrescriptionUpload
import com.example.data.model.UploadStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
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
import java.security.MessageDigest
import java.util.UUID

data class PrescribedMedicineDraft(
  val medicineName: String,
  val dosage: String,
  val frequency: String,
  val durationDays: Int,
  val instructions: String? = null,
)

class CoachPharmRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

  private fun <T> observeListFlow(
    uid: String,
    path: String,
    flowProvider: () -> Flow<List<T>>,
  ): Flow<List<T>> = flow {
    if (uid.isBlank()) throw IllegalStateException("Authenticated UID required")
    emitAll(
      flowProvider().catch { error ->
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

  fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
    if (uid.isBlank()) throw IllegalStateException("Authenticated UID required")
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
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

  fun observeFaceEmbedding(uid: String): Flow<FaceEmbedding?> = flow {
    if (uid.isBlank()) throw IllegalStateException("Authenticated UID required")
    val path = "face_embeddings/$uid"
    emitAll(
      db.collection("face_embeddings").document(uid)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(FaceEmbedding::class.java, ServerTimestampBehavior.ESTIMATE)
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

  fun observeVerifiedDoctors(uid: String): Flow<List<DoctorProfile>> =
    observeListFlow(uid, "doctors") {
      db.collection("doctors")
        .whereEqualTo("verified", true)
        .snapshots()
        .map { it.toObjects(DoctorProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

  fun observeVerifiedPharmacies(uid: String): Flow<List<PharmacyProfile>> =
    observeListFlow(uid, "pharmacies") {
      db.collection("pharmacies")
        .whereEqualTo("verified", true)
        .snapshots()
        .map { it.toObjects(PharmacyProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

  fun observePatientPrescriptions(uid: String): Flow<List<Prescription>> =
    observeListFlow(uid, "prescriptions") {
      db.collection("prescriptions")
        .whereEqualTo("patientUid", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(Prescription::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observePatientItems(uid: String): Flow<List<PrescriptionItem>> =
    observeListFlow(uid, "prescription_items") {
      db.collection("prescription_items")
        .whereEqualTo("patientUid", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(PrescriptionItem::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observePatientUploads(uid: String): Flow<List<PrescriptionUpload>> =
    observeListFlow(uid, "prescription_uploads") {
      db.collection("prescription_uploads")
        .whereEqualTo("patientUid", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(PrescriptionUpload::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observePatientConsultations(uid: String): Flow<List<ConsultationRequest>> =
    observeListFlow(uid, "consultation_requests") {
      db.collection("consultation_requests")
        .whereEqualTo("patientUid", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(ConsultationRequest::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observeOpenConsultations(uid: String): Flow<List<ConsultationRequest>> =
    observeListFlow(uid, "consultation_requests") {
      db.collection("consultation_requests")
        .whereEqualTo("status", ConsultationStatus.OPEN_FOR_DOCTOR_REVIEW.name)
        .snapshots()
        .map { snap ->
          snap.toObjects(ConsultationRequest::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observePatientPasses(uid: String): Flow<List<PharmacyPass>> =
    observeListFlow(uid, "pharmacy_passes") {
      db.collection("pharmacy_passes")
        .whereEqualTo("patientUid", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(PharmacyPass::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observeDoctorPrescriptions(doctorUid: String): Flow<List<Prescription>> =
    observeListFlow(doctorUid, "prescriptions") {
      db.collection("prescriptions")
        .whereEqualTo("doctorUid", doctorUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(Prescription::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observeNetworkPendingUploads(doctorUid: String): Flow<List<PrescriptionUpload>> =
    observeListFlow(doctorUid, "prescription_uploads") {
      db.collection("prescription_uploads")
        .whereEqualTo("status", UploadStatus.PENDING_DOCTOR_VERIFICATION.name)
        .snapshots()
        .map { snap ->
          snap.toObjects(PrescriptionUpload::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  fun observePharmacistDispensedPrescriptions(pharmacistUid: String): Flow<List<Prescription>> =
    observeListFlow(pharmacistUid, "prescriptions") {
      db.collection("prescriptions")
        .whereEqualTo("lastDispensedByUid", pharmacistUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(Prescription::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
    }

  fun observeCareTeamPatients(doctorUid: String): Flow<List<PatientDirectoryEntry>> =
    observeListFlow(doctorUid, "patient_directory") {
      db.collection("patient_directory")
        .whereArrayContains("careTeamUids", doctorUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(PatientDirectoryEntry::class.java, ServerTimestampBehavior.ESTIMATE)
        }
    }

  fun observeAuditLogs(uid: String): Flow<List<AuditLog>> =
    observeListFlow(uid, "audit_logs") {
      db.collection("audit_logs")
        .whereEqualTo("actorUid", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

  suspend fun upsertUserProfile(
    displayName: String,
    email: String,
    role: UserRole,
    licenseNumber: String?,
    clinicName: String?,
    specialty: String = "Telemedicine & Primary Care",
    certificateAuthority: String? = null,
    certificateFileName: String? = null,
    certificateHash: String? = null,
    certificateExpiryMs: Long? = null,
    legalAttestationAccepted: Boolean = false,
    deviceTrustId: String,
    isExistingUser: Boolean,
    faceEnrolled: Boolean = false,
    faceConsentGranted: Boolean = false,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val userPath = "users/$uid"
    return try {
      val cleanName = displayName.trim().take(80)
      val cleanEmail = email.trim().take(120)
      val cleanLicense = licenseNumber?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
      val cleanClinic = clinicName?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
      val cleanAuthority = certificateAuthority?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
      val cleanCertName = certificateFileName?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
      val cleanCertHash = certificateHash?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
      val cleanExpiryMs = certificateExpiryMs?.takeIf { it > 0L }

      require(cleanName.isNotEmpty()) { "Display name is required" }
      require(cleanEmail.length >= 3) { "Valid email is required" }
      when (role) {
        UserRole.DOCTOR -> {
          require(cleanLicense != null && cleanLicense.matches(Regex("^MD-[0-9]{4,8}$"))) {
            "Doctor license must match format MD-123456"
          }
          require(!cleanAuthority.isNullOrBlank() && cleanAuthority.length >= 2) {
            "Issuing medical council / authority is required"
          }
          require(!cleanCertName.isNullOrBlank() && !cleanCertHash.isNullOrBlank() && cleanCertHash.length >= 8) {
            "Upload your official medical license certificate file"
          }
          require(cleanExpiryMs != null && cleanExpiryMs > System.currentTimeMillis()) {
            "Medical certificate expiry must be in the future"
          }
          require(legalAttestationAccepted) {
            "Accept the legal attestation before activating a Doctor account"
          }
        }
        UserRole.PHARMACIST -> {
          require(cleanLicense != null && cleanLicense.matches(Regex("^RX-[0-9]{4,8}$"))) {
            "Pharmacist license must match format RX-123456"
          }
          require(!cleanAuthority.isNullOrBlank() && cleanAuthority.length >= 2) {
            "Issuing pharmacy board / council is required"
          }
          require(!cleanCertName.isNullOrBlank() && !cleanCertHash.isNullOrBlank() && cleanCertHash.length >= 8) {
            "Upload your official pharmacy registration certificate file"
          }
          require(cleanExpiryMs != null && cleanExpiryMs > System.currentTimeMillis()) {
            "Pharmacy certificate expiry must be in the future"
          }
          require(legalAttestationAccepted) {
            "Accept the legal attestation before activating a Pharmacist account"
          }
        }
        UserRole.PATIENT -> Unit
      }

      val doctorsSnap = db.collection("doctors").whereEqualTo("verified", true).limit(15).get().await()
      val doctorUids = doctorsSnap.documents.map { it.id }.toMutableList()
      if (role == UserRole.DOCTOR && !doctorUids.contains(uid)) {
        doctorUids.add(0, uid)
      }

      val effectiveAttestation = if (role == UserRole.PATIENT) false else true
      val batch = db.batch()
      val userRef = db.collection("users").document(uid)
      val dirRef = db.collection("patient_directory").document(uid)

      if (isExistingUser) {
        val updates = mutableMapOf<String, Any?>(
          "displayName" to cleanName,
          "role" to role.name,
          "licenseNumber" to if (role == UserRole.PATIENT) null else cleanLicense,
          "clinicName" to if (role == UserRole.PATIENT) null else cleanClinic,
          "certificateAuthority" to if (role == UserRole.PATIENT) null else cleanAuthority,
          "certificateFileName" to if (role == UserRole.PATIENT) null else cleanCertName,
          "certificateHash" to if (role == UserRole.PATIENT) null else cleanCertHash,
          "certificateExpiryMs" to if (role == UserRole.PATIENT) null else cleanExpiryMs,
          "legalAttestationAccepted" to effectiveAttestation,
          "faceEnrolled" to faceEnrolled,
          "faceConsentGranted" to faceConsentGranted,
          "deviceTrustId" to deviceTrustId,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
        batch.update(userRef, updates)

        batch.update(
          dirRef,
          mapOf(
            "displayName" to cleanName,
            "role" to role.name,
            "faceEnrolled" to faceEnrolled,
            "careTeamUids" to doctorUids.take(20),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      } else {
        val createMap = mutableMapOf<String, Any?>(
          "userId" to uid,
          "displayName" to cleanName,
          "email" to cleanEmail,
          "role" to role.name,
          "licenseNumber" to if (role == UserRole.PATIENT) null else cleanLicense,
          "clinicName" to if (role == UserRole.PATIENT) null else cleanClinic,
          "certificateAuthority" to if (role == UserRole.PATIENT) null else cleanAuthority,
          "certificateFileName" to if (role == UserRole.PATIENT) null else cleanCertName,
          "certificateHash" to if (role == UserRole.PATIENT) null else cleanCertHash,
          "certificateExpiryMs" to if (role == UserRole.PATIENT) null else cleanExpiryMs,
          "legalAttestationAccepted" to effectiveAttestation,
          "faceEnrolled" to faceEnrolled,
          "faceConsentGranted" to faceConsentGranted,
          "deviceTrustId" to deviceTrustId,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
        batch.set(userRef, createMap)

        batch.set(
          dirRef,
          mapOf(
            "userId" to uid,
            "displayName" to cleanName,
            "role" to role.name,
            "faceEnrolled" to faceEnrolled,
            "careTeamUids" to doctorUids.take(20),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      if (role == UserRole.DOCTOR && cleanLicense != null && cleanAuthority != null && cleanCertName != null && cleanCertHash != null && cleanExpiryMs != null) {
        val docRef = db.collection("doctors").document(uid)
        val existingDoc = docRef.get().await()
        if (existingDoc.exists()) {
          batch.update(
            docRef,
            mapOf(
              "displayName" to cleanName,
              "specialty" to specialty.trim().ifEmpty { "Telemedicine & Primary Care" }.take(80),
              "licenseNumber" to cleanLicense,
              "clinicName" to (cleanClinic ?: "Coach Pharm Telehealth"),
              "certificateAuthority" to cleanAuthority,
              "certificateFileName" to cleanCertName,
              "certificateHash" to cleanCertHash,
              "certificateExpiryMs" to cleanExpiryMs,
              "legalAttestationAccepted" to true,
              "verified" to true,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        } else {
          batch.set(
            docRef,
            mapOf(
              "userId" to uid,
              "displayName" to cleanName,
              "specialty" to specialty.trim().ifEmpty { "Telemedicine & Primary Care" }.take(80),
              "licenseNumber" to cleanLicense,
              "clinicName" to (cleanClinic ?: "Coach Pharm Telehealth"),
              "certificateAuthority" to cleanAuthority,
              "certificateFileName" to cleanCertName,
              "certificateHash" to cleanCertHash,
              "certificateExpiryMs" to cleanExpiryMs,
              "legalAttestationAccepted" to true,
              "verified" to true,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }

      if (role == UserRole.PHARMACIST && cleanLicense != null && cleanAuthority != null && cleanCertName != null && cleanCertHash != null && cleanExpiryMs != null) {
        val pharmRef = db.collection("pharmacies").document(uid)
        val existingPharm = pharmRef.get().await()
        if (existingPharm.exists()) {
          batch.update(
            pharmRef,
            mapOf(
              "pharmacistName" to cleanName,
              "pharmacyName" to (cleanClinic ?: "Coach Pharm Dispensary"),
              "licenseNumber" to cleanLicense,
              "certificateAuthority" to cleanAuthority,
              "certificateFileName" to cleanCertName,
              "certificateHash" to cleanCertHash,
              "certificateExpiryMs" to cleanExpiryMs,
              "legalAttestationAccepted" to true,
              "verified" to true,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        } else {
          batch.set(
            pharmRef,
            mapOf(
              "userId" to uid,
              "pharmacistName" to cleanName,
              "pharmacyName" to (cleanClinic ?: "Coach Pharm Dispensary"),
              "licenseNumber" to cleanLicense,
              "certificateAuthority" to cleanAuthority,
              "certificateFileName" to cleanCertName,
              "certificateHash" to cleanCertHash,
              "certificateExpiryMs" to cleanExpiryMs,
              "legalAttestationAccepted" to true,
              "verified" to true,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }

      val certSummary = if (role != UserRole.PATIENT) {
        " | Legal cert ${cleanLicense} ($cleanAuthority, sha256:${cleanCertHash?.take(10)})"
      } else {
        ""
      }

      val logRef = db.collection("audit_logs").document()
      batch.set(
        logRef,
        mapOf(
          "actorUid" to uid,
          "actorRole" to role.name,
          "action" to if (isExistingUser) "ROLE_OR_PROFILE_UPDATED" else "ACCOUNT_REGISTERED",
          "targetId" to uid,
          "details" to "Configured ${role.label} profile on trusted device $deviceTrustId$certSummary",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userPath)
      Result.failure(e)
    }
  }

  suspend fun saveFaceEmbedding(
    embeddingVector: List<Double>,
    anglesCaptured: List<String>,
    consentGranted: Boolean,
    deviceTrustId: String,
    actorRole: UserRole,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val path = "face_embeddings/$uid"
    return try {
      require(consentGranted) { "Explicit biometric consent is required before saving face vectors." }
      require(embeddingVector.size in 12..64) { "Invalid face embedding vector dimensions." }
      require(anglesCaptured.isNotEmpty()) { "At least one face angle capture is required." }

      val docRef = db.collection("face_embeddings").document(uid)
      val existing = docRef.get().await()
      val batch = db.batch()

      if (existing.exists()) {
        batch.update(
          docRef,
          mapOf(
            "embeddingVector" to embeddingVector,
            "anglesCaptured" to anglesCaptured.take(6),
            "consentGranted" to true,
            "modelVersion" to FaceEmbeddingEngine.MODEL_VERSION,
            "deviceTrustId" to deviceTrustId,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      } else {
        batch.set(
          docRef,
          mapOf(
            "userId" to uid,
            "embeddingVector" to embeddingVector,
            "anglesCaptured" to anglesCaptured.take(6),
            "consentGranted" to true,
            "modelVersion" to FaceEmbeddingEngine.MODEL_VERSION,
            "deviceTrustId" to deviceTrustId,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      batch.update(
        db.collection("users").document(uid),
        mapOf(
          "faceEnrolled" to true,
          "faceConsentGranted" to true,
          "deviceTrustId" to deviceTrustId,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.update(
        db.collection("patient_directory").document(uid),
        mapOf(
          "faceEnrolled" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      val logRef = db.collection("audit_logs").document()
      batch.set(
        logRef,
        mapOf(
          "actorUid" to uid,
          "actorRole" to actorRole.name,
          "action" to "FACE_ENROLL",
          "targetId" to uid,
          "details" to "Stored ${embeddingVector.size}-dim numerical vector (${anglesCaptured.joinToString(",")}); zero raw images stored.",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun attemptPatientSelfAddMedicine(
    attemptedMedicineName: String,
    callerRole: UserRole,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val errorMsg = "Prescription required from a verified doctor"
    if (callerRole != UserRole.DOCTOR) {
      try {
        db.collection("audit_logs").document().set(
          mapOf(
            "actorUid" to uid,
            "actorRole" to callerRole.name,
            "action" to "BLOCKED_SELF_ADD",
            "targetId" to uid,
            "details" to "Blocked unverified self-addition of '$attemptedMedicineName': $errorMsg",
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "audit_logs")
      }
      return Result.failure(SecurityException(errorMsg))
    }
    return Result.failure(SecurityException(errorMsg))
  }

  suspend fun submitConsultationRequest(
    patientName: String,
    symptoms: String,
    suggestedTablet: String,
    suggestedDosage: String?,
    patientNotes: String?,
  ): Result<String> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val reqRef = db.collection("consultation_requests").document()
    return try {
      val cleanSymptoms = symptoms.trim().take(300)
      val cleanTablet = suggestedTablet.trim().take(120)
      require(cleanSymptoms.length >= 2) { "Describe your symptoms (at least 2 characters)" }
      require(cleanTablet.isNotEmpty()) { "Enter the tablet or medication inquiry for doctors to review" }

      val payload = mutableMapOf<String, Any?>(
        "patientUid" to uid,
        "patientName" to patientName.trim().take(80),
        "symptoms" to cleanSymptoms,
        "suggestedTablet" to cleanTablet,
        "suggestedDosage" to suggestedDosage?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
        "patientNotes" to patientNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
        "status" to ConsultationStatus.OPEN_FOR_DOCTOR_REVIEW.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>

      val batch = db.batch()
      batch.set(reqRef, payload)
      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to uid,
          "actorRole" to UserRole.PATIENT.name,
          "action" to "CONSULTATION_REQUESTED",
          "targetId" to reqRef.id,
          "details" to "Submitted tablet inquiry '$cleanTablet' to verified doctor network (awaiting doctor review)",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(reqRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, reqRef.path)
      Result.failure(e)
    }
  }

  suspend fun submitPrescriptionUpload(
    patientName: String,
    documentTitle: String,
    documentMimeType: String,
    documentHash: String,
    patientNote: String?,
    reviewerDoctorUids: List<String>,
  ): Result<String> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val docRef = db.collection("prescription_uploads").document()
    return try {
      require(documentTitle.isNotBlank()) { "Document title is required" }
      val reviewers = reviewerDoctorUids.distinct().take(10)
      val payload = mutableMapOf<String, Any?>(
        "patientUid" to uid,
        "patientName" to patientName.trim().take(80),
        "documentTitle" to documentTitle.trim().take(120),
        "documentMimeType" to documentMimeType.trim().take(60),
        "documentHash" to documentHash.take(128),
        "patientNote" to patientNote?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
        "reviewerUids" to reviewers,
        "status" to UploadStatus.PENDING_DOCTOR_VERIFICATION.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>

      val batch = db.batch()
      batch.set(docRef, payload)
      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to uid,
          "actorRole" to UserRole.PATIENT.name,
          "action" to "RX_UPLOAD_SUBMITTED",
          "targetId" to docRef.id,
          "details" to "Uploaded '$documentTitle' marked Pending Doctor Verification",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun lookupPatientByUid(patientUid: String): Result<PatientDirectoryEntry?> {
    val path = "patient_directory/$patientUid"
    return try {
      requireUserId()
      val cleanId = patientUid.trim()
      require(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid patient ID format" }
      val snap = db.collection("patient_directory").document(cleanId).get().await()
      val entry = if (snap.exists()) {
        snap.toObject(PatientDirectoryEntry::class.java, ServerTimestampBehavior.ESTIMATE)
      } else {
        null
      }
      Result.success(entry)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun issueVerifiedPrescription(
    doctorProfile: UserProfile,
    patientUid: String,
    patientName: String,
    diagnosis: String,
    notes: String?,
    refillLimit: Int,
    expiryDays: Int,
    items: List<PrescribedMedicineDraft>,
    approvingUploadId: String? = null,
    approvingConsultationId: String? = null,
  ): Result<String> {
    val doctorUid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    if (doctorProfile.parsedRole() != UserRole.DOCTOR || !doctorProfile.hasValidLegalCertificate()) {
      return Result.failure(SecurityException("Prescription required from a legally certified doctor"))
    }
    val rxRef = db.collection("prescriptions").document()
    return try {
      require(items.isNotEmpty()) { "At least one prescribed medicine item is required" }
      require(refillLimit in 1..12) { "Refill limit must be between 1 and 12" }
      require(expiryDays in 1..365) { "Expiry days must be between 1 and 365" }
      val cleanDiagnosis = diagnosis.trim().take(160)
      require(cleanDiagnosis.isNotEmpty()) { "Diagnosis is required" }

      val expiresAtMs = System.currentTimeMillis() + expiryDays.toLong() * 86_400_000L
      val signatureInput = "$doctorUid|${doctorProfile.licenseNumber}|${doctorProfile.certificateHash}|$patientUid|${rxRef.id}|$cleanDiagnosis|${items.joinToString { it.medicineName }}"
      val signatureHash = sha256Hex(signatureInput).take(32)

      val batch = db.batch()
      val rxPayload = mutableMapOf<String, Any?>(
        "patientUid" to patientUid.trim(),
        "patientName" to patientName.trim().take(80),
        "doctorUid" to doctorUid,
        "doctorName" to doctorProfile.displayName.trim().take(80),
        "doctorLicense" to doctorProfile.licenseNumber,
        "doctorSigned" to true,
        "signatureHash" to signatureHash,
        "diagnosis" to cleanDiagnosis,
        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
        "status" to PrescriptionStatus.ACTIVE.name,
        "refillLimit" to refillLimit,
        "refillsRemaining" to refillLimit,
        "dispensedCount" to 0,
        "expiresAtEpochMs" to expiresAtMs,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>
      batch.set(rxRef, rxPayload)

      for (draft in items) {
        val itemRef = db.collection("prescription_items").document()
        val itemPayload = mutableMapOf<String, Any?>(
          "prescriptionId" to rxRef.id,
          "patientUid" to patientUid.trim(),
          "doctorUid" to doctorUid,
          "medicineName" to draft.medicineName.trim().take(120),
          "dosage" to draft.dosage.trim().take(80),
          "frequency" to draft.frequency.trim().take(80),
          "durationDays" to draft.durationDays.coerceIn(1, 365),
          "instructions" to draft.instructions?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          "refillsAuthorized" to refillLimit,
          "dispensedCount" to 0,
          "status" to PrescriptionStatus.ACTIVE.name,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
        batch.set(itemRef, itemPayload)
      }

      if (!approvingUploadId.isNullOrBlank()) {
        val upRef = db.collection("prescription_uploads").document(approvingUploadId)
        batch.update(
          upRef,
          mapOf(
            "status" to UploadStatus.APPROVED.name,
            "verifiedDoctorUid" to doctorUid,
            "doctorNotes" to (notes?.trim()?.takeIf { it.isNotEmpty() }?.take(400) ?: "Approved & digitally signed by ${doctorProfile.displayName}"),
            "issuedPrescriptionId" to rxRef.id,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      if (!approvingConsultationId.isNullOrBlank()) {
        val consultRef = db.collection("consultation_requests").document(approvingConsultationId)
        batch.update(
          consultRef,
          mapOf(
            "status" to ConsultationStatus.PRESCRIBED.name,
            "reviewingDoctorUid" to doctorUid,
            "reviewingDoctorName" to doctorProfile.displayName.trim().take(80),
            "doctorNotes" to (notes?.trim()?.takeIf { it.isNotEmpty() }?.take(400) ?: "Clinically reviewed and prescribed by ${doctorProfile.displayName}"),
            "issuedPrescriptionId" to rxRef.id,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      val patDirRef = db.collection("patient_directory").document(patientUid.trim())
      val patDirSnap = patDirRef.get().await()
      if (patDirSnap.exists()) {
        batch.update(
          patDirRef,
          mapOf(
            "careTeamUids" to FieldValue.arrayUnion(doctorUid),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      val actionName = when {
        approvingUploadId != null -> "RX_UPLOAD_APPROVED"
        approvingConsultationId != null -> "CONSULTATION_PRESCRIBED"
        else -> "RX_CREATED"
      }

      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to doctorUid,
          "actorRole" to UserRole.DOCTOR.name,
          "action" to actionName,
          "targetId" to rxRef.id,
          "details" to "Digitally signed Rx for $patientName (${items.size} medicine(s), $refillLimit refills)",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.commit().await()
      Result.success(rxRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, rxRef.path)
      Result.failure(e)
    }
  }

  suspend fun declineConsultationRequest(
    requestId: String,
    doctorProfile: UserProfile,
    reason: String,
  ): Result<Unit> {
    val doctorUid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    if (doctorProfile.parsedRole() != UserRole.DOCTOR || !doctorProfile.hasValidLegalCertificate()) {
      return Result.failure(SecurityException("Verified doctor certificate required"))
    }
    val reqRef = db.collection("consultation_requests").document(requestId)
    return try {
      val batch = db.batch()
      batch.update(
        reqRef,
        mapOf(
          "status" to ConsultationStatus.DECLINED.name,
          "reviewingDoctorUid" to doctorUid,
          "reviewingDoctorName" to doctorProfile.displayName.trim().take(80),
          "doctorNotes" to reason.trim().ifEmpty { "Clinically declined — alternative evaluation advised" }.take(400),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to doctorUid,
          "actorRole" to UserRole.DOCTOR.name,
          "action" to "CONSULTATION_DECLINED",
          "targetId" to requestId,
          "details" to "Declined tablet inquiry: ${reason.take(200)}",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
      Result.failure(e)
    }
  }

  suspend fun rejectPrescriptionUpload(
    uploadId: String,
    reason: String,
  ): Result<Unit> {
    val doctorUid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val upRef = db.collection("prescription_uploads").document(uploadId)
    return try {
      val batch = db.batch()
      batch.update(
        upRef,
        mapOf(
          "status" to UploadStatus.REJECTED.name,
          "verifiedDoctorUid" to doctorUid,
          "doctorNotes" to reason.trim().ifEmpty { "Requires valid clinic signature" }.take(400),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to doctorUid,
          "actorRole" to UserRole.DOCTOR.name,
          "action" to "RX_UPLOAD_REJECTED",
          "targetId" to uploadId,
          "details" to "Rejected uploaded prescription: ${reason.take(200)}",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, upRef.path)
      Result.failure(e)
    }
  }

  suspend fun generateFaceUnlockedPass(
    patientName: String,
    prescription: Prescription,
    faceMatchScore: Double,
  ): Result<PharmacyPass> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val shortToken = UUID.randomUUID().toString().replace("-", "").take(8)
    val passId = "rxpass_$shortToken"
    val passRef = db.collection("pharmacy_passes").document(passId)
    return try {
      require(prescription.doctorSigned && prescription.parsedStatus() == PrescriptionStatus.ACTIVE) {
        "Prescription required from a verified doctor"
      }
      require(prescription.refillsRemaining > 0L) { "No remaining authorized refills on this prescription" }
      require(faceMatchScore >= FaceEmbeddingEngine.MATCH_THRESHOLD) {
        "Live face verification score below security threshold"
      }

      val passCode = passId.uppercase()
      val expiresAtMs = System.currentTimeMillis() + 15L * 60_000L
      val payload = mapOf(
        "passCode" to passCode,
        "patientUid" to uid,
        "patientName" to patientName.trim().take(80),
        "prescriptionId" to prescription.id,
        "faceMatchScore" to faceMatchScore.coerceIn(0.70, 1.0),
        "expiresAtEpochMs" to expiresAtMs,
        "status" to PassStatus.ACTIVE.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      val batch = db.batch()
      batch.set(passRef, payload)
      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to uid,
          "actorRole" to UserRole.PATIENT.name,
          "action" to "FACE_UNLOCK_PASS",
          "targetId" to passId,
          "details" to "Unlocked Pharmacy Pass $passCode for Rx ${prescription.id} (score ${(faceMatchScore * 100).toInt()}%)",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()

      Result.success(
        PharmacyPass(
          id = passId,
          passCode = passCode,
          patientUid = uid,
          patientName = patientName,
          prescriptionId = prescription.id,
          faceMatchScore = faceMatchScore,
          expiresAtEpochMs = expiresAtMs,
          status = PassStatus.ACTIVE.name,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, passRef.path)
      Result.failure(e)
    }
  }

  suspend fun verifyAndLoadPass(rawPassInput: String): Result<PharmacyVerificationBundle> {
    val path = "pharmacy_passes"
    return try {
      requireUserId()
      val passId = extractPassId(rawPassInput)
      require(passId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid pass code format" }

      val passSnap = db.collection("pharmacy_passes").document(passId).get().await()
      if (!passSnap.exists()) {
        return Result.failure(IllegalArgumentException("Pharmacy pass '$passId' not found"))
      }
      val pass = passSnap.toObject(PharmacyPass::class.java, ServerTimestampBehavior.ESTIMATE)
        ?: return Result.failure(IllegalStateException("Unable to decode pharmacy pass"))

      val rxSnap = db.collection("prescriptions").document(pass.prescriptionId).get().await()
      val rx = rxSnap.toObject(Prescription::class.java, ServerTimestampBehavior.ESTIMATE)
        ?: return Result.failure(IllegalStateException("Prescription required from a verified doctor"))

      val itemsSnap = db.collection("prescription_items")
        .whereEqualTo("patientUid", pass.patientUid)
        .get()
        .await()
      val items = itemsSnap.toObjects(PrescriptionItem::class.java, ServerTimestampBehavior.ESTIMATE)
        .filter { it.prescriptionId == rx.id }

      val embSnap = db.collection("face_embeddings").document(pass.patientUid).get().await()
      val emb = if (embSnap.exists()) {
        embSnap.toObject(FaceEmbedding::class.java, ServerTimestampBehavior.ESTIMATE)
      } else {
        null
      }

      Result.success(
        PharmacyVerificationBundle(
          pass = pass,
          prescription = rx,
          items = items,
          patientFaceEmbedding = emb,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun dispenseAuthorizedRefill(
    bundle: PharmacyVerificationBundle,
    pharmacistProfile: UserProfile,
    counterFaceScore: Double?,
  ): Result<Unit> {
    val pharmUid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    if (pharmacistProfile.parsedRole() != UserRole.PHARMACIST || !pharmacistProfile.hasValidLegalCertificate()) {
      return Result.failure(SecurityException("Only a legally certified Pharmacist can dispense prescriptions"))
    }
    val rx = bundle.prescription
    val pass = bundle.pass
    val rxPath = "prescriptions/${rx.id}"
    return try {
      require(rx.doctorSigned && rx.parsedStatus() == PrescriptionStatus.ACTIVE) {
        "Prescription required from a verified doctor"
      }
      require(rx.refillsRemaining > 0L) { "No authorized refills remaining on this prescription" }
      require(pass.parsedStatus() == PassStatus.ACTIVE) { "Pharmacy pass has already been redeemed or expired" }
      require(System.currentTimeMillis() <= pass.expiresAtEpochMs) { "Pharmacy pass has expired; ask patient to re-unlock" }
      require(System.currentTimeMillis() <= rx.expiresAtEpochMs) { "Prescription has expired" }

      val newRemaining = rx.refillsRemaining - 1L
      val newDispensed = rx.dispensedCount + 1L
      val newStatus = if (newRemaining == 0L) PrescriptionStatus.COMPLETED.name else PrescriptionStatus.ACTIVE.name

      val batch = db.batch()
      batch.update(
        db.collection("prescriptions").document(rx.id),
        mapOf(
          "refillsRemaining" to newRemaining,
          "dispensedCount" to newDispensed,
          "status" to newStatus,
          "lastDispensedByUid" to pharmUid,
          "lastDispensedAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      for (item in bundle.items) {
        batch.update(
          db.collection("prescription_items").document(item.id),
          mapOf(
            "dispensedCount" to (item.dispensedCount + 1L),
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }

      batch.update(
        db.collection("pharmacy_passes").document(pass.id),
        mapOf(
          "status" to PassStatus.REDEEMED.name,
          "redeemedByUid" to pharmUid,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      val faceNote = counterFaceScore?.let { " | Counter face match: ${(it * 100).toInt()}%" } ?: ""
      batch.set(
        db.collection("audit_logs").document(),
        mapOf(
          "actorUid" to pharmUid,
          "actorRole" to UserRole.PHARMACIST.name,
          "action" to "RX_DISPENSED",
          "targetId" to rx.id,
          "details" to "Dispensed refill #$newDispensed for ${rx.patientName} ($newRemaining refills left)$faceNote",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, rxPath)
      Result.failure(e)
    }
  }

  suspend fun logSecurityEvent(
    actorRole: UserRole,
    action: String,
    targetId: String,
    details: String,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Sign in required"))
    val logRef = db.collection("audit_logs").document()
    return try {
      logRef.set(
        mapOf(
          "actorUid" to uid,
          "actorRole" to actorRole.name,
          "action" to action.take(60),
          "targetId" to targetId.take(128),
          "details" to details.take(400),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, logRef.path)
      Result.failure(e)
    }
  }

  private fun extractPassId(input: String): String {
    val trimmed = input.trim()
    val rawId = if (trimmed.startsWith("COACHPHARM|")) {
      trimmed.split("|").getOrNull(1)?.trim().orEmpty()
    } else {
      trimmed
    }
    return if (rawId.startsWith("RXPASS_", ignoreCase = true)) {
      rawId.lowercase()
    } else {
      rawId
    }
  }

  private fun sha256Hex(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
