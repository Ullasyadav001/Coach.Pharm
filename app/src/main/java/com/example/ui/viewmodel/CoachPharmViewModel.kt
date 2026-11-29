package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AuditLog
import com.example.data.model.ConsultationRequest
import com.example.data.model.DoctorProfile
import com.example.data.model.FaceEmbedding
import com.example.data.model.PatientDirectoryEntry
import com.example.data.model.PharmacyPass
import com.example.data.model.PharmacyProfile
import com.example.data.model.PharmacyVerificationBundle
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionUpload
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.CoachPharmRepository
import com.example.data.repository.PrescribedMedicineDraft
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CoachPharmViewModel(
  private val repository: CoachPharmRepository,
  val currentUserId: String,
  val currentUserEmail: String,
  val currentUserDisplayName: String,
  val deviceTrustId: String,
) : ViewModel() {

  private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load $label"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val userProfileState: StateFlow<UiState<UserProfile?>> =
    repository.observeUserProfile(currentUserId).asUiState("profile")

  val faceEmbeddingState: StateFlow<UiState<FaceEmbedding?>> =
    repository.observeFaceEmbedding(currentUserId).asUiState("face_embedding")

  val verifiedDoctorsState: StateFlow<UiState<List<DoctorProfile>>> =
    repository.observeVerifiedDoctors(currentUserId).asUiState("doctors")

  val verifiedPharmaciesState: StateFlow<UiState<List<PharmacyProfile>>> =
    repository.observeVerifiedPharmacies(currentUserId).asUiState("pharmacies")

  val patientPrescriptionsState: StateFlow<UiState<List<Prescription>>> =
    repository.observePatientPrescriptions(currentUserId).asUiState("prescriptions")

  val patientItemsState: StateFlow<UiState<List<PrescriptionItem>>> =
    repository.observePatientItems(currentUserId).asUiState("prescription_items")

  val patientUploadsState: StateFlow<UiState<List<PrescriptionUpload>>> =
    repository.observePatientUploads(currentUserId).asUiState("uploads")

  val patientConsultationsState: StateFlow<UiState<List<ConsultationRequest>>> =
    repository.observePatientConsultations(currentUserId).asUiState("patient_consultations")

  val openConsultationsState: StateFlow<UiState<List<ConsultationRequest>>> =
    repository.observeOpenConsultations(currentUserId).asUiState("open_consultations")

  val patientPassesState: StateFlow<UiState<List<PharmacyPass>>> =
    repository.observePatientPasses(currentUserId).asUiState("pharmacy_passes")

  val doctorPrescriptionsState: StateFlow<UiState<List<Prescription>>> =
    repository.observeDoctorPrescriptions(currentUserId).asUiState("doctor_prescriptions")

  val doctorPendingUploadsState: StateFlow<UiState<List<PrescriptionUpload>>> =
    repository.observeNetworkPendingUploads(currentUserId).asUiState("doctor_uploads")

  val pharmacistDispensedState: StateFlow<UiState<List<Prescription>>> =
    repository.observePharmacistDispensedPrescriptions(currentUserId).asUiState("pharmacist_dispensed")

  val careTeamPatientsState: StateFlow<UiState<List<PatientDirectoryEntry>>> =
    repository.observeCareTeamPatients(currentUserId).asUiState("care_team_patients")

  val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
    repository.observeAuditLogs(currentUserId).asUiState("audit_logs")

  private val _faceVerifiedForSession = MutableStateFlow(false)
  val faceVerifiedForSession: StateFlow<Boolean> = _faceVerifiedForSession.asStateFlow()

  private val _lastFaceScore = MutableStateFlow<Double?>(null)
  val lastFaceScore: StateFlow<Double?> = _lastFaceScore.asStateFlow()

  private val _lastReauthenticatedMs = MutableStateFlow(0L)
  val lastReauthenticatedMs: StateFlow<Long> = _lastReauthenticatedMs.asStateFlow()

  private val _actionMessage = MutableStateFlow<String?>(null)
  val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

  private val _blockedErrorMessage = MutableStateFlow<String?>(null)
  val blockedErrorMessage: StateFlow<String?> = _blockedErrorMessage.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _lookedUpPatient = MutableStateFlow<PatientDirectoryEntry?>(null)
  val lookedUpPatient: StateFlow<PatientDirectoryEntry?> = _lookedUpPatient.asStateFlow()

  private val _pharmacyBundle = MutableStateFlow<PharmacyVerificationBundle?>(null)
  val pharmacyBundle: StateFlow<PharmacyVerificationBundle?> = _pharmacyBundle.asStateFlow()

  private val _counterFaceMatchScore = MutableStateFlow<Double?>(null)
  val counterFaceMatchScore: StateFlow<Double?> = _counterFaceMatchScore.asStateFlow()

  fun hasRecentReauth(): Boolean =
    System.currentTimeMillis() - _lastReauthenticatedMs.value <= REAUTH_WINDOW_MS

  fun markReauthenticated(role: UserRole) {
    _lastReauthenticatedMs.value = System.currentTimeMillis()
    viewModelScope.launch {
      repository.logSecurityEvent(
        actorRole = role,
        action = "CREDENTIAL_REAUTH",
        targetId = currentUserId,
        details = "Google Credential Manager re-authentication verified on $deviceTrustId",
      )
    }
  }

  fun markFaceSessionVerified(score: Double, role: UserRole) {
    _faceVerifiedForSession.value = true
    _lastFaceScore.value = score
    _actionMessage.value = "Face ID verified (${(score * 100).toInt()}% match)"
    viewModelScope.launch {
      repository.logSecurityEvent(
        actorRole = role,
        action = "FACE_LOGIN_CHECKIN",
        targetId = currentUserId,
        details = "Face recognition session check-in verified (${(score * 100).toInt()}% match)",
      )
    }
  }

  fun clearMessages() {
    _actionMessage.value = null
    _blockedErrorMessage.value = null
  }

  fun saveUserProfile(
    displayName: String,
    role: UserRole,
    licenseNumber: String?,
    clinicName: String?,
    specialty: String = "Telemedicine & Primary Care",
    certificateAuthority: String? = null,
    certificateFileName: String? = null,
    certificateHash: String? = null,
    certificateExpiryMs: Long? = null,
    legalAttestationAccepted: Boolean = false,
    isExistingUser: Boolean,
    faceEnrolled: Boolean,
    faceConsentGranted: Boolean,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.upsertUserProfile(
        displayName = displayName,
        email = currentUserEmail.ifBlank { "$currentUserId@coachpharm.app" },
        role = role,
        licenseNumber = licenseNumber,
        clinicName = clinicName,
        specialty = specialty,
        certificateAuthority = certificateAuthority,
        certificateFileName = certificateFileName,
        certificateHash = certificateHash,
        certificateExpiryMs = certificateExpiryMs,
        legalAttestationAccepted = legalAttestationAccepted,
        deviceTrustId = deviceTrustId,
        isExistingUser = isExistingUser,
        faceEnrolled = faceEnrolled,
        faceConsentGranted = faceConsentGranted,
      )
      _isBusy.value = false
      result.onSuccess {
        _actionMessage.value = "${role.label} profile & credentials verified"
        onSuccess()
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Unable to save profile"
      }
    }
  }

  fun saveFaceEnrollment(
    embeddingVector: List<Double>,
    anglesCaptured: List<String>,
    consentGranted: Boolean,
    role: UserRole,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.saveFaceEmbedding(
        embeddingVector = embeddingVector,
        anglesCaptured = anglesCaptured,
        consentGranted = consentGranted,
        deviceTrustId = deviceTrustId,
        actorRole = role,
      )
      _isBusy.value = false
      result.onSuccess {
        _faceVerifiedForSession.value = true
        _lastFaceScore.value = 1.0
        _actionMessage.value = "Face vector enrolled (${anglesCaptured.size} angles, no raw image stored)"
        onSuccess()
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Face enrollment failed"
      }
    }
  }

  fun triggerBlockedSelfAddCheck(medicineName: String, role: UserRole) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.attemptPatientSelfAddMedicine(medicineName.ifBlank { "Unverified Medication" }, role)
      _isBusy.value = false
      result.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Prescription required from a verified doctor"
      }
    }
  }

  fun submitTabletSuggestionConsultation(
    patientName: String,
    symptoms: String,
    suggestedTablet: String,
    suggestedDosage: String?,
    patientNotes: String?,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.submitConsultationRequest(
        patientName = patientName,
        symptoms = symptoms,
        suggestedTablet = suggestedTablet,
        suggestedDosage = suggestedDosage,
        patientNotes = patientNotes,
      )
      _isBusy.value = false
      result.onSuccess { reqId ->
        _actionMessage.value = "Tablet suggestion sent to doctor network ($reqId). Awaiting verified doctor review."
        onSuccess()
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Unable to submit consultation request"
      }
    }
  }

  fun submitExternalPrescriptionUpload(
    patientName: String,
    documentTitle: String,
    documentMimeType: String,
    documentHash: String,
    patientNote: String?,
    reviewerDoctorUids: List<String>,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.submitPrescriptionUpload(
        patientName = patientName,
        documentTitle = documentTitle,
        documentMimeType = documentMimeType,
        documentHash = documentHash,
        patientNote = patientNote,
        reviewerDoctorUids = reviewerDoctorUids,
      )
      _isBusy.value = false
      result.onSuccess { uploadId ->
        _actionMessage.value = "Upload $uploadId submitted: Pending Doctor Verification"
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Upload failed"
      }
    }
  }

  fun unlockPharmacyPass(
    patientName: String,
    prescription: Prescription,
    faceMatchScore: Double,
    onPassCreated: (PharmacyPass) -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.generateFaceUnlockedPass(patientName, prescription, faceMatchScore)
      _isBusy.value = false
      result.onSuccess { pass ->
        _faceVerifiedForSession.value = true
        _lastFaceScore.value = faceMatchScore
        _actionMessage.value = "Pharmacy Pass ${pass.passCode} unlocked for 15 minutes"
        onPassCreated(pass)
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Unable to unlock pharmacy pass"
      }
    }
  }

  fun lookupPatient(patientUid: String) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.lookupPatientByUid(patientUid)
      _isBusy.value = false
      result.onSuccess { entry ->
        _lookedUpPatient.value = entry
        if (entry == null) {
          _blockedErrorMessage.value = "No patient found for ID '$patientUid'"
        }
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Patient lookup failed"
      }
    }
  }

  fun issueDoctorPrescription(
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
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.issueVerifiedPrescription(
        doctorProfile = doctorProfile,
        patientUid = patientUid,
        patientName = patientName,
        diagnosis = diagnosis,
        notes = notes,
        refillLimit = refillLimit,
        expiryDays = expiryDays,
        items = items,
        approvingUploadId = approvingUploadId,
        approvingConsultationId = approvingConsultationId,
      )
      _isBusy.value = false
      result.onSuccess { rxId ->
        _actionMessage.value = "Prescription $rxId digitally signed & issued"
        onSuccess()
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Failed to issue prescription"
      }
    }
  }

  fun declineConsultation(
    requestId: String,
    doctorProfile: UserProfile,
    reason: String,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.declineConsultationRequest(requestId, doctorProfile, reason)
      _isBusy.value = false
      result.onSuccess {
        _actionMessage.value = "Consultation request declined with clinical note"
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Unable to decline consultation"
      }
    }
  }

  fun rejectUpload(uploadId: String, reason: String) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.rejectPrescriptionUpload(uploadId, reason)
      _isBusy.value = false
      result.onSuccess {
        _actionMessage.value = "Upload marked Rejected"
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Unable to reject upload"
      }
    }
  }

  fun verifyPharmacyPass(rawPassInput: String) {
    viewModelScope.launch {
      _isBusy.value = true
      _counterFaceMatchScore.value = null
      val result = repository.verifyAndLoadPass(rawPassInput)
      _isBusy.value = false
      result.onSuccess { bundle ->
        _pharmacyBundle.value = bundle
        _actionMessage.value = "Loaded Pass ${bundle.pass.passCode} for ${bundle.prescription.patientName}"
      }.onFailure { err ->
        _pharmacyBundle.value = null
        _blockedErrorMessage.value = err.message ?: "Pass verification failed"
      }
    }
  }

  fun recordCounterFaceMatch(score: Double) {
    _counterFaceMatchScore.value = score
    _actionMessage.value = "Counter Face ID confirmed (${(score * 100).toInt()}% match)"
  }

  fun dispenseRefill(pharmacistProfile: UserProfile) {
    val bundle = _pharmacyBundle.value ?: return
    viewModelScope.launch {
      _isBusy.value = true
      val result = repository.dispenseAuthorizedRefill(
        bundle = bundle,
        pharmacistProfile = pharmacistProfile,
        counterFaceScore = _counterFaceMatchScore.value,
      )
      _isBusy.value = false
      result.onSuccess {
        _actionMessage.value = "Authorized refill dispensed for ${bundle.prescription.patientName}"
        verifyPharmacyPass(bundle.pass.id)
      }.onFailure { err ->
        _blockedErrorMessage.value = err.message ?: "Dispense blocked"
      }
    }
  }

  private companion object {
    const val TAG = "CoachPharmVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
    const val REAUTH_WINDOW_MS = 5 * 60_000L
  }
}
