package com.example.engine

enum class AttackChainRiskTier(val label: String) {
    LOW_SAFE("NO LISTED RISK SIGNALS"),
    CAUTION("VERIFY RECIPIENT"),
    HIGH_RISK("HIGH RISK DETECTED"),
    CRITICAL_BLOCKED("HANDOFF WITHHELD · CRITICAL SIGNALS")
}

data class AttackChainSignal(
    val title: String,
    val description: String,
    val severity: AttackChainRiskTier,
    val provenance: String // Local source label; all contextual inputs are user-provided or synthetic.
)

data class AttackChainEvaluation(
    val riskTier: AttackChainRiskTier,
    val score: Int, // 0 - 100
    val headline: String,
    val explanation: String,
    val hindiVoiceSummary: String,
    val englishVoiceSummary: String,
    val signals: List<AttackChainSignal>,
    val recommendedAction: String,
    val correlationSignature: String,
    val isFirstTimePayee: Boolean,
    val blockPayment: Boolean
)

enum class PaymentSourceChannel(val label: String) {
    DIRECT_SHOP_QR("In-person request (self-reported)"),
    UNVERIFIED_QR("Scanned QR (recipient unverified)"),
    SAVED_CONTACT("Saved Contact (self-reported)"),
    WHATSAPP_UNSAVED("WhatsApp (Unsaved Number)"),
    TELEGRAM("Telegram Group / Channel"),
    UNKNOWN_SMS("Unknown SMS Alert")
}

object UnifiedAttackChainEngine {

    private val URGENCY_KEYWORDS = listOf(
        "cbi", "police", "arrest", "customs", "narcotics", "court", "warrant",
        "power cut", "electricity", "bill unpaid", "disconnect", "light kat",
        "task", "youtube", "telegram", "vip group", "prepaid", "crypto", "trading",
        "lottery", "prize", "refund", "kyc expire", "sim block", "trai"
    )

