package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

data class CommunityPost(
    val id: String,
    val authorName: String,
    val authorRole: String,
    val authorHandle: String,
    val avatarColor: Color,
    val caseTag: String,
    val threatLevel: String,
    val content: String,
    val keyTakeaway: String
)

data class TeamChatMessage(
    val id: String,
    val senderName: String,
    val senderRole: String,
    val avatarColor: Color,
    val messageText: String,
    val timestamp: String
)

@Composable
fun CommunityScamAwarenessScreen(
    onBack: () -> Unit,
    onSpeakText: (String) -> Unit = {},
    onNavigateToAirGap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Scam Awareness Feed, 1: Expert Discussion Chat
    var userChatInput by remember { mutableStateOf("") }

    // Synthetic education examples only; no real cases, authors, evidence, or reports are provided.
    val posts = remember {
        listOf(
            CommunityPost(
                id = "c18",
                authorName = "Example contributor",
                authorRole = "Synthetic sample",
                authorHandle = "@demo",
                avatarColor = Color(0xFF1E88E5),
                caseTag = "DEMO · DIGITAL ARREST SYNDICATE",
                threatLevel = "DEMO · LOCAL PATTERN EXAMPLE",
                content = "Illustrative scenario: a message claims to be from law enforcement, threatens arrest, and asks for money. Verify the sender independently and do not transfer money under pressure.",
                keyTakeaway = "Pause under pressure and contact the organization through details obtained independently."
            ),
            CommunityPost(
                id = "c13",
                authorName = "Example contributor",
                authorRole = "Synthetic sample",
                authorHandle = "@demo",
                avatarColor = Color(0xFF00897B),
                caseTag = "DEMO · DYNAMIC QR CODE SWITCH",
                threatLevel = "DEMO · LOCAL PATTERN EXAMPLE",
                content = "Illustrative scenario: a payment QR contains a recipient VPA. Reading its fields does not verify the merchant or payee; compare the recipient name and amount in your UPI app before approving.",
                keyTakeaway = "QR decoding is not verification; check the recipient name and amount in your UPI app."
            ),
            CommunityPost(
                id = "c02",
                authorName = "Example contributor",
                authorRole = "Synthetic sample",
                authorHandle = "@demo",
                avatarColor = Color(0xFFFB8C00),
                caseTag = "DEMO · PARCEL ACTIVATION & REFUND TRAP",
                threatLevel = "DEMO · LOCAL PATTERN EXAMPLE",
                content = "Illustrative scenario: a message asks for an activation fee before releasing a refund. Treat unexpected payment demands cautiously and verify through independently obtained official channels.",
                keyTakeaway = "Never share a UPI PIN to receive money; independently verify unexpected payment requests."
            ),
            CommunityPost(
                id = "c22",
                authorName = "Example contributor",
                authorRole = "Synthetic sample",
                authorHandle = "@demo",
                avatarColor = Color(0xFF00897B),
                caseTag = "DEMO · MALICIOUS LOAN APKS & EXTORTION",
                threatLevel = "DEMO · LOCAL PATTERN EXAMPLE",
                content = "Illustrative scenario: a sideloaded app requests broad permissions. Review access carefully; a permission request alone does not prove an app is malicious.",
                keyTakeaway = "Grant only permissions you understand and verify the app before installing it."
            ),
            CommunityPost(
                id = "c10",
                authorName = "Example contributor",
                authorRole = "Synthetic sample",
                authorHandle = "@demo",
                avatarColor = Color(0xFF1E88E5),
                caseTag = "DEMO · YOUTUBE LIKE & TELEGRAM TASK TRAP",
                threatLevel = "DEMO · LOCAL PATTERN EXAMPLE",
                content = "Illustrative scenario: a task group promises high returns after deposits. Guaranteed returns and pressure to pay are warning signs, not proof of a specific case.",
                keyTakeaway = "Be cautious of advance deposits and guaranteed returns; verify any company independently."
            )
        )
    }

    // Local sample discussion; no staffed analyst, case database, or remote chat is connected.
    val chatMessages = remember {
        mutableStateListOf(
            TeamChatMessage(
                id = "m1",
                senderName = "Demo participant",
                senderRole = "Sample discussion",
                avatarColor = Color(0xFF1E88E5),
                messageText = "Sample discussion: a message may threaten arrest or demand payment. This example includes no verified case data or statistics.",
                timestamp = "10:15 AM"
            ),
            TeamChatMessage(
                id = "m2",
                senderName = "Demo participant",
                senderRole = "Sample discussion",
                avatarColor = Color(0xFF00897B),
                messageText = "QR content can show a VPA and amount, but reading those fields does not verify the merchant or recipient. Check them in your UPI app.",
                timestamp = "10:18 AM"
            ),
            TeamChatMessage(
                id = "m3",
                senderName = "Demo participant",
                senderRole = "Sample discussion",
                avatarColor = Color(0xFFFB8C00),
                messageText = "If someone pressures you to pay, pause and use contact details you obtained independently to check the claim.",
                timestamp = "10:22 AM"
            ),
            TeamChatMessage(
                id = "m4",
                senderName = "Demo participant",
                senderRole = "Sample discussion",
                avatarColor = Color(0xFF1E88E5),
                messageText = "If a payment may be fraudulent, contact your bank and the official reporting service promptly. A report cannot guarantee a freeze or recovery.",
                timestamp = "10:25 AM"
            ),
            TeamChatMessage(
                id = "m5",
                senderName = "Demo participant",
                senderRole = "Sample discussion",
                avatarColor = Color(0xFF00897B),
                messageText = "A permissions screen can show requested access; that alone does not prove an app is malicious. Review permissions and install only apps you trust.",
                timestamp = "10:30 AM"
            ),
            TeamChatMessage(
                id = "m6",
                senderName = "Demo participant",
                senderRole = "Sample discussion",
                avatarColor = Color(0xFFFB8C00),
                messageText = "Avoid opening suspicious links. A link checker, if used, cannot prove a link is safe or replace independent verification.",
                timestamp = "10:33 AM"
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SatarkBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("community_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = SatarkInk)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Satark Koo-Community",
                        style = MaterialTheme.typography.titleMedium,
                        color = SatarkInk,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = SatarkAccentAlpha
                    ) {
                        Text(
                            text = "DEMO DATA",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = SatarkAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Synthetic examples only · not live reports or verified cases",
                    style = MaterialTheme.typography.bodySmall,
                    color = SatarkDim,
                    fontSize = 11.sp
                )
            }

            IconButton(
                onClick = {
                    onSpeakText("यह स्क्रीन सिंथेटिक उदाहरण दिखाती है। ये वास्तविक या सत्यापित रिपोर्ट नहीं हैं।")
                }
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = "Voice summary", tint = SatarkAccent)
            }
        }

        // Tab Selector (Feed vs Chat Discussion)
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = SatarkPanel,
            contentColor = SatarkAccent
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Demo patterns (${posts.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp) },
                icon = { Icon(Icons.Default.Feed, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Sample discussion (${chatMessages.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp) },
                icon = { Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        if (selectedTab == 0) {
            // SCAM AWARENESS POSTS FEED
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(posts, key = { it.id }) { post ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SatarkPanelCard),
                        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkBorder)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Author Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = post.avatarColor,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = post.authorName.take(1),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                    }
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(text = post.authorName, fontWeight = FontWeight.Bold, color = SatarkInk, fontSize = 13.sp)
                                            Text("DEMO", color = SatarkAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(text = "${post.authorHandle} · ${post.authorRole}", color = SatarkDim, fontSize = 10.5.sp)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (post.threatLevel.contains("CRITICAL")) SatarkDangerAlpha else SatarkWarnAlpha
                                ) {
                                    Text(
                                        text = post.threatLevel,
                                        color = if (post.threatLevel.contains("CRITICAL")) SatarkDanger else SatarkWarn,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            // Case Badge
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SatarkAccentAlpha
                            ) {
                                Text(
                                    text = post.caseTag,
                                    color = SatarkAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            // Main Content
                            Text(
                                text = post.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SatarkInk,
                                lineHeight = 19.sp
                            )

                            // Evidence Box
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SatarkBg,
                                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkBorder)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Synthetic scenario only · no authenticated case file or source hash is attached.", fontSize = 10.sp, color = SatarkDim)
                                    Text("🛡️ Satark Advice: ${post.keyTakeaway}", fontSize = 11.sp, color = SatarkOk, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Interaction Footer
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Static example · no real votes/comments", fontSize = 10.sp, color = SatarkDim)

                                TextButton(
                                    onClick = { onSpeakText(post.content) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = null, tint = SatarkAccent, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Listen", color = SatarkAccent, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // EXPERT DISCUSSION CHAT STREAM
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Team banner
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = SatarkPanelCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = SatarkAccent, modifier = Modifier.size(24.dp))
                        Column {
                            Text(
                                text = "Synthetic sample discussion",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SatarkInk
                            )
                            Text(
                                text = "No human analyst, case database, or external chat is connected",
                                style = MaterialTheme.typography.bodySmall,
                                color = SatarkDim,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }

                // Chat Messages List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(chatMessages, key = { it.id }) { msg ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = SatarkPanelCard),
                            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SatarkBorder)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = msg.avatarColor,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = msg.senderName.take(1),
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                        Text(text = msg.senderName, fontWeight = FontWeight.Bold, color = SatarkInk, fontSize = 12.5.sp)
                                        Text("(${msg.senderRole})", color = SatarkDim, fontSize = 10.sp)
                                    }
                                    Text(text = msg.timestamp, color = SatarkDim, fontSize = 10.sp)
                                }

                                Text(
                                    text = msg.messageText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SatarkInk,
                                    lineHeight = 18.sp
                                )

                            }
                        }
                    }
                }

                // User Input bar for joining discussion
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = userChatInput,
                        onValueChange = { userChatInput = it },
                        placeholder = { Text("Type here · local demo only (not sent)", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                        singleLine = true
                    )

                    IconButton(
                        onClick = {
                            if (userChatInput.trim().isNotEmpty()) {
                                chatMessages.add(
                                    TeamChatMessage(
                                        id = "u_${System.currentTimeMillis()}",
                                        senderName = "You",
                                        senderRole = "Local demo input",
                                        avatarColor = SatarkOk,
                                        messageText = userChatInput.trim(),
                                        timestamp = "Just now"
                                    )
                                )
                                val query = userChatInput.trim()
                                userChatInput = ""

                                // Local canned response; no person, server, or threat database is contacted.
                                val responseMessage = when {
                                    query.contains("cbi", ignoreCase = true) || query.contains("arrest", ignoreCase = true) ->
                                        TeamChatMessage(
                                            id = "r_${System.currentTimeMillis()}",
                                            senderName = "Local sample reply",
                                            senderRole = "Canned guidance",
                                            avatarColor = Color(0xFF1E88E5),
                                            messageText = "This keyword-triggered example is not an investigation or verification. Pause and check official contact details independently.",
                                            timestamp = "Just now"
                                        )
                                    query.contains("qr", ignoreCase = true) || query.contains("pin", ignoreCase = true) ->
                                        TeamChatMessage(
                                            id = "r_${System.currentTimeMillis()}",
                                            senderName = "Local sample reply",
                                            senderRole = "Canned guidance",
                                            avatarColor = Color(0xFFFB8C00),
                                            messageText = "Never share a UPI PIN to receive money. QR decoding does not verify a recipient; check details in your UPI app.",
                                            timestamp = "Just now"
                                        )
                                    else ->
                                        TeamChatMessage(
                                            id = "r_${System.currentTimeMillis()}",
                                            senderName = "Local sample reply",
                                            senderRole = "Canned guidance",
                                            avatarColor = Color(0xFF00897B),
                                            messageText = "No database or analyst checked your message. Use independent sources; a link checker cannot prove a link is safe.",
                                            timestamp = "Just now"
                                        )
                                }
                                chatMessages.add(responseMessage)
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .background(SatarkAccent, CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Add to local sample chat", tint = Color.White)
                    }
                }
            }
        }
    }
}
