package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
  PATIENT("Patient"),
  DOCTOR("Doctor"),
  PHARMACIST("Pharmacist");

  companion object {
    fun safeValueOf(raw: String?): UserRole =
      entries.firstOrNull { it.name == raw } ?: PATIENT
  }
}

enum class PrescriptionStatus(val label: String) {
  ACTIVE("Active"),
  COMPLETED("Completed"),
  REVOKED("Revoked"),
  EXPIRED("Expired");

  companion object {
    fun safeValueOf(raw: String?): PrescriptionStatus =
      entries.firstOrNull { it.name == raw } ?: ACTIVE
  }
}

enum class UploadStatus(val label: String) {
  PENDING_DOCTOR_VERIFICATION("Pending Doctor Verification"),
  APPROVED("Verified & Issued"),
  REJECTED("Rejected");

  companion object {
    fun safeValueOf(raw: String?): UploadStatus =
      entries.firstOrNull { it.name == raw } ?: PENDING_DOCTOR_VERIFICATION
  }
}

enum class ConsultationStatus(val label: String) {
  OPEN_FOR_DOCTOR_REVIEW("Awaiting Doctor Review"),
  PRESCRIBED("Prescribed by Doctor"),
  DECLINED("Declined");

  companion object {
    fun safeValueOf(raw: String?): ConsultationStatus =
      entries.firstOrNull { it.name == raw } ?: OPEN_FOR_DOCTOR_REVIEW
  }
}

enum class PassStatus(val label: String) {
  ACTIVE("Active Pass"),
  REDEEMED("Dispensed"),
  EXPIRED("Expired");

  companion object {
    fun safeValueOf(raw: String?): PassStatus =
      entries.firstOrNull { it.name == raw } ?: ACTIVE
  }
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val role: String = UserRole.PATIENT.name,
  val licenseNumber: String? = null,
  val clinicName: String? = null,
  val certificateAuthority: String? = null,
  val certificateFileName: String? = null,
  val certificateHash: String? = null,
  val certificateExpiryMs: Long? = null,
  val legalAttestationAccepted: Boolean = false,
  val faceEnrolled: Boolean = false,
  val faceConsentGranted: Boolean = false,
  val deviceTrustId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedRole(): UserRole = UserRole.safeValueOf(role)

  fun hasValidLegalCertificate(): Boolean {
    val roleEnum = parsedRole()
    val licenseValid = when (roleEnum) {
      UserRole.DOCTOR -> licenseNumber?.matches(Regex("^MD-[0-9]{4,8}$")) == true
      UserRole.PHARMACIST -> licenseNumber?.matches(Regex("^RX-[0-9]{4,8}$")) == true
      UserRole.PATIENT -> false
    }
    return licenseValid &&
      !certificateAuthority.isNullOrBlank() &&
      !certificateFileName.isNullOrBlank() &&
      !certificateHash.isNullOrBlank() &&
      (certificateExpiryMs ?: 0L) > 0L &&
      legalAttestationAccepted
  }
}

@Keep
@IgnoreExtraProperties
data class PatientDirectoryEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val role: String = UserRole.PATIENT.name,
  val faceEnrolled: Boolean = false,
  val careTeamUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DoctorProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val specialty: String = "",
  val licenseNumber: String = "",
  val clinicName: String = "",
  val certificateAuthority: String = "",
  val certificateFileName: String = "",
  val certificateHash: String = "",
  val certificateExpiryMs: Long = 0L,
  val legalAttestationAccepted: Boolean = false,
  val verified: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PharmacyProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val pharmacistName: String = "",
  val pharmacyName: String = "",
  val licenseNumber: String = "",
  val certificateAuthority: String = "",
  val certificateFileName: String = "",
  val certificateHash: String = "",
  val certificateExpiryMs: Long = 0L,
  val legalAttestationAccepted: Boolean = false,
  val verified: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ConsultationRequest(
  @DocumentId val id: String = "",
  val patientUid: String = "",
  val patientName: String = "",
  val symptoms: String = "",
  val suggestedTablet: String = "",
  val suggestedDosage: String? = null,
  val patientNotes: String? = null,
  val status: String = ConsultationStatus.OPEN_FOR_DOCTOR_REVIEW.name,
  val reviewingDoctorUid: String? = null,
  val reviewingDoctorName: String? = null,
  val doctorNotes: String? = null,
  val issuedPrescriptionId: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): ConsultationStatus = ConsultationStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class FaceEmbedding(
  @DocumentId val id: String = "",
  val userId: String = "",
  val embeddingVector: List<Double> = emptyList(),
  val anglesCaptured: List<String> = emptyList(),
  val consentGranted: Boolean = false,
  val modelVersion: String = "mlkit-geom-v1",
  val deviceTrustId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Prescription(
  @DocumentId val id: String = "",
  val patientUid: String = "",
  val patientName: String = "",
  val doctorUid: String = "",
  val doctorName: String = "",
  val doctorLicense: String = "",
  val doctorSigned: Boolean = false,
  val signatureHash: String = "",
  val diagnosis: String = "",
  val notes: String? = null,
  val status: String = PrescriptionStatus.ACTIVE.name,
  val refillLimit: Long = 1L,
  val refillsRemaining: Long = 1L,
  val dispensedCount: Long = 0L,
  val expiresAtEpochMs: Long = 0L,
  val lastDispensedByUid: String? = null,
  val lastDispensedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): PrescriptionStatus = PrescriptionStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class PrescriptionItem(
  @DocumentId val id: String = "",
  val prescriptionId: String = "",
  val patientUid: String = "",
  val doctorUid: String = "",
  val medicineName: String = "",
  val dosage: String = "",
  val frequency: String = "",
  val durationDays: Long = 1L,
  val instructions: String? = null,
  val refillsAuthorized: Long = 1L,
  val dispensedCount: Long = 0L,
  val status: String = PrescriptionStatus.ACTIVE.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): PrescriptionStatus = PrescriptionStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class PrescriptionUpload(
  @DocumentId val id: String = "",
  val patientUid: String = "",
  val patientName: String = "",
  val documentTitle: String = "",
  val documentMimeType: String = "",
  val documentHash: String = "",
  val patientNote: String? = null,
  val reviewerUids: List<String> = emptyList(),
  val status: String = UploadStatus.PENDING_DOCTOR_VERIFICATION.name,
  val verifiedDoctorUid: String? = null,
  val doctorNotes: String? = null,
  val issuedPrescriptionId: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): UploadStatus = UploadStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class PharmacyPass(
  @DocumentId val id: String = "",
  val passCode: String = "",
  val patientUid: String = "",
  val patientName: String = "",
  val prescriptionId: String = "",
  val faceMatchScore: Double = 0.0,
  val expiresAtEpochMs: Long = 0L,
  val status: String = PassStatus.ACTIVE.name,
  val redeemedByUid: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun parsedStatus(): PassStatus = PassStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
  @DocumentId val id: String = "",
  val actorUid: String = "",
  val actorRole: String = UserRole.PATIENT.name,
  val action: String = "",
  val targetId: String = "",
  val details: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class PharmacyVerificationBundle(
  val pass: PharmacyPass,
  val prescription: Prescription,
  val items: List<PrescriptionItem>,
  val patientFaceEmbedding: FaceEmbedding?,
)
