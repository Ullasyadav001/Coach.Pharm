package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.biometric.FaceEmbeddingEngine
import com.example.data.model.ConsultationRequest
import com.example.data.model.ConsultationStatus
import com.example.data.model.DoctorProfile
import com.example.data.model.FaceEmbedding
import com.example.data.model.PassStatus
import com.example.data.model.PharmacyPass
import com.example.data.model.PharmacyProfile
import com.example.data.model.Prescription
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionStatus
import com.example.data.model.PrescriptionUpload
import com.example.data.model.UiState
import com.example.data.model.UploadStatus
import com.example.data.model.UserProfile
import com.example.ui.components.ClinicalBannerAlert
import com.example.ui.components.FaceScannerModal
import com.example.ui.components.QrCodeMatrixCanvas
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.inspectPickedFile
import com.example.ui.theme.BlockedCrimson
import com.example.ui.theme.BlockedCrimsonContainer
import com.example.ui.theme.DoctorCobalt
import com.example.ui.theme.DoctorCobaltContainer
import com.example.ui.theme.OnBlockedCrimsonContainer
import com.example.ui.theme.OnDoctorCobaltContainer
import com.example.ui.theme.OnPendingAmberContainer
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer
import com.example.ui.viewmodel.CoachPharmViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PatientDashboardScreen(
  viewModel: CoachPharmViewModel,
  profile: UserProfile,
  faceEmbedding: FaceEmbedding?,
  prescriptionsState: UiState<List<Prescription>>,
  itemsState: UiState<List<PrescriptionItem>>,
  uploadsState: UiState<List<PrescriptionUpload>>,
  consultationsState: UiState<List<ConsultationRequest>>,
  passesState: UiState<List<PharmacyPass>>,
  doctors: List<DoctorProfile>,
  pharmacies: List<PharmacyProfile>,
  faceVerifiedForSession: Boolean,
  errorMessage: String?,
  successMessage: String?,
  isBusy: Boolean,
  onClearMessages: () -> Unit,
) {
  val context = LocalContext.current
  var showFaceCheckInModal by remember { mutableStateOf(false) }
  var showFaceEnrollModal by remember { mutableStateOf(false) }
  var pendingPassPrescription by remember { mutableStateOf<Prescription?>(null) }
  var showSelfAddDialog by remember { mutableStateOf(false) }
  var selfAddMedInput by remember { mutableStateOf("") }

  var showConsultDialog by remember { mutableStateOf(false) }
  var consultSymptoms by remember { mutableStateOf("") }
  var consultTablet by remember { mutableStateOf("") }
  var consultDosage by remember { mutableStateOf("") }
  var consultNotes by remember { mutableStateOf("") }

  var networkTabIndex by remember { mutableIntStateOf(0) }

  var showUploadDialog by remember { mutableStateOf(false) }
  var pendingUploadTitle by remember { mutableStateOf("") }
  var pendingUploadMime by remember { mutableStateOf("image/jpeg") }
  var pendingUploadHash by remember { mutableStateOf("") }
  var pendingUploadNote by remember { mutableStateOf("") }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    uri?.let { selectedUri ->
      val (name, hash) = inspectPickedFile(context, selectedUri, "Rx_Photo.jpg")
      pendingUploadTitle = name
      pendingUploadMime = context.contentResolver.getType(selectedUri) ?: "image/jpeg"
      pendingUploadHash = hash
      showUploadDialog = true
    }
  }

  val pdfPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri?.let { selectedUri ->
      val (name, hash) = inspectPickedFile(context, selectedUri, "External_Rx.pdf")
      pendingUploadTitle = name
      pendingUploadMime = context.contentResolver.getType(selectedUri) ?: "application/pdf"
      pendingUploadHash = hash
      showUploadDialog = true
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Welcome, ${profile.displayName}",
              style = MaterialTheme.typography.headlineMedium,
            )
            Text(
              text = "Patient ID: ${profile.userId.take(10)}… • Isolated Patient Portal",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          RoleBadge(role = profile.parsedRole())
        }
      }

      item {
        ClinicalBannerAlert(
          errorMessage = errorMessage,
          successMessage = successMessage,
          onDismiss = onClearMessages,
        )
      }

      // Face Recognition Quick Check-In Card
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = if (faceVerifiedForSession) VerifiedEmeraldContainer else MaterialTheme.colorScheme.primaryContainer,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = if (faceVerifiedForSession) Icons.Default.VerifiedUser else Icons.Default.Face,
              contentDescription = null,
              tint = if (faceVerifiedForSession) VerifiedEmerald else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = when {
                  faceEmbedding == null -> "Face ID Not Enrolled"
                  faceVerifiedForSession -> "Face Recognition Session Unlocked"
                  else -> "Fast Face Check-In Ready"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (faceVerifiedForSession) OnVerifiedEmeraldContainer else MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = when {
                  faceEmbedding == null -> "Enroll 3 angles to unlock Pharmacy QR passes with your face."
                  faceVerifiedForSession -> "Daily check-in complete. Prescriptions & pass unlocking active."
                  else -> "Scan your face to verify daily check-in before picking up medications."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (faceVerifiedForSession) OnVerifiedEmeraldContainer else MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            if (faceEmbedding == null) {
              Button(
                onClick = { showFaceEnrollModal = true },
                modifier = Modifier.testTag("enroll_face_btn"),
              ) {
                Text("Enroll")
              }
            } else if (!faceVerifiedForSession) {
              Button(
                onClick = { showFaceCheckInModal = true },
                modifier = Modifier.testTag("face_checkin_btn"),
              ) {
                Text("Check In")
              }
            }
          }
        }
      }

      // Ask Network Doctors / Suggest Tablet + External Upload Safeguard Card
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                text = "Doctor-Prescription-Only Safeguard",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Text(
              text = "Patients cannot manually add medications. Send a tablet suggestion or symptoms to our verified doctor network for clinical review, or upload an external Rx.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = { showConsultDialog = true },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("open_tablet_suggestion_btn"),
            ) {
              Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Ask Doctors / Suggest Tablet")
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("upload_rx_photo_btn"),
              ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Upload Photo")
              }
              OutlinedButton(
                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf", "image/*")) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("upload_rx_pdf_btn"),
              ) {
                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Upload PDF")
              }
            }
            OutlinedButton(
              onClick = { showSelfAddDialog = true },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = BlockedCrimson),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("test_self_add_block_btn"),
            ) {
              Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Attempt Manual Medicine Entry (Blocked)")
            }
          }
        }
      }

      // Active Pharmacy Passes Section
      val activePasses = (passesState as? UiState.Success)?.data
        ?.filter { it.parsedStatus() == PassStatus.ACTIVE && it.expiresAtEpochMs > System.currentTimeMillis() }
        .orEmpty()

      if (activePasses.isNotEmpty()) {
        item {
          Text(
            text = "Face-Unlocked Pharmacy Pickup Passes",
            style = MaterialTheme.typography.titleLarge,
          )
        }
        items(activePasses, key = { it.id }) { pass ->
          PharmacyPassCard(pass = pass)
        }
      }

      // Active Doctor-Prescribed Medicines
      item {
        Text(
          text = "Active Prescribed Medications (Read-Only)",
          style = MaterialTheme.typography.titleLarge,
        )
      }

      when (prescriptionsState) {
        is UiState.Loading -> {
          item {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
        }
        is UiState.Error -> {
          item {
            Text(
              text = prescriptionsState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          val prescriptions = prescriptionsState.data
          val allItems = (itemsState as? UiState.Success)?.data.orEmpty()

          if (prescriptions.isEmpty()) {
            item {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(20.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_empty_rx),
                    contentDescription = stringResource(R.string.empty_rx_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(150.dp)
                      .clip(MaterialTheme.shapes.medium),
                  )
                  Text("No Doctor-Signed Prescriptions Yet", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "Only legally certified doctors can issue active medications. Submit a tablet inquiry or upload an external Rx above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(prescriptions, key = { it.id }) { rx ->
              val rxItems = allItems.filter { it.prescriptionId == rx.id }
              PrescriptionReadOnlyCard(
                prescription = rx,
                items = rxItems,
                hasFaceEnrolled = faceEmbedding != null,
                isBusy = isBusy,
                onUnlockPassClick = {
                  if (faceEmbedding == null) {
                    showFaceEnrollModal = true
                  } else {
                    pendingPassPrescription = rx
                  }
                },
              )
            }
          }
        }
      }

      // Patient's Tablet Suggestion & Doctor Consultation Requests
      val consultations = (consultationsState as? UiState.Success)?.data.orEmpty()
      if (consultations.isNotEmpty()) {
        item {
          Text(
            text = "My Doctor Consultations & Tablet Inquiries",
            style = MaterialTheme.typography.titleLarge,
          )
        }
        items(consultations, key = { it.id }) { req ->
          ConsultationStatusCard(request = req)
        }
      }

      // Pending External Prescription Uploads
      val uploads = (uploadsState as? UiState.Success)?.data.orEmpty()
      if (uploads.isNotEmpty()) {
        item {
          Text(
            text = "Uploaded Prescriptions",
            style = MaterialTheme.typography.titleLarge,
          )
        }
        items(uploads, key = { it.id }) { upload ->
          UploadStatusCard(upload = upload)
        }
      }

      // Verified Care Network Directory (Doctors & Pharmacies with Legal Certificates)
      item {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth().testTag("verified_care_network_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Legally Verified Care Network", style = MaterialTheme.typography.titleLarge)
            Text(
              text = "Connect with licensed doctors and pharmacies backed by verified council certificates.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = networkTabIndex == 0,
                onClick = { networkTabIndex = 0 },
                label = { Text("Doctors (${doctors.size})") },
                leadingIcon = { Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("network_doctors_tab"),
              )
              FilterChip(
                selected = networkTabIndex == 1,
                onClick = { networkTabIndex = 1 },
                label = { Text("Pharmacies (${pharmacies.size})") },
                leadingIcon = { Icon(Icons.Default.LocalPharmacy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("network_pharmacies_tab"),
              )
            }

            if (networkTabIndex == 0) {
              if (doctors.isEmpty()) {
                Text(
                  text = "No certified doctors registered in the directory yet.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                doctors.forEach { doc ->
                  VerifiedDoctorRow(doctor = doc)
                }
              }
            } else {
              if (pharmacies.isEmpty()) {
                Text(
                  text = "No certified pharmacies registered in the directory yet.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                pharmacies.forEach { pharm ->
                  VerifiedPharmacyRow(pharmacy = pharm)
                }
              }
            }
          }
        }
      }
    }
  }

  // Ask Doctors / Suggest Tablet Dialog -> strictly creates OPEN_FOR_DOCTOR_REVIEW request
  if (showConsultDialog) {
    AlertDialog(
      onDismissRequest = { showConsultDialog = false },
      icon = { Icon(Icons.Default.MedicalServices, contentDescription = null, tint = DoctorCobalt) },
      title = { Text("Request Doctor Evaluation") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Verified doctors across the Coach Pharm network can review your symptoms and tablet inquiry, then decide whether to sign a legal prescription.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = consultSymptoms,
            onValueChange = { consultSymptoms = it },
            label = { Text("Symptoms / Reason") },
            placeholder = { Text("e.g. Fever & sore throat for 3 days") },
            modifier = Modifier.fillMaxWidth().testTag("consult_symptoms_input"),
          )
          OutlinedTextField(
            value = consultTablet,
            onValueChange = { consultTablet = it },
            label = { Text("Suggested Tablet / Medication Inquiry") },
            placeholder = { Text("e.g. Paracetamol or Amoxicillin") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("consult_tablet_input"),
          )
          OutlinedTextField(
            value = consultDosage,
            onValueChange = { consultDosage = it },
            label = { Text("Strength / Dosage Inquiry (optional)") },
            placeholder = { Text("e.g. 500mg") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = consultNotes,
            onValueChange = { consultNotes = it },
            label = { Text("Allergies / Notes for Doctor (optional)") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.submitTabletSuggestionConsultation(
              patientName = profile.displayName,
              symptoms = consultSymptoms,
              suggestedTablet = consultTablet,
              suggestedDosage = consultDosage,
              patientNotes = consultNotes,
              onSuccess = {
                showConsultDialog = false
                consultSymptoms = ""
                consultTablet = ""
                consultDosage = ""
                consultNotes = ""
              },
            )
          },
          enabled = !isBusy && consultSymptoms.trim().length >= 2 && consultTablet.isNotBlank(),
          modifier = Modifier.testTag("submit_consult_request_btn"),
        ) {
          Text("Send to Doctors")
        }
      },
      dismissButton = {
        TextButton(onClick = { showConsultDialog = false }) { Text("Cancel") }
      },
    )
  }

  // Self-Add Block Dialog -> calls repository.attemptPatientSelfAddMedicine & shows error
  if (showSelfAddDialog) {
    AlertDialog(
      onDismissRequest = { showSelfAddDialog = false },
      icon = { Icon(Icons.Default.Block, contentDescription = null, tint = BlockedCrimson) },
      title = { Text("Manual Medication Entry") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Attempting to add a medicine without a doctor's signature is blocked by Coach Pharm RBAC & Firestore Security Rules.",
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedTextField(
            value = selfAddMedInput,
            onValueChange = { selfAddMedInput = it },
            label = { Text("Medicine Name") },
            placeholder = { Text("e.g. Amoxicillin 500mg") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("self_add_medicine_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showSelfAddDialog = false
            viewModel.triggerBlockedSelfAddCheck(selfAddMedInput, profile.parsedRole())
            selfAddMedInput = ""
          },
          colors = ButtonDefaults.buttonColors(containerColor = BlockedCrimson),
          modifier = Modifier.testTag("confirm_self_add_attempt"),
        ) {
          Text("Try Add Medicine")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSelfAddDialog = false }) { Text("Cancel") }
      },
    )
  }

  // Confirm Uploaded External Rx Metadata -> strictly PENDING_DOCTOR_VERIFICATION
  if (showUploadDialog) {
    AlertDialog(
      onDismissRequest = { showUploadDialog = false },
      icon = { Icon(Icons.Default.Schedule, contentDescription = null, tint = PendingAmber) },
      title = { Text("Submit for Doctor Verification") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "File: $pendingUploadTitle ($pendingUploadMime)\nStatus on upload: Pending Doctor Verification. Medicines remain locked until a verified doctor signs them.",
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedTextField(
            value = pendingUploadNote,
            onValueChange = { pendingUploadNote = it },
            label = { Text("Note for Doctor (optional)") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showUploadDialog = false
            val reviewerIds = doctors.map { it.userId }.ifEmpty { listOf(profile.userId) }
            viewModel.submitExternalPrescriptionUpload(
              patientName = profile.displayName,
              documentTitle = pendingUploadTitle,
              documentMimeType = pendingUploadMime,
              documentHash = pendingUploadHash,
              patientNote = pendingUploadNote,
              reviewerDoctorUids = reviewerIds,
            )
            pendingUploadNote = ""
          },
          modifier = Modifier.testTag("confirm_upload_rx_btn"),
        ) {
          Text("Submit Pending Rx")
        }
      },
      dismissButton = {
        TextButton(onClick = { showUploadDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showFaceEnrollModal) {
    FaceScannerModal(
      isEnrollment = true,
      onDismiss = { showFaceEnrollModal = false },
      onEnrolled = { vector, angles, consent ->
        showFaceEnrollModal = false
        viewModel.saveFaceEnrollment(vector, angles, consent, profile.parsedRole())
      },
    )
  }

  if (showFaceCheckInModal && faceEmbedding != null) {
    FaceScannerModal(
      isEnrollment = false,
      targetEmbedding = faceEmbedding.embeddingVector,
      onDismiss = { showFaceCheckInModal = false },
      onVerified = { score ->
        showFaceCheckInModal = false
        viewModel.markFaceSessionVerified(score, profile.parsedRole())
      },
    )
  }

  val targetRxForPass = pendingPassPrescription
  if (targetRxForPass != null && faceEmbedding != null) {
    FaceScannerModal(
      isEnrollment = false,
      targetEmbedding = faceEmbedding.embeddingVector,
      onDismiss = { pendingPassPrescription = null },
      onVerified = { score ->
        pendingPassPrescription = null
        viewModel.unlockPharmacyPass(profile.displayName, targetRxForPass, score)
      },
    )
  }
}

@Composable
private fun ConsultationStatusCard(request: ConsultationRequest) {
  val status = request.parsedStatus()
  val (bg, fg, icon) = when (status) {
    ConsultationStatus.OPEN_FOR_DOCTOR_REVIEW -> Triple(PendingAmberContainer, OnPendingAmberContainer, Icons.Default.Schedule)
    ConsultationStatus.PRESCRIBED -> Triple(VerifiedEmeraldContainer, OnVerifiedEmeraldContainer, Icons.Default.CheckCircle)
    ConsultationStatus.DECLINED -> Triple(BlockedCrimsonContainer, OnBlockedCrimsonContainer, Icons.Default.Block)
  }
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Inquiry: ${request.suggestedTablet}" + (request.suggestedDosage?.let { " ($it)" } ?: ""),
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
        )
        StatusPill(text = status.label, containerColor = bg, contentColor = fg, icon = icon)
      }
      Text(
        text = "Symptoms: ${request.symptoms}",
        style = MaterialTheme.typography.bodyMedium,
      )
      request.reviewingDoctorName?.let { doc ->
        Text(
          text = "Reviewed by $doc" + (request.issuedPrescriptionId?.let { " • Rx $it" } ?: ""),
          style = MaterialTheme.typography.labelMedium,
          color = DoctorCobalt,
        )
      }
      request.doctorNotes?.let { note ->
        Text(
          text = "Doctor response: $note",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun VerifiedDoctorRow(doctor: DoctorProfile) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(doctor.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        StatusPill(
          text = doctor.licenseNumber,
          containerColor = DoctorCobaltContainer,
          contentColor = OnDoctorCobaltContainer,
          icon = Icons.Default.VerifiedUser,
        )
      }
      Text(
        text = "${doctor.specialty} • ${doctor.clinicName}",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        text = "Council: ${doctor.certificateAuthority} • Cert SHA-256: ${doctor.certificateHash.take(12)}…",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun VerifiedPharmacyRow(pharmacy: PharmacyProfile) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(pharmacy.pharmacyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        StatusPill(
          text = pharmacy.licenseNumber,
          containerColor = VerifiedEmeraldContainer,
          contentColor = OnVerifiedEmeraldContainer,
          icon = Icons.Default.VerifiedUser,
        )
      }
      Text(
        text = "Lead Pharmacist: ${pharmacy.pharmacistName}",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        text = "Board: ${pharmacy.certificateAuthority} • Cert SHA-256: ${pharmacy.certificateHash.take(12)}…",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun PrescriptionReadOnlyCard(
  prescription: Prescription,
  items: List<PrescriptionItem>,
  hasFaceEnrolled: Boolean,
  isBusy: Boolean,
  onUnlockPassClick: () -> Unit,
) {
  val status = prescription.parsedStatus()
  val expiryDate = remember(prescription.expiresAtEpochMs) {
    SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(prescription.expiresAtEpochMs))
  }
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("rx_card_${prescription.id}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(prescription.diagnosis, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Signed by ${prescription.doctorName} (${prescription.doctorLicense})",
            style = MaterialTheme.typography.bodyMedium,
            color = DoctorCobalt,
          )
        }
        StatusPill(
          text = status.label.uppercase(),
          containerColor = if (status == PrescriptionStatus.ACTIVE) VerifiedEmeraldContainer else MaterialTheme.colorScheme.surfaceVariant,
          contentColor = if (status == PrescriptionStatus.ACTIVE) OnVerifiedEmeraldContainer else MaterialTheme.colorScheme.onSurfaceVariant,
          icon = if (status == PrescriptionStatus.ACTIVE) Icons.Default.VerifiedUser else Icons.Default.Lock,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Refills: ${prescription.refillsRemaining}/${prescription.refillLimit}",
          style = MaterialTheme.typography.labelLarge,
        )
        Text(
          text = "Expires $expiryDate",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      HorizontalDivider()

      items.forEach { item ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            Icons.Default.Medication,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${item.medicineName} • ${item.dosage}",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "${item.frequency} for ${item.durationDays} days" +
                (item.instructions?.let { " • $it" } ?: ""),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Text(
        text = "Rx Sig: ${prescription.signatureHash.take(16)}… (Read-Only)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (status == PrescriptionStatus.ACTIVE && prescription.refillsRemaining > 0L) {
        Button(
          onClick = onUnlockPassClick,
          enabled = !isBusy,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("unlock_pass_btn_${prescription.id}"),
        ) {
          Icon(
            imageVector = if (hasFaceEnrolled) Icons.Default.Face else Icons.Default.QrCode2,
            contentDescription = null,
          )
          Spacer(Modifier.width(8.dp))
          Text(
            if (hasFaceEnrolled) "Face-Unlock Pharmacy Pickup Pass"
            else "Enroll Face to Unlock Pass"
          )
        }
      }
    }
  }
}

@Composable
private fun PharmacyPassCard(pass: PharmacyPass) {
  val qrPayload = "COACHPHARM|${pass.id}|${pass.prescriptionId}|${pass.passCode}"
  val qrMatrix = remember(qrPayload) { FaceEmbeddingEngine.generateQrMatrix(qrPayload) }
  val expiresText = remember(pass.expiresAtEpochMs) {
    SimpleDateFormat("HH:mm", Locale.US).format(Date(pass.expiresAtEpochMs))
  }

  Surface(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 4.dp,
    modifier = Modifier.fillMaxWidth().testTag("pharmacy_pass_card_${pass.id}"),
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(92.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_pharmacy_pass),
          contentDescription = stringResource(R.string.pharmacy_pass_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = "PHARMACY PICKUP PASS",
            style = MaterialTheme.typography.labelSmall,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
          )
          Text(
            text = pass.passCode,
            style = MaterialTheme.typography.headlineSmall,
            color = androidx.compose.ui.graphics.Color.White,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        QrCodeMatrixCanvas(matrix = qrMatrix)
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusPill(
            text = "FACE VERIFIED ${(pass.faceMatchScore * 100).toInt()}%",
            containerColor = VerifiedEmeraldContainer,
            contentColor = OnVerifiedEmeraldContainer,
            icon = Icons.Default.CheckCircle,
          )
          Text(
            text = "Patient: ${pass.patientName}",
            style = MaterialTheme.typography.labelLarge,
          )
          Text(
            text = "Rx ID: ${pass.prescriptionId.take(12)}…",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Valid until $expiresText",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
private fun UploadStatusCard(upload: PrescriptionUpload) {
  val status = upload.parsedStatus()
  val (bg, fg, icon) = when (status) {
    UploadStatus.PENDING_DOCTOR_VERIFICATION -> Triple(PendingAmberContainer, OnPendingAmberContainer, Icons.Default.Schedule)
    UploadStatus.APPROVED -> Triple(DoctorCobaltContainer, OnDoctorCobaltContainer, Icons.Default.VerifiedUser)
    UploadStatus.REJECTED -> Triple(BlockedCrimsonContainer, OnBlockedCrimsonContainer, Icons.Default.Block)
  }
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = upload.documentTitle,
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
        )
        StatusPill(text = status.label, containerColor = bg, contentColor = fg, icon = icon)
      }
      Text(
        text = "Upload ID: ${upload.id} • Hash: ${upload.documentHash.take(12)}…",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      upload.doctorNotes?.let {
        Text(
          text = "Doctor note: $it",
          style = MaterialTheme.typography.bodyMedium,
          color = DoctorCobalt,
        )
      }
    }
  }
}
