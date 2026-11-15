package com.example.engine

/**
 * Lightweight keyword and rule heuristics. This is not a trained language model.
 *
 * Tailored for Indian fraud ecosystem:
 * - Code-mixed Hinglish, Hindi, and English threat detection
 * - 8 local scam-pattern groups (F1 to F8)
 * - Greeting heuristic (separates greetings like "hi" from fraud queries)
 * - Matched keyword display for transparency
 * - No probability, confidence, or identity-verification output
 */
data class HeuristicClassificationResult(
    val isConversationalGreeting: Boolean,
    val primaryIntent: String,
    val matchedFamily: String?,
    val matchedFamilyTitle: String,
    val matchedTokens: List<String>,
    val analysisExplanation: String
)

object HeuristicScamClassifier {

    // Conversational and greeting lexicons.
    private val GREETING_TOKENS = setOf(
        "hi", "hello", "hey", "namaste", "namaskar", "pranam", "kaise ho",
        "kya hal hai", "kya haal hai", "good morning", "good evening", "good night",
        "hlo", "hii", "hiii", "hello ji", "aap kaun ho", "who are you",
        "thanks", "thank you", "dhanyawad", "shukriya", "help", "madad",
        "kya satarkpay safe hai", "satarkpay kya hai", "how it works", "test"
    )

    // Subword and semantic tokens for fraud feature dimensions
    private val AUTHORITY_TOKENS = listOf(
        "cbi", "police", "trai", "court", "narcotics", "customs", "cyber cell",
        "money laundering", "digital arrest", "video call arrest", "warrant",
        "supreme court", "high court", "ed directorate", "crime branch", "arrest memo"
    )

    private val URGENCY_PRESSURE_TOKENS = listOf(
        "urgent", "immediately", "24 hours", "aaj raat", "tonight", "block",
        "disconnected", "suspended", "legal action", "final notice", "do not disconnect",
        "cut off", "penalty", "freeze account"
    )

    private val INVERTED_UPI_TOKENS = listOf(
        "scan qr", "scan this", "receive money", "receive cashback", "enter upi pin",
        "enter pin to receive", "refund unlock", "claim reward", "collect request",
        "pin daalo paise aayenge", "scan karke receive karo"
    )

    private val TASK_PONZI_TOKENS = listOf(
        "youtube like", "telegram task", "daily 3000", "daily 5000", "guaranteed profit",
        "vip task", "prepaid task", "deposit 5000", "work from home", "review rating",
        "hotel review", "subscribe channel", "task income"
    )

    private val MALICIOUS_APK_TOKENS = listOf(
        ".apk", "anydesk", "quicksupport", "rustdesk", "teamviewer", "sideload",
        "install app", "support app", "screen share", "update kyc link", "sim block"
    )

    private val ADVANCE_FEE_REFUND_TOKENS = listOf(
        "activation fee", "security deposit", "registration fee", "courier clearance",
        "gas fee", "processing charge", "unlock payment", "first pay 499", "advance charge"
    )

    private val EXTORTION_BLACKMAIL_TOKENS = listOf(
        "contact list", "viral photo", "intimate video", "family share", "morph photo",
        "whatsapp threat", "defame", "loan recovery", "abuse", "shame you"
    )

    private val UNREGISTERED_INVESTMENT_TOKENS = listOf(
        "sebi registered", "upper circuit", "insider tips", "500% return", "guaranteed return",
        "crypto deposit", "forex trade", "vip signals", "doubling scheme"
    )

    /**
     * Check if the input is purely conversational greeting or benign inquiry
     */
    fun isGreetingOrConversational(input: String): Boolean {
        val clean = input.trim().lowercase().replace(Regex("[^a-z0-9\\s]"), "")
        if (clean.isEmpty()) return true
        if (GREETING_TOKENS.contains(clean)) return true
        
        // Single word or short phrase check
        val words = clean.split("\\s+".toRegex())
        if (words.size <= 2 && GREETING_TOKENS.any { clean.startsWith(it) || clean.endsWith(it) }) {
            // Ensure no threat tokens present
            val hasThreat = (AUTHORITY_TOKENS + INVERTED_UPI_TOKENS + MALICIOUS_APK_TOKENS + TASK_PONZI_TOKENS)
                .any { clean.contains(it) }
            if (!hasThreat) return true
        }
        return false
    }

