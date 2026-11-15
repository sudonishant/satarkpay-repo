package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SigRow
import com.example.ui.components.SigTagType
import com.example.ui.theme.*

@Composable
fun ReportEvidenceScreen(
    amount: Long,
    upiId: String,
    utr: String,
    txnId: String,
    maskPiiOn: Boolean,
    onToggleMask: () -> Unit,
    onConfirmFraudTriggerEmergency: () -> Unit,
    onBack: () -> Unit,
    onSpeakText: (String) -> Unit = {},
    onNavigateToAirGap: () -> Unit = {},
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    var selectedSectionTab by remember { mutableStateOf(initialTab) }
    val scrollState = rememberScrollState()

    val displayUpi = if (maskPiiOn && upiId.length > 6) {
        "${upiId.take(4)}••••••@${upiId.substringAfter('@')}"
    } else upiId

    if (selectedSectionTab == 1) {
        CommunityScamAwarenessScreen(
            onBack = { selectedSectionTab = 0 },
            onSpeakText = onSpeakText,
            onNavigateToAirGap = onNavigateToAirGap,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SatarkBg)
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("m7_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = SatarkInk)
            }
            Text(
                text = "M7 · Incident Note & Response",
                style = MaterialTheme.typography.titleMedium,
                color = SatarkInk,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onToggleMask) {
                Text(if (maskPiiOn) "👁 Masked ON" else "🔓 Full Raw", color = SatarkAccent, fontSize = 12.sp)
            }
        }

        // Section Tabs: Dossier Pack vs Koo Community
        TabRow(
            selectedTabIndex = selectedSectionTab,
            containerColor = SatarkPanel,
            contentColor = SatarkAccent
        ) {
            Tab(
                selected = selectedSectionTab == 0,
                onClick = { selectedSectionTab = 0 },
                text = { Text("Incident note", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                icon = { Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            Tab(
                selected = selectedSectionTab == 1,
                onClick = { selectedSectionTab = 1 },
                text = { Text("Koo Community", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                icon = { Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        // Evidence Summary Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SatarkPanelCard),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkBorder)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "USER-REPORTED DETAILS · UNVERIFIED",
                        style = MaterialTheme.typography.labelSmall,
                        color = SatarkAccent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = SatarkWarnAlpha
                    ) {
                        Text(
                            text = "USER-REPORTED",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = SatarkWarn,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "These values are not verified by a bank or provider. This screen does not file a report, contact 1930, or stop a payment.",
                    fontSize = 11.sp,
                    color = SatarkDim,
                    lineHeight = 15.sp
                )

                SigRow(label = "User-entered amount", value = if (amount > 0) "₹$amount" else "Not entered", tagText = "Unverified", tagType = SigTagType.INFO)
                SigRow(label = "Recipient VPA", value = displayUpi.ifBlank { "Not entered" }, tagText = "Unverified", tagType = SigTagType.INFO)
                SigRow(label = "UTR", value = utr.ifBlank { "Not entered" }, tagText = "Unverified", tagType = SigTagType.INFO)
                SigRow(label = "Transaction ID", value = txnId.ifBlank { "Not entered" }, tagText = "Unverified", tagType = SigTagType.INFO)
            }
        }

        // Pack Artifacts Blueprint
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SatarkPanelCard),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkBorder)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "EXPORT STATUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SatarkDim,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                ArtifactRow("No report file generated", "This screen does not create, save, attach, or submit a complaint.")
                ArtifactRow("No evidence files attached", "No OCR, signature, authenticity check, or chain-of-custody record is provided here.")
                ArtifactRow("No hash provided", "A hash alone would not prove who created or handled a file.")
            }
        }

        // Community Shortcut Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SatarkAccentAlpha),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkAccent)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { selectedSectionTab = 1 }
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = SatarkAccent, modifier = Modifier.size(24.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Koo Scam Community & Team Chat", fontWeight = FontWeight.Bold, color = SatarkInk, fontSize = 13.5.sp)
                    Text("Discuss latest scams with Prince Kumar Singh, Nishant & Kartik", fontSize = 11.sp, color = SatarkDim)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SatarkAccent)
            }
        }

        // Pack Generation Action
        Button(
            onClick = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("generate_pack_button"),
            enabled = false,
            colors = ButtonDefaults.buttonColors(containerColor = SatarkDim),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Inventory2, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Incident export unavailable in this build",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Divider(color = SatarkBorder)

        // 🚨 CONFIRM FRAUD JUMP TO EMERGENCY
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SatarkDangerAlpha),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkDanger)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Emergency, contentDescription = null, tint = SatarkDanger)
                    Text(
                        text = "PAISA KAT GAYA HAI? (FRAUD CONFIRMED)",
                        style = MaterialTheme.typography.titleSmall,
                        color = SatarkDanger,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "If you believe money was lost, use a contact method you obtain independently to reach your bank or the official helpline. SatarkPay does not send email or stop payments.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SatarkInk
                )

                Button(
                    onClick = onConfirmFraudTriggerEmergency,
                    colors = ButtonDefaults.buttonColors(containerColor = SatarkDanger),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_fraud_emergency_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Open local response checklist",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtifactRow(title: String, subtitle: String) {
    Column {
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = SatarkInk, fontWeight = FontWeight.SemiBold)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SatarkDim, fontSize = 11.5.sp)
    }
}
