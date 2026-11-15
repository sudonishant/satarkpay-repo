package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.*
import com.example.data.repository.SatarkRepository
import com.example.engine.*
import com.example.network.ChatMessage
import com.example.thehro.AttentionBudget
import com.example.thehro.CallStateProbe
import com.example.thehro.Decision
import com.example.thehro.PaymentSession
import com.example.thehro.ThehroEngine
import com.example.network.GeminiService
import com.example.util.TtsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SatarkScreen {
    SPLASH,
    HOME,
    SAFEPAY,
    QR_SCANNER,
    CHAT_PAY,
    SCREENSHOT_RADAR,
    DOMAIN_TRUST,
    SANCHALAK_CHAT,
    WALLET_AUDIT,
    INTEL_FEED,
    REPORT_EVIDENCE,
    EMERGENCY_CONFIRM,
    GRIEVANCE_LADDER,
    APP_SECURITY,
    SETTINGS,
    ANALYST_CONSOLE,
    AIR_GAP_LINK,
    COMMUNITY
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SatarkRepository(AppDatabase.getInstance(application))
    private val ttsManager = TtsManager(application)

    // --- App Security & Permission Scanner State ---
    val scannedApps = MutableStateFlow<List<InstalledAppPermissionInfo>>(emptyList())
    val permissionSummary = MutableStateFlow(
        PermissionAuditSummary(
            totalAppsScanned = 0,
            appsWithSmsCount = 0,
            appsWithLocationCount = 0,
            appsWithAccessibilityCount = 0,
            appsWithOverlayCount = 0,
            highRiskAppsCount = 0
        )
    )
    val isScanningApps = MutableStateFlow(false)

    // Navigation & Screen Stack
    private val _currentScreen = MutableStateFlow(SatarkScreen.HOME)
    val currentScreen: StateFlow<SatarkScreen> = _currentScreen.asStateFlow()

    private val _screenHistory = mutableListOf<SatarkScreen>()

    // Global Brand & Access Toggles
    val guardOn = MutableStateFlow(true)
    val voiceHindiOn = MutableStateFlow(true)
    val seniorModeOn = MutableStateFlow(false)
    val maskPiiOn = MutableStateFlow(true)

    // Data from Database
    val reports: StateFlow<List<ScamReportEntity>> = repository.allReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scans: StateFlow<List<ScreenshotScanEntity>> = repository.allScans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mandates: StateFlow<List<MandateAuditEntity>> = repository.allMandates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val approvedIntel: StateFlow<List<IntelPatternEntity>> = repository.approvedIntel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reviewQueueIntel: StateFlow<List<IntelPatternEntity>> = repository.reviewQueueIntel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val checkHistory: StateFlow<List<CheckHistoryEntity>> = repository.checkHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPayees: StateFlow<List<PayeeLedgerEntity>> = repository.allPayees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- SafePay Pre-Payment Broker State ---
    val safePayUpi = MutableStateFlow("")
    val safePayName = MutableStateFlow("")
    val safePayAmount = MutableStateFlow(0L)
    val safePayChannel = MutableStateFlow(PaymentSourceChannel.UNKNOWN_SMS)
    val safePayQrWarning = MutableStateFlow<String?>(null)
    val safePayHandoffStatus = MutableStateFlow("")
    // real call state from AudioManager (was hard-coded true); demo presets can still override it
    val safePayActiveCall = MutableStateFlow(CallStateProbe.read(application).inCall)
    val safePaySnippet = MutableStateFlow("")
    val safePayEvaluation = MutableStateFlow<AttackChainEvaluation?>(null)

    // --- THEHRO v3 (RAKSHAM PS 02): workflow engine + attention budget ---
    private val thehro = ThehroEngine()
    private val attentionBudget = AttentionBudget(per30Days = 3)
    val thehroDecision = MutableStateFlow<Decision?>(null)
    val safePayIsFirstTime = MutableStateFlow(true)
    val safePayTxnCount = MutableStateFlow(0)
    val safePayTrusted = MutableStateFlow(false)

    // --- M1: Chat-Before-Pay State ---
    val isContactSaved = MutableStateFlow(false)
    val chatDwellMinutes = MutableStateFlow(12)
    val q1SelfPaying = MutableStateFlow<Boolean?>(null)
    val q2OfficerOrOffer = MutableStateFlow<Boolean?>(null)
    val q3LiveCallActive = MutableStateFlow<Boolean?>(null)

    val coolingTimerSeconds = MutableStateFlow(480) // 8 min cooling = 480 sec
    val isCoolingActive = MutableStateFlow(false)
    private var coolingJob: Job? = null

    // --- M2: Screenshot Radar State ---
    val burstScreenshotsCount = MutableStateFlow(0)
    val repeatPayeeCount = MutableStateFlow(0)
    val recentPayeeUpi = MutableStateFlow("")

    // --- M3: Domain Trust State ---
    val domainInput = MutableStateFlow("")
    val domainAnalysisResult = MutableStateFlow<DomainAnalysisResult?>(null)

    // --- M4: Sanchalak Chat State ---
    val chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = "model",
                text = "On-device rule checks are available. Gemini cloud analysis is off until you explicitly enable it."
            )
        )
    )
    val isChatLoading = MutableStateFlow(false)
    val isAudioRecording = MutableStateFlow(false)
    val enableHighThinking = MutableStateFlow(false)
    val enableGeminiCloud = MutableStateFlow(false)
    val enableSearchGrounding = MutableStateFlow(false)
    val enableMapsGrounding = MutableStateFlow(false)
    val selectedModel = MutableStateFlow("gemini-3.5-flash")
    val lastVerdict = MutableStateFlow<VerdictResult?>(null)
    val clientRedactionCount = MutableStateFlow(0)

    // --- M7 & R38: Emergency Golden Hour State ---
    val goldenHourSeconds = MutableStateFlow(0L)
    val isEmergencyClockRunning = MutableStateFlow(false)
    private var emergencyClockJob: Job? = null

    val stepEmailSent = MutableStateFlow(false)
    val stepCallHelplineDone = MutableStateFlow(false)
    val stepStopPaymentDone = MutableStateFlow(false)
    val stepFamilyAlertSent = MutableStateFlow(false)

    val activeReportAmount = MutableStateFlow(0L)
    val activeReportUpi = MutableStateFlow("")
    val activeReportUtr = MutableStateFlow("")
    val activeReportTxn = MutableStateFlow("")
    val activeSuspectContact = MutableStateFlow("")
    val activeComplaintNumber = MutableStateFlow("")

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.seedInitialDataIfEmpty()
                scanDeviceApps()
                checkPayeeLedgerAndEvaluate()
            } catch (e: Exception) {
                Log.e("SatarkPay", "Startup initialization failed safely", e)
            }
        }
    }

    fun scanDeviceApps() {
        viewModelScope.launch {
            isScanningApps.value = true
            try {
                val apps = withContext(Dispatchers.IO) {
                    AppSecurityScanner.scanInstalledApplications(getApplication())
                }
                val summary = AppSecurityScanner.computeAuditSummary(apps)
                scannedApps.value = apps
                permissionSummary.value = summary

                if (summary.highRiskAppsCount > 0) {
                    speakText("Alert: High-risk remote control application detected on device. Please inspect.")
                }
            } catch (e: Exception) {
                Log.e("SatarkPay", "App security scan failed gracefully", e)
            } finally {
                isScanningApps.value = false
            }
        }
    }

    fun uninstallApp(packageName: String) {
        AppSecurityScanner.requestAppUninstall(getApplication(), packageName)
        // Optimistically remove from list if user triggers uninstall
        val updated = scannedApps.value.filter { it.packageName != packageName }
        scannedApps.value = updated
        permissionSummary.value = AppSecurityScanner.computeAuditSummary(updated)
        speakText("ऐप हटाने का अनुरोध भेजा गया।")
    }

    fun openAppSettings(packageName: String) {
        AppSecurityScanner.openAppDetailsSettings(getApplication(), packageName)
    }

    // Navigation
    fun navigateTo(screen: SatarkScreen) {
        if (_currentScreen.value != screen) {
            _screenHistory.add(_currentScreen.value)
            _currentScreen.value = screen
        }
    }

    fun navigateBack(): Boolean {
        if (_screenHistory.isNotEmpty()) {
            val previous = _screenHistory.removeAt(_screenHistory.size - 1)
            _currentScreen.value = previous
            return true
        }
        if (_currentScreen.value != SatarkScreen.HOME) {
            _currentScreen.value = SatarkScreen.HOME
            return true
        }
        return false
    }

    // Toggles
    fun toggleGuard() {
        guardOn.value = !guardOn.value
    }

    fun toggleVoice() {
        voiceHindiOn.value = !voiceHindiOn.value
        if (!voiceHindiOn.value) {
            ttsManager.stop()
        }
    }

    fun toggleSenior() {
        seniorModeOn.value = !seniorModeOn.value
    }

    fun toggleMask() {
        maskPiiOn.value = !maskPiiOn.value
    }

    fun speakText(text: String) {
        if (voiceHindiOn.value) {
            ttsManager.speak(text, isHindiPreferred = true)
        }
    }

    // --- M1: Chat-Before-Pay Actions ---
    fun setContactSaved(saved: Boolean) {
        isContactSaved.value = saved
    }

    fun setChatDwell(minutes: Int) {
        chatDwellMinutes.value = minutes
    }

    fun getFrictionTier(): String {
        val saved = isContactSaved.value
        val dwell = chatDwellMinutes.value
        return when {
            saved && dwell < 8 -> "T1: Fast Path (1 min check / call confirm)"
            saved && dwell >= 8 -> "T1: Notification (3 min + 3 Sawal)"
            !saved && dwell < 8 -> "T2: Cooling (8 min guided friction)"
            else -> "T3: Hold + Human Analyst Callback (<= 5 min)"
        }
    }

    fun startCoolingTimer() {
        isCoolingActive.value = true
        coolingTimerSeconds.value = 480
        coolingJob?.cancel()
        coolingJob = viewModelScope.launch {
            while (coolingTimerSeconds.value > 0 && isCoolingActive.value) {
                delay(1000)
                coolingTimerSeconds.value -= 1
            }
            isCoolingActive.value = false
        }
    }

    fun cancelPayment() {
        coolingJob?.cancel()
        isCoolingActive.value = false
        speakText("भुगतान रद्द कर दिया गया है। आप सुरक्षित हैं।")
        navigateTo(SatarkScreen.HOME)
    }

    // --- M2: Screenshot Radar Actions ---
    fun simulateAddScreenshot(payeeUpi: String = "7349123456@ptaxis", domain: String = "qr-pay.top", amount: Long = 3000) {
        viewModelScope.launch {
            val hash = SatarkRepository.computeSha256("img_${System.currentTimeMillis()}_$amount")
            val scan = ScreenshotScanEntity(
                filename = "screenshot_${System.currentTimeMillis()}.png",
                sourceDomain = domain,
                payeeUpi = payeeUpi,
                amount = amount,
                riskLevel = "L4_FAKE",
                isBurst = true,
                sha256Hash = hash
            )
            repository.insertScan(scan)
            burstScreenshotsCount.value += 1
            repeatPayeeCount.value += 1
            recentPayeeUpi.value = payeeUpi
        }
    }

    // --- M3: Domain Trust Actions ---
    fun analyzeCurrentDomain(url: String) {
        domainInput.value = url
        val result = RuleEngine.analyzeDomain(url)
        domainAnalysisResult.value = result
    }

    // --- M4: Sanchalak Chat & Scam Analysis Actions ---
    fun sendUserChatMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        // 1. Client-side PII Redaction (R28)
        val redaction = RuleEngine.redactPII(trimmed)
        clientRedactionCount.value += redaction.itemsRedactedCount

        // 2. Deterministic local rule screen; no trained classifier is used.
        val deterministicResult = RuleEngine.analyzeText(trimmed)
        if (deterministicResult.isConversationalGreeting) {
            lastVerdict.value = null // Clear any prior scam popup card on greetings!
        } else {
            lastVerdict.value = deterministicResult
            speakText(deterministicResult.hindiVoiceSummary)
        }

        // Record in check history
        viewModelScope.launch {
            repository.insertHistory(
                CheckHistoryEntity(
                    checkType = "SANCHALAK",
                    summary = redaction.redactedText.take(50),
                    verdictBucket = deterministicResult.bucket.name,
                    details = deterministicResult.matchedRuleTitle
                )
            )
        }

        // Add user message to conversation list
        val displayUserText = if (maskPiiOn.value) redaction.redactedText else trimmed
        val previousMessages = chatMessages.value
        val currentList = previousMessages.toMutableList()
        currentList.add(ChatMessage(sender = "user", text = displayUserText))
        chatMessages.value = currentList

        // 3. Cloud analysis runs only after an explicit, in-memory opt-in.
        viewModelScope.launch {
            if (!enableGeminiCloud.value) {
                val reply = if (deterministicResult.isConversationalGreeting) {
                    "On-device rule check only; Gemini cloud analysis is off. Paste a message or recipient details to screen for known patterns. This is not verification or a safety guarantee."
                } else {
                    "On-device rule check only; Gemini cloud analysis is off.\n\n" +
                        "Screening: ${deterministicResult.bucket.name}\n" +
                        "Rule: ${deterministicResult.matchedRuleTitle}\n\n" +
                        "• ${deterministicResult.reasons.joinToString("\n• ")}\n\n" +
                        "Do not: ${deterministicResult.matKaro}\n\n" +
                        "Next steps:\n• ${deterministicResult.karo.joinToString("\n• ")}\n\n" +
                        "This check cannot verify a sender, recipient, transaction, or report."
                }
                chatMessages.value = chatMessages.value + ChatMessage(sender = "model", text = reply)
                return@launch
            }

            isChatLoading.value = true

            val modelToUse = when {
                enableHighThinking.value -> "gemini-3.1-pro-preview"
                selectedModel.value == "gemini-3.1-flash-lite-preview" -> "gemini-3.1-flash-lite-preview"
                else -> "gemini-3.5-flash"
            }

            val result = GeminiService.sendChatMessage(
                history = previousMessages,
                userMessage = displayUserText,
                explicitConsent = enableGeminiCloud.value,
                modelName = modelToUse,
                enableHighThinking = enableHighThinking.value,
                useGoogleSearch = enableSearchGrounding.value,
                useGoogleMaps = enableMapsGrounding.value
            )

            isChatLoading.value = false
            val response = result.getOrNull() ?: ChatMessage(
                sender = "model",
                text = "Gemini did not return a response. The on-device rule screen remains available; this is not a verification result."
            )
            chatMessages.value = chatMessages.value + response
        }
    }

    fun dismissVerdict() {
        lastVerdict.value = null
    }

    // v3 privacy rule (RAKSHAM PS 02): SatarkPay never records or uploads audio.
    // The old mic -> cloud transcription path was removed; the mic button is a no-op.
    fun toggleAudioRecording() {
        isAudioRecording.value = false
    }

    // --- M5: Wallet Mandate Audit Actions ---
    fun revokeMandate(id: Long) {
        viewModelScope.launch {
            repository.revokeMandate(id)
            speakText("ऑटो-पे मैंडेट रद्द कर दिया गया है।")
        }
    }

    // --- M6: Intel Feed Actions ---
    fun approveIntelPattern(id: Long) {
        viewModelScope.launch {
            repository.approveIntel(id)
        }
    }

    fun rejectIntelPattern(id: Long) {
        viewModelScope.launch {
            repository.rejectIntel(id)
        }
    }

    // --- M7 & R38: Emergency Fraud Actions ---
    private fun startEmergencyClock() {
        emergencyClockJob?.cancel()
        emergencyClockJob = viewModelScope.launch {
            while (isEmergencyClockRunning.value) {
                delay(1000)
                goldenHourSeconds.value += 1
            }
        }
    }

    fun markEmailSent() {
        stepEmailSent.value = true
        speakText("साइबर सेल को ईमेल भेज दिया गया है।")
    }

    fun markCallHelplineDone() {
        stepCallHelplineDone.value = true
        speakText("1930 हेल्पलाइन पर कॉल दर्ज कर दी गई है।")
    }

    fun markStopPaymentDone() {
        stepStopPaymentDone.value = true
        speakText("बैंक में भुगतान रोकने का अनुरोध भेज दिया गया है।")
    }

    fun markFamilyAlertSent() {
        stepFamilyAlertSent.value = true
        speakText("परिवार को अलर्ट संदेश भेज दिया गया है।")
    }

    fun confirmFraudAndTriggerEmergency(amount: Long = 5000, upi: String = "7349123456@ptaxis") {
        activeReportAmount.value = amount
        activeReportUpi.value = upi
        goldenHourSeconds.value = 0
        stepEmailSent.value = false
        stepCallHelplineDone.value = false
        stepStopPaymentDone.value = false

        viewModelScope.launch {
            val report = ScamReportEntity(
                title = "UPI Fraud ₹$amount via $upi",
                amount = amount,
                upiId = upi,
                utrNumber = activeReportUtr.value,
                txnId = activeReportTxn.value,
                suspectContact = activeSuspectContact.value,
                status = "CONFIRMED",
                complaintNumber = activeComplaintNumber.value,
                evidenceHashes = "SHA256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
            )
            repository.insertReport(report)
        }

        speakText("तुरंत 1930 पर कॉल कीजिए। ट्रांज़ैक्शन आईडी और यूटीआर सामने रखिए।")
        navigateTo(SatarkScreen.EMERGENCY_CONFIRM)
    }

    // --- SafePay Pre-Payment Broker Actions ---
    fun setSafePayUpi(upi: String) {
        safePayUpi.value = upi.trim()
        safePayQrWarning.value = null
        safePayHandoffStatus.value = ""
        checkPayeeLedgerAndEvaluate()
    }

    fun setSafePayName(name: String) {
        safePayName.value = name
        evaluateSafePay()
    }

    fun setSafePayAmount(amount: Long) {
        safePayAmount.value = amount
        evaluateSafePay()
    }

    fun setSafePayChannel(channel: PaymentSourceChannel) {
        safePayChannel.value = channel
        evaluateSafePay()
    }

    fun toggleSafePayActiveCall() {
        safePayActiveCall.value = !safePayActiveCall.value
        evaluateSafePay()
    }

    fun setSafePaySnippet(snippet: String) {
        safePaySnippet.value = snippet
        evaluateSafePay()
    }

    fun checkPayeeLedgerAndEvaluate() {
        viewModelScope.launch {
            val clean = safePayUpi.value.lowercase().trim()
            val payee = if (clean.isNotBlank()) repository.getPayee(clean) else null
            if (payee != null) {
                val providerConfirmed = payee.provenance == DataProvenance.PROVIDER_CONFIRMED && payee.paymentCount > 0
                safePayIsFirstTime.value = !providerConfirmed
                safePayTxnCount.value = if (providerConfirmed) payee.paymentCount else 0
                safePayTrusted.value = payee.isUserMarkedKnown
                if (safePayName.value.isBlank() && payee.payeeName.isNotBlank()) {
                    safePayName.value = payee.payeeName
                }
            } else {
                safePayIsFirstTime.value = true
                safePayTxnCount.value = 0
                safePayTrusted.value = false
            }
            evaluateSafePay()
        }
    }

    fun evaluateSafePay() {
        val hasRat = scannedApps.value.any { it.riskLevel == SensitiveRiskLevel.HIGH_RISK }
        val eval = UnifiedAttackChainEngine.evaluate(
            payeeUpi = safePayUpi.value,
            payeeName = safePayName.value,
            amount = safePayAmount.value,
            isFirstTimePayee = safePayIsFirstTime.value,
            knownPayeeTxnCount = safePayTxnCount.value,
            isUserMarkedKnown = safePayTrusted.value,
            sourceChannel = safePayChannel.value,
            isActiveCall = safePayActiveCall.value,
            chatTextSnippet = safePaySnippet.value,
            hasRatOrAccessibilityTool = hasRat,
            highRiskAppsCount = permissionSummary.value.highRiskAppsCount
        )
        safePayEvaluation.value = eval

        // THEHRO: same inputs as metadata only (the chat snippet is NOT passed in)
        val probe = CallStateProbe.read(getApplication())
        thehroDecision.value = thehro.decide(
            PaymentSession(
                callActive = safePayActiveCall.value || probe.inCall,
                callerInContacts = safePayChannel.value == PaymentSourceChannel.SAVED_CONTACT,
                callVideoOrVoip = probe.voipOrVideo,
                screenShare = hasRat,
                payeeNew = safePayIsFirstTime.value,
                payeeSaved = safePayTxnCount.value >= 3,
                amount = safePayAmount.value.toDouble(),
                baselineP95 = 5000.0, // TODO finale: user's own p95 from the local payee ledger
            ),
            attentionBudget,
        )
    }

    fun loadSafePayPreset(
        upi: String,
        name: String,
        amount: Long,
        channel: PaymentSourceChannel,
        activeCall: Boolean,
        snippet: String
    ) {
        safePayUpi.value = upi
        safePayName.value = name
        safePayAmount.value = amount
        safePayChannel.value = channel
        safePayActiveCall.value = activeCall
        safePaySnippet.value = snippet
        checkPayeeLedgerAndEvaluate()
    }

    fun onQrScannedResult(parsed: com.example.util.ParsedUpiData) {
        safePayHandoffStatus.value = ""
        if (!parsed.isValidUpi || parsed.upiId.isBlank()) {
            safePayQrWarning.value = parsed.errorMessage ?: "QR did not contain a valid UPI recipient; no details were imported."
            navigateTo(SatarkScreen.SAFEPAY)
            return
        }
        safePayUpi.value = parsed.upiId
        if (parsed.payeeName.isNotBlank()) {
            safePayName.value = parsed.payeeName
        }
        if (parsed.amount != null && parsed.amount > 0) {
            safePayAmount.value = parsed.amount
        }
        safePayChannel.value = PaymentSourceChannel.UNVERIFIED_QR
        safePayQrWarning.value = "QR contents are unverified. Match the recipient name and amount in your UPI app before approving."
        checkPayeeLedgerAndEvaluate()
        navigateTo(SatarkScreen.SAFEPAY)
    }

    fun markCurrentPayeeKnownLocally() {
        viewModelScope.launch {
            repository.markPayeeKnownLocally(safePayUpi.value, safePayName.value)
            safePayTrusted.value = true
            evaluateSafePay()
            speakText("यह केवल इस डिवाइस पर ज्ञात के रूप में चिह्नित है; पहचान या भुगतान सत्यापित नहीं है।")
        }
    }

    fun executeSafePayment(context: android.content.Context) {
        val eval = safePayEvaluation.value
        if (eval?.blockPayment == true) {
            safePayHandoffStatus.value = "SatarkPay blocked this UPI handoff based on its local risk check. No payment was initiated."
            return
        }
        if (!com.example.util.UpiQrParser.isValidVpa(safePayUpi.value) || safePayAmount.value <= 0L) {
            safePayHandoffStatus.value = "Enter a valid recipient VPA and a positive whole-rupee amount."
            return
        }

        try {
            val upiUri = android.net.Uri.Builder()
                .scheme("upi")
                .authority("pay")
                .appendQueryParameter("pa", safePayUpi.value.trim())
                .apply { if (safePayName.value.isNotBlank()) appendQueryParameter("pn", safePayName.value) }
                .appendQueryParameter("am", safePayAmount.value.toString())
                .appendQueryParameter("cu", "INR")
                .build()
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, upiUri).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val chooser = android.content.Intent.createChooser(intent, "Pay via UPI App").apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(chooser)
            safePayHandoffStatus.value = "UPI chooser opened. SatarkPay cannot tell whether you paid or whether it succeeded; check your UPI/bank app."
        } catch (_: Exception) {
            safePayHandoffStatus.value = "SatarkPay could not open the UPI chooser. No payment status is available."
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
        coolingJob?.cancel()
        emergencyClockJob?.cancel()
    }
}
