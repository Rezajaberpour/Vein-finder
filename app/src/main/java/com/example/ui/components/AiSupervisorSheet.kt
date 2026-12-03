package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiSupervisorUiState
import com.example.ai.HealthcareAssessment
import com.example.ai.PatientClinicalProfile
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.SurgicalSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.vision.HandArmTrackingState
import com.example.vision.MotionOrientation
import kotlin.math.roundToInt

@Composable
fun AiSupervisorSheet(
  aiState: AiSupervisorUiState,
  patientProfile: PatientClinicalProfile,
  isMuted: Boolean,
  hasPersianVoice: Boolean,
  ttsStatusLabel: String,
  tracking: HandArmTrackingState,
  motion: MotionOrientation,
  activeSectionFa: String,
  onSelectPatientProfile: (PatientClinicalProfile) -> Unit,
  onRunHealthcareAssessment: () -> Unit,
  onAskAi: (String?) -> Unit,
  onSpeakText: (String) -> Unit,
  onTestSpeaker: () -> Unit,
  onInstallPersianVoice: () -> Unit,
  onToggleMute: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var customQuestion by remember { mutableStateOf("") }
  var showDiagnostics by remember { mutableStateOf(false) }

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, BiometricCyan.copy(alpha = 0.55f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    color = SurgicalSurface.copy(alpha = 0.97f),
    tonalElevation = 10.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(InfraredEmerald.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.HealthAndSafety,
              contentDescription = null,
              tint = InfraredEmerald,
              modifier = Modifier.size(21.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "دستیار بالینی جمنای (پروتکل درمان)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Text(
              text = "ارزیابی ایمنی INS/WHO، نظارت هوشمند و راهنمای صوتی",
              style = MaterialTheme.typography.labelMedium,
              color = BiometricCyan,
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onToggleMute,
            modifier = Modifier.size(38.dp).testTag("ai_mute_btn"),
          ) {
            Icon(
              imageVector =
                if (isMuted) Icons.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = if (isMuted) "فعال‌سازی صدا" else "قطع صدا",
              tint = if (isMuted) TextSecondary else InfraredEmerald,
            )
          }
          IconButton(
            onClick = { showDiagnostics = !showDiagnostics },
            modifier = Modifier.size(38.dp).testTag("ai_diagnostics_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.BugReport,
              contentDescription = "عیب‌یابی و وضعیت سیستم",
              tint = if (showDiagnostics) Color(0xFFFFCA28) else TextSecondary,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(38.dp).testTag("close_ai_sheet_btn"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = TextSecondary)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Patient Clinical Profile Selector
      Text(
        text = "پروفایل بالینی بیمار (تطبیق سایز کاتتر و ایمنی):",
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PatientClinicalProfile.entries.forEach { profile ->
          val selected = patientProfile == profile
          FilterChip(
            selected = selected,
            onClick = { onSelectPatientProfile(profile) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.LocalHospital,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
            },
            label = { Text(profile.labelFa, style = MaterialTheme.typography.labelMedium) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = InfraredEmerald.copy(alpha = 0.22f),
                selectedLabelColor = InfraredEmerald,
              ),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Action Buttons: Healthcare Structured Assessment + Quick Prompts
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Button(
          onClick = onRunHealthcareAssessment,
          modifier = Modifier.weight(1f).height(36.dp).testTag("run_healthcare_protocol_btn"),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = InfraredEmerald,
              contentColor = ObsidianBg,
            ),
        ) {
          Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("ارزیابی پروتکل درمان", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
          onClick = { onAskAi("نظارت کامل بر وضعیت فعلی و گام بعدی") },
          modifier = Modifier.weight(1f).height(36.dp).testTag("start_ai_supervision_btn"),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("نظارت سریع", style = MaterialTheme.typography.labelLarge)
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Persian Voice Speaker Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AssistChip(
          onClick = onTestSpeaker,
          leadingIcon = {
            Icon(
              Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = null,
              tint = InfraredEmerald,
              modifier = Modifier.size(14.dp),
            )
          },
          label = { Text("تست سخنگوی فارسی", style = MaterialTheme.typography.labelMedium) },
          modifier = Modifier.testTag("test_persian_tts_btn"),
        )
        if (!hasPersianVoice) {
          AssistChip(
            onClick = onInstallPersianVoice,
            label = { Text("نصب صدای فارسی گوشی", style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("install_persian_tts_btn"),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // AI Response Card
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianBg.copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          when (aiState) {
            is AiSupervisorUiState.Idle -> {
              Text(
                text =
                  "پروفایل بیمار (${patientProfile.labelFa}) انتخاب شده است. دکمه «ارزیابی پروتکل درمان» را بزنید تا چک‌لیست استریل، سایز آنژیوکت، ایمنی شریانی و گام بعدی در بخش «$activeSectionFa» بررسی شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
            is AiSupervisorUiState.Loading -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(22.dp),
                  color = InfraredEmerald,
                  strokeWidth = 2.5.dp,
                )
                Text(
                  text = "در حال تحلیل بالینی بر اساس استانداردهای تزریقات (INS/WHO)...",
                  style = MaterialTheme.typography.bodyMedium,
                  color = BiometricCyan,
                )
              }
            }
            is AiSupervisorUiState.Streaming -> {
              Text(
                text = aiState.text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
              )
            }
            is AiSupervisorUiState.StructuredSuccess -> {
              HealthcareProtocolCard(
                assessment = aiState.assessment,
                onSpeak = {
                  onSpeakText(
                    "${aiState.assessment.safetyHeadlineFa}. ${aiState.assessment.recommendedVeinAndGaugeFa}. ${aiState.assessment.nextActionFa}"
                  )
                },
              )
            }
            is AiSupervisorUiState.Success -> {
              Text(
                text = aiState.text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                AssistChip(
                  onClick = { onSpeakText(aiState.text) },
                  leadingIcon = {
                    Icon(
                      Icons.AutoMirrored.Rounded.VolumeUp,
                      contentDescription = null,
                      tint = InfraredEmerald,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text("پخش صوتی راهنما", style = MaterialTheme.typography.labelMedium) },
                )
              }
            }
            is AiSupervisorUiState.Error -> {
              Text(
                text = "خطا در ارتباط با دستیار بالینی: ${aiState.message}",
                style = MaterialTheme.typography.bodyMedium,
                color = ArterialCrimson,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Button(
                onClick = onRunHealthcareAssessment,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = SurgicalSurfaceVariant,
                    contentColor = TextPrimary,
                  ),
              ) {
                Text("تلاش مجدد")
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Custom Question Input
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = customQuestion,
          onValueChange = { customQuestion = it },
          placeholder = { Text("سوال پزشکی یا پرستاری خود را بپرسید...", style = MaterialTheme.typography.bodyMedium) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("ai_question_input"),
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = BiometricCyan,
              unfocusedBorderColor = BorderSubtle,
              focusedTextColor = TextPrimary,
              unfocusedTextColor = TextPrimary,
            ),
        )
        IconButton(
          onClick = {
            if (customQuestion.isNotBlank()) {
              onAskAi(customQuestion.trim())
              customQuestion = ""
            } else {
              onRunHealthcareAssessment()
            }
          },
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .background(BiometricCyan)
              .testTag("ai_send_btn"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = "ارسال به دستیار بالینی",
            tint = ObsidianBg,
          )
        }
      }

      // System Diagnostics & Debugging Drawer
      if (showDiagnostics) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderSubtle)
        Text(
          text = "گزارش اشکال‌زدایی و سلامت سیستم (Diagnostics)",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color(0xFFFFCA28),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ObsidianBg,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DiagnosticRow("منبع بینایی ماشین:", tracking.detectionSource)
            DiagnosticRow("اطمینان ردیابی:", "${(tracking.confidence * 100).roundToInt()}%")
            DiagnosticRow("نسبت ماسک پوست:", "${(tracking.skinMaskFraction * 100).roundToInt()}%")
            DiagnosticRow(
              "سنسور ژیروسکوپ:",
              if (motion.isAvailable) "فعال (${motion.yawDeg.roundToInt()}° / ${motion.pitchDeg.roundToInt()}°)"
              else "در دسترس نیست",
            )
            DiagnosticRow("سیستم صوتی و TTS:", ttsStatusLabel)
            DiagnosticRow("پروفایل بیمار:", patientProfile.labelFa)
            DiagnosticRow("بخش فعال:", activeSectionFa)
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun HealthcareProtocolCard(
  assessment: HealthcareAssessment,
  onSpeak: () -> Unit,
) {
  val safetyColor =
    when (assessment.safetyLevel) {
      "SAFE_OPTIMAL" -> InfraredEmerald
      "HIGH_RISK_STOP" -> ArterialCrimson
      else -> ClinicalAmber
    }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector =
          if (assessment.safetyLevel == "HIGH_RISK_STOP") Icons.Rounded.Warning
          else Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = safetyColor,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = assessment.safetyHeadlineFa,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = safetyColor,
      )
    }

    if (assessment.recommendedVeinAndGaugeFa.isNotBlank()) {
      Text(
        text = "انتخاب بالینی: ${assessment.recommendedVeinAndGaugeFa}",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = BiometricCyan,
      )
    }

    if (assessment.techniqueEvaluationFa.isNotBlank()) {
      Text(
        text = assessment.techniqueEvaluationFa,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary,
      )
    }

    if (assessment.protocolChecklist.isNotEmpty()) {
      Text(
        text = "چک‌لیست پروتکل استریل (INS / WHO):",
        style = MaterialTheme.typography.labelLarge,
        color = InfraredEmerald,
        fontWeight = FontWeight.Bold,
      )
      assessment.protocolChecklist.forEachIndexed { idx, step ->
        Text(
          text = "${idx + 1}. $step",
          style = MaterialTheme.typography.bodyMedium,
          color = TextPrimary,
        )
      }
    }

    if (assessment.anatomicalWarnings.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = ArterialCrimson.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = "هشدارهای آناتومیک و ایمنی:",
            style = MaterialTheme.typography.labelMedium,
            color = ArterialCrimson,
            fontWeight = FontWeight.Bold,
          )
          assessment.anatomicalWarnings.forEach { warn ->
            Text(text = "• $warn", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
          }
        }
      }
    }

    if (assessment.nextActionFa.isNotBlank()) {
      Text(
        text = "گام بعدی پیشنهادی: ${assessment.nextActionFa}",
        style = MaterialTheme.typography.labelLarge,
        color = safetyColor,
        fontWeight = FontWeight.Bold,
      )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      AssistChip(
        onClick = onSpeak,
        leadingIcon = {
          Icon(
            Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            tint = InfraredEmerald,
            modifier = Modifier.size(16.dp),
          )
        },
        label = { Text("پخش صوتی پروتکل", style = MaterialTheme.typography.labelMedium) },
      )
    }
  }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    Text(text = value, style = MaterialTheme.typography.labelMedium, color = BiometricCyan)
  }
}