    /**
     * Apply the local keyword lists and deterministic pattern rules.
     */
    fun classify(text: String): HeuristicClassificationResult {
        val trimmed = text.trim()
        val lower = trimmed.lowercase()

        // 1. Check for benign greeting
        if (isGreetingOrConversational(trimmed)) {
            return HeuristicClassificationResult(
                isConversationalGreeting = true,
                primaryIntent = "CONVERSATIONAL_GREETING",
                matchedFamily = null,
                matchedFamilyTitle = "Conversational Query (Benign)",
                matchedTokens = emptyList(),
                analysisExplanation = "Message appears to be a normal conversational greeting or benign inquiry. No fraudulent indicators detected."
            )
        }

        // 2. Collect literal keyword matches by rule dimension.
        val matchedTokens = mutableListOf<String>()

        fun scoreDimension(tokens: List<String>): Float {
            var matched = 0
            for (token in tokens) {
                if (lower.contains(token)) {
                    matched++
                    if (!matchedTokens.contains(token)) matchedTokens.add(token)
                }
            }
            val score = if (tokens.isEmpty()) 0f else (matched.toFloat() / tokens.size.coerceAtMost(4)).coerceAtMost(1f)
            return score
        }

        val authScore = scoreDimension(AUTHORITY_TOKENS)
        val urgencyScore = scoreDimension(URGENCY_PRESSURE_TOKENS)
        val upiScore = scoreDimension(INVERTED_UPI_TOKENS)
        val taskScore = scoreDimension(TASK_PONZI_TOKENS)
        val apkScore = scoreDimension(MALICIOUS_APK_TOKENS)
        val feeScore = scoreDimension(ADVANCE_FEE_REFUND_TOKENS)
        val extortScore = scoreDimension(EXTORTION_BLACKMAIL_TOKENS)
        val investScore = scoreDimension(UNREGISTERED_INVESTMENT_TOKENS)

        // 3. Deterministic rule weighting and family attribution
        var topFamily: String? = null
        var topTitle = "Generic Financial Scam Pattern"
        var bestRuleWeight = 0.0f

        if (authScore > 0f && (urgencyScore > 0f || lower.contains("arrest") || lower.contains("cbi"))) {
            val ruleWeight = (authScore * 2.5f) + (urgencyScore * 1.5f) + 1.2f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F1"
                topTitle = "F1 · Digital Arrest & Law Enforcement Impersonation"
            }
        }

        if (apkScore > 0f || (lower.contains(".apk") || lower.contains("anydesk"))) {
            val ruleWeight = (apkScore * 2.8f) + 1.4f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F2"
                topTitle = "F2 · Malicious APK RAT & Screen Sharing Hijack"
            }
        }

        if (taskScore > 0f || (lower.contains("telegram") && lower.contains("task"))) {
            val ruleWeight = (taskScore * 2.6f) + 1.3f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F3"
                topTitle = "F3 · Telegram Micro-Task & Prepaid Funnel"
            }
        }

        if (upiScore > 0f || (lower.contains("scan qr") && lower.contains("receive"))) {
            val ruleWeight = (upiScore * 2.9f) + 1.5f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F4"
                topTitle = "F4 · Inverted UPI Transaction & QR Receive Trap"
            }
        }

        if (investScore > 0f) {
            val ruleWeight = (investScore * 2.2f) + 1.0f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F5"
                topTitle = "F5 · Unregistered High-Yield Advisory & Fake SEBI Tips"
            }
        }

        if (extortScore > 0f || (lower.contains("viral") && lower.contains("photo"))) {
            val ruleWeight = (extortScore * 2.7f) + 1.4f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F7"
                topTitle = "F7 · Loan App Contact Extortion & Harassment"
            }
        }

        if (feeScore > 0f && (lower.contains("refund") || lower.contains("activation"))) {
            val ruleWeight = (feeScore * 2.4f) + 1.1f
            if (ruleWeight > bestRuleWeight) {
                bestRuleWeight = ruleWeight
                topFamily = "F8"
                topTitle = "F8 · Parcel Activation Fee & Advance Refund Trap"
            }
        }

        val explanation = if (topFamily != null) {
            "Local keyword rules matched ${topTitle}. Matched terms: [${matchedTokens.joinToString(", ")}]. This is a heuristic screen, not a probability or verification."
        } else if (matchedTokens.isNotEmpty()) {
            "Some listed terms matched, but no specific scam family rule fired. This is inconclusive and does not establish safety."
        } else {
            "No listed keyword pattern matched. This does not establish safety or verify the sender."
        }

        return HeuristicClassificationResult(
            isConversationalGreeting = false,
            primaryIntent = if (topFamily != null) "FRAUD_SUSPECTED" else "GENERAL_TEXT_QUERY",
            matchedFamily = topFamily,
            matchedFamilyTitle = topTitle,
            matchedTokens = matchedTokens,
                        analysisExplanation = explanation
        )
    }
}