    fun evaluate(
        payeeUpi: String,
        payeeName: String,
        amount: Long,
        isFirstTimePayee: Boolean,
        knownPayeeTxnCount: Int,
        isUserMarkedKnown: Boolean,
        sourceChannel: PaymentSourceChannel,
        isActiveCall: Boolean,
        chatTextSnippet: String = "",
        hasRatOrAccessibilityTool: Boolean = false,
        highRiskAppsCount: Int = 0
    ): AttackChainEvaluation {
        val signals = mutableListOf<AttackChainSignal>()
        var baseScore = 5
        val lowerSnippet = chatTextSnippet.lowercase()
        val matchedUrgencyWords = URGENCY_KEYWORDS.filter { lowerSnippet.contains(it) }
        // A local contact mark is not identity/payment verification and never reduces risk.

        // 1. Payee Ledger Signal
        if (isFirstTimePayee) {
            baseScore += 35
            signals.add(
                AttackChainSignal(
                    title = "First-Time Payee (New VPA)",
                    description = "SatarkPay has no provider-confirmed payment history for this UPI ID. Local records and demo samples do not confirm settlement.",
                    severity = AttackChainRiskTier.CAUTION,
                    provenance = "PAYEE LEDGER"
                )
            )
        } else {
            baseScore -= 15
            signals.add(
                AttackChainSignal(
                    title = "Prior Local Record (Unverified)",
                    description = "$knownPayeeTxnCount local records exist. They are not proof of payment completion or recipient identity; check your UPI/bank app.",
                    severity = AttackChainRiskTier.LOW_SAFE,
                    provenance = "PAYEE LEDGER"
                )
            )
        }

        // 2. Active Call Context (Crucial Digital Arrest Signal)
        if (isActiveCall) {
            baseScore += 45
            signals.add(
                AttackChainSignal(
                    title = "User-Reported Ongoing Call Context",
                    description = "Call context was selected for this screen; SatarkPay does not observe or detect active calls.",
                    severity = AttackChainRiskTier.CRITICAL_BLOCKED,
                    provenance = "USER INPUT"
                )
            )
        }

        // 3. Device Risk / RAT Signal
        if (hasRatOrAccessibilityTool || highRiskAppsCount > 0) {
            baseScore += 35
            signals.add(
                AttackChainSignal(
                    title = "User-Reported Remote-Tool Context",
                    description = "This context was selected for the screen; SatarkPay does not scan installed apps or accessibility permissions.",
                    severity = AttackChainRiskTier.HIGH_RISK,
                    provenance = "USER INPUT"
                )
            )
        }

        // 4. Communication Channel Signal
        when (sourceChannel) {
            PaymentSourceChannel.TELEGRAM -> {
                baseScore += 30
                signals.add(
                    AttackChainSignal(
                    title = "User-Selected Telegram Context",
                    description = "Telegram context was selected by the user. It does not prove where a payment request originated.",
                    severity = AttackChainRiskTier.HIGH_RISK,
                    provenance = "USER INPUT"
                    )
                )
            }
            PaymentSourceChannel.WHATSAPP_UNSAVED -> {
                baseScore += 20
                signals.add(
                    AttackChainSignal(
                    title = "User-Selected Unsaved WhatsApp Context",
                    description = "This communication context was selected by the user; sender identity and origin are not checked.",
                    severity = AttackChainRiskTier.CAUTION,
                    provenance = "USER INPUT"
                    )
                )
            }
            PaymentSourceChannel.UNKNOWN_SMS -> {
                baseScore += 25
                signals.add(
                    AttackChainSignal(
                    title = "User-Selected SMS Context",
                    description = "This communication context was selected by the user; no message headers are inspected.",
                    severity = AttackChainRiskTier.CAUTION,
                    provenance = "USER INPUT"
                    )
                )
            }
            PaymentSourceChannel.UNVERIFIED_QR -> {
                baseScore += 20
                signals.add(
                    AttackChainSignal(
                        title = "QR Recipient Not Independently Verified",
                        description = "QR contents were decoded, but SatarkPay has not verified the payee, merchant, or payment. Match the name and amount in your UPI app.",
                        severity = AttackChainRiskTier.CAUTION,
                        provenance = "QR INPUT"
                    )
                )
            }
            PaymentSourceChannel.DIRECT_SHOP_QR, PaymentSourceChannel.SAVED_CONTACT -> {
                signals.add(
                    AttackChainSignal(
                    title = "User-Reported In-Person / Saved-Contact Context",
                        description = "This context was selected by the user; it does not verify the recipient or payment.",
                        severity = AttackChainRiskTier.CAUTION,
                        provenance = "USER INPUT"
                    )
                )
            }
        }

        // 5. Urgency / Threat Keywords
        if (matchedUrgencyWords.isNotEmpty()) {
            baseScore += 25
            signals.add(
                AttackChainSignal(
                    title = "Urgency Keyword Pattern",
                    description = "Matched local terms: ${matchedUrgencyWords.joinToString(", ")}. A text match is not proof of fraud or sender identity.",
                    severity = AttackChainRiskTier.HIGH_RISK,
                    provenance = "LOCAL HEURISTIC"
                )
            )
        }

        // 6. High Amount to First-Time Payee
        if (isFirstTimePayee && amount >= 5000L) {
            baseScore += 15
            signals.add(
                AttackChainSignal(
                    title = "High Value Transfer to Unknown VPA",
                    description = "₹$amount transfer to an unverified first-time beneficiary exceeds safety threshold.",
                    severity = AttackChainRiskTier.CAUTION,
                    provenance = "POLICY ENGINE"
                )
            )
        }

        val clampedScore = baseScore.coerceIn(0, 100)

        // Correlate into explainable verdicts
        return when {
            // User-reported call context plus no provider-confirmed payee history.
            isActiveCall && isFirstTimePayee -> {
                AttackChainEvaluation(
                    riskTier = AttackChainRiskTier.CRITICAL_BLOCKED,
                    score = clampedScore.coerceAtLeast(92),
                    headline = "🚨 User-Reported Call Context + No Provider History",
                    explanation = "You selected call context for this screen. SatarkPay does not confirm caller identity or monitor the call. Do not pay under pressure; verify independently.",
                    hindiVoiceSummary = "आपने कॉल के दौरान भुगतान का संदर्भ चुना है। दबाव में भुगतान न करें; प्रेषक की स्वतंत्र रूप से जांच करें।",
                    englishVoiceSummary = "Call context was selected here; the caller is not verified. Do not pay under pressure; check independently.",
                    signals = signals,
                    recommendedAction = "IMMEDIATE_CANCEL_1930",
                    correlationSignature = "Active Call + First-Time Payee + High Coercion",
                    isFirstTimePayee = true,
                    blockPayment = true
                )
            }

            // High risk: user-selected channel or matched urgency terms plus no provider history.
            (sourceChannel == PaymentSourceChannel.TELEGRAM || matchedUrgencyWords.isNotEmpty()) && isFirstTimePayee -> {
                AttackChainEvaluation(
                    riskTier = AttackChainRiskTier.HIGH_RISK,
                    score = clampedScore.coerceAtLeast(78),
                    headline = "⚠️ Unverified Online Source + Unknown Beneficiary",
                    explanation = "A user-selected Telegram context or local urgency-term match was found. This does not confirm the request origin or prove fraud. Pause and verify independently.",
                    hindiVoiceSummary = "इस स्क्रीन पर चुना गया चैनल या कुछ जल्दबाज़ी वाले शब्द मिले हैं। इससे धोखाधड़ी साबित नहीं होती; स्वतंत्र रूप से जांचें।",
                    englishVoiceSummary = "A selected channel or urgency-term match was found; it does not prove fraud. Pause and verify independently.",
                    signals = signals,
                    recommendedAction = "COOLING_15MIN",
                    correlationSignature = "Unsaved Source + Urgency Pressure + First-Time Payee",
                    isFirstTimePayee = true,
                    blockPayment = false
                )
            }

            // Critical Device RAT Risk
            hasRatOrAccessibilityTool && isFirstTimePayee -> {
                AttackChainEvaluation(
                    riskTier = AttackChainRiskTier.CRITICAL_BLOCKED,
                    score = clampedScore.coerceAtLeast(90),
                    headline = "🚨 Screen-Sharing / Remote Access Threat",
                    explanation = "A remote access tool or high-risk accessibility app is active while attempting an unverified transfer. A fraudster may be viewing your screen or OTP.",
                    hindiVoiceSummary = "खतरा! आपके फोन में स्क्रीन शेयर या रिमोट ऐप चालू है। पेमेंट तुरंत रोकें।",
                    englishVoiceSummary = "Danger! Remote screen sharing app detected. Stop payment immediately to prevent fund theft.",
                    signals = signals,
                    recommendedAction = "AUDIT_DEVICE_APPS",
                    correlationSignature = "Remote RAT App + First-Time Payee",
                    isFirstTimePayee = true,
                    blockPayment = true
                )
            }

            sourceChannel == PaymentSourceChannel.UNVERIFIED_QR -> {
                AttackChainEvaluation(
                    riskTier = AttackChainRiskTier.CAUTION,
                    score = clampedScore.coerceIn(35, 60),
                    headline = "🟡 QR CONTENT DECODED · RECIPIENT UNVERIFIED",
                    explanation = "Decoding a QR only reads its fields. It does not authenticate the recipient, merchant, or payment. Match the name and amount in your UPI app before approving.",
                    hindiVoiceSummary = "क्यूआर से केवल जानकारी पढ़ी गई है; प्रेषक या भुगतान सत्यापित नहीं है। यूपीआई ऐप में नाम और राशि जांचें।",
                    englishVoiceSummary = "QR fields were decoded, not verified. Check the recipient name and amount in your UPI app.",
                    signals = signals,
                    recommendedAction = "VERIFY_IN_UPI_APP",
                    correlationSignature = "Decoded QR · Recipient Not Independently Verified",
                    isFirstTimePayee = isFirstTimePayee,
                    blockPayment = false
                )
            }

            // Moderate Caution: First time payee but no call or threat
            isFirstTimePayee -> {
                AttackChainEvaluation(
                    riskTier = AttackChainRiskTier.CAUTION,
                    score = clampedScore.coerceIn(35, 60),
                    headline = "🟡 No Provider-Confirmed History",
                    explanation = "This screen has no provider-confirmed history for $payeeUpi; it cannot know whether you paid through another app. Check the recipient name and amount in your UPI app.",
                    hindiVoiceSummary = "इस स्क्रीन पर भुगतान का प्रदाता-पुष्ट रिकॉर्ड नहीं है। दूसरे ऐप से भुगतान हुआ था या नहीं, यह इसे पता नहीं; यूपीआई ऐप में नाम और राशि जांचें।",
                    englishVoiceSummary = "No provider-confirmed history is available here. Check the recipient name and amount in your UPI app.",
                    signals = signals,
                    recommendedAction = "VERIFY_2MIN",
                    correlationSignature = "First-Time Payee Ledger Warning",
                    isFirstTimePayee = true,
                    blockPayment = false
                )
            }

            // Prior provider record, with no other listed high-risk context.
            else -> {
                AttackChainEvaluation(
                    riskTier = AttackChainRiskTier.LOW_SAFE,
                    score = clampedScore.coerceAtMost(25),
                    headline = "No High-Risk Signals Listed",
                    explanation = "No current risk signals were found by this heuristic check. This does not verify the recipient, merchant, or payment. Confirm the amount and payee in your UPI/bank app before entering a PIN.",
                    hindiVoiceSummary = "कुछ प्रमुख जोखिम संकेत नहीं मिले। यह पहचान या भुगतान सत्यापन नहीं है; बैंक ऐप में नाम और राशि जांचें।",
                    englishVoiceSummary = "No known risk signals were found. This is not recipient verification; confirm the name and amount in your bank app.",
                    signals = signals,
                    recommendedAction = "VERIFY_AND_PROCEED",
                    correlationSignature = "Prior Provider Record + No High-Risk Context",
                    isFirstTimePayee = false,
                    blockPayment = false
                )
            }
        }
    }
}
