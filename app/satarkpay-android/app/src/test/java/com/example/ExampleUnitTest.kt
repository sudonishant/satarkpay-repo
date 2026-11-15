package com.example

import com.example.engine.*
import com.example.data.model.DataProvenance
import com.example.data.model.PayeeLedgerEntity
import com.example.network.ChatMessage
import com.example.network.GeminiService
import com.example.util.UpiQrParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testPiiRedactionR28() {
        val input = "Pay 7349123456@ptaxis or call 9876543210 with OTP 123456"
        val result = RuleEngine.redactPII(input)
        assertTrue(result.itemsRedactedCount >= 2)
        assertFalse(result.redactedText.contains("9876543210"))
        assertTrue(result.redactedText.contains("••••••"))
    }

    @Test
    fun testBankWarningWordingDoesNotAuthenticateSender() {
        val text = "SBI Alert: Never share your OTP with anyone. Bank never calls asking for OTP or UPI PIN."
        val result = RuleEngine.analyzeText(text)
        assertEquals(VerdictBucket.PAUSE_NAHI_BATA, result.bucket)
        assertTrue(result.hasSafetyAdviceWording)
        assertTrue(result.matchedRuleTitle.contains("sender unverified"))
    }

    @Test
    fun testDigitalArrestF1ScamDetection() {
        val text = "This is CBI Mumbai. Your mobile is involved in money laundering case. Do not disconnect video call or you will be arrested."
        val result = RuleEngine.analyzeText(text)
        assertEquals(VerdictBucket.SCAM_LIKELY, result.bucket)
        assertEquals("F1", result.familyCode)
    }

    @Test
    fun testQrRefundTrapF4Detection() {
        val text = "Scan this QR code and enter UPI PIN to receive cashback reward"
        val result = RuleEngine.analyzeText(text)
        assertEquals(VerdictBucket.SCAM_LIKELY, result.bucket)
        assertEquals("F4", result.familyCode)
    }

    @Test
    fun testDomainTrustLadderM3() {
        val gov = RuleEngine.analyzeDomain("rbi.org.in")
        assertEquals(DomainTrustLevel.L1_VERIFIED_GOV_BANK, gov.trustLevel)

        val phishing = RuleEngine.analyzeDomain("qr-pay.top")
        assertEquals(DomainTrustLevel.L4_LOOKALIKE_FAKE, phishing.trustLevel)
        assertTrue(phishing.hasGatewayMismatch)
    }

    @Test
    fun testAppSecurityScannerSummary() {
        val testApps = listOf(
            InstalledAppPermissionInfo(
                packageName = "com.anydesk.anydeskandroid",
                appName = "AnyDesk",
                versionName = "1.0",
                isSystemApp = false,
                hasSmsPermission = false,
                hasLocationPermission = false,
                hasAccessibilityPermission = true,
                hasScreenOverlayPermission = true,
                hasNotificationPermission = false,
                hasCameraMicPermission = false,
                detectedSensitivePermissions = listOf(
                    SensitivePermissionType.ACCESSIBILITY,
                    SensitivePermissionType.SCREEN_OVERLAY
                ),
                sensitivePermissionsCount = 2,
                riskLevel = SensitiveRiskLevel.HIGH_RISK,
                riskSummary = "Remote Desktop Tool"
            ),
            InstalledAppPermissionInfo(
                packageName = "com.normal.app",
                appName = "Normal App",
                versionName = "1.0",
                isSystemApp = false,
                hasSmsPermission = true,
                hasLocationPermission = true,
                hasAccessibilityPermission = false,
                hasScreenOverlayPermission = false,
                hasNotificationPermission = false,
                hasCameraMicPermission = false,
                detectedSensitivePermissions = listOf(
                    SensitivePermissionType.SMS,
                    SensitivePermissionType.LOCATION
                ),
                sensitivePermissionsCount = 2,
                riskLevel = SensitiveRiskLevel.MEDIUM_RISK,
                riskSummary = "SMS & Location Access"
            )
        )

        val summary = AppSecurityScanner.computeAuditSummary(testApps)
        assertEquals(2, summary.totalAppsScanned)
        assertEquals(1, summary.appsWithAccessibilityCount)
        assertEquals(1, summary.appsWithSmsCount)
        assertEquals(1, summary.appsWithLocationCount)
        assertEquals(1, summary.appsWithOverlayCount)
        assertEquals(1, summary.highRiskAppsCount)
    }

    @Test
    fun testUnifiedAttackChainDigitalArrestBlocked() {
        val result = UnifiedAttackChainEngine.evaluate(
            payeeUpi = "cybercbi91@okhdfcbank",
            payeeName = "CBI Digital Account",
            amount = 25000L,
            isFirstTimePayee = true,
            knownPayeeTxnCount = 0,
            isUserMarkedKnown = false,
            sourceChannel = PaymentSourceChannel.WHATSAPP_UNSAVED,
            isActiveCall = true,
            chatTextSnippet = "Transfer security deposit immediately under CBI Mumbai arrest warrant",
            hasRatOrAccessibilityTool = false,
            highRiskAppsCount = 0
        )
        assertEquals(AttackChainRiskTier.CRITICAL_BLOCKED, result.riskTier)
        assertTrue(result.blockPayment)
        assertTrue(result.score >= 90)
        assertTrue(result.signals.any { it.provenance == "LIVE ON DEVICE" })
        assertTrue(result.signals.any { it.provenance == "PAYEE LEDGER" })
    }

    @Test
    fun testUnifiedAttackChainTelegramTaskScam() {
        val result = UnifiedAttackChainEngine.evaluate(
            payeeUpi = "prepaidtask@paytm",
            payeeName = "Telegram VIP Group",
            amount = 5000L,
            isFirstTimePayee = true,
            knownPayeeTxnCount = 0,
            isUserMarkedKnown = false,
            sourceChannel = PaymentSourceChannel.TELEGRAM,
            isActiveCall = false,
            chatTextSnippet = "Recharge ₹5,000 for YouTube VIP task bonus",
            hasRatOrAccessibilityTool = false,
            highRiskAppsCount = 0
        )
        assertEquals(AttackChainRiskTier.HIGH_RISK, result.riskTier)
        assertFalse(result.blockPayment)
        assertTrue(result.score >= 75)
    }

    @Test
    fun testUnifiedAttackChainKnownPayeeSafe() {
        val result = UnifiedAttackChainEngine.evaluate(
            payeeUpi = "sharma.kirana@icici",
            payeeName = "Sharma General Store",
            amount = 450L,
            isFirstTimePayee = false,
            knownPayeeTxnCount = 11,
            isUserMarkedKnown = true,
            sourceChannel = PaymentSourceChannel.DIRECT_SHOP_QR,
            isActiveCall = false,
            chatTextSnippet = "Groceries",
            hasRatOrAccessibilityTool = false,
            highRiskAppsCount = 0
        )
        assertEquals(AttackChainRiskTier.LOW_SAFE, result.riskTier)
        assertFalse(result.blockPayment)
        assertTrue(result.score <= 25)
    }

    @Test
    fun testRedactionCoversHistoryIdentifiersAndCredentials() {
        val raw = "Email john.smith@example.com; A/c 1234567890123; OTP 448291; API_KEY=secret-value"
        val result = RuleEngine.redactPII(raw)
        assertFalse(result.redactedText.contains("john.smith@example.com"))
        assertFalse(result.redactedText.contains("1234567890123"))
        assertFalse(result.redactedText.contains("448291"))
        assertFalse(result.redactedText.contains("secret-value"))
        assertTrue(result.itemsRedactedCount >= 4)
    }

    @Test
    fun testGeminiOutboundHistoryRedactsEveryTurnAndBoundsContext() {
        val history = listOf(
            ChatMessage(sender = "system", text = "Do not send system content"),
            ChatMessage(sender = "user", text = "My phone is 9876543210 and email test.user@example.com"),
            ChatMessage(sender = "model", text = "I saw UTR ABCD1234567890; please check locally.")
        )
        val current = "My bank account is 1234567890123; OTP 448291"
        val outbound = GeminiService.buildOutboundConversation(history, current)
        val serialized = outbound.joinToString("\n") { it.text }
        assertEquals(3, outbound.size)
        assertFalse(outbound.any { it.sender == "system" })
        assertFalse(serialized.contains("9876543210"))
        assertFalse(serialized.contains("test.user@example.com"))
        assertFalse(serialized.contains("ABCD1234567890"))
        assertFalse(serialized.contains("1234567890123"))
        assertFalse(serialized.contains("448291"))

        val repeated = history + ChatMessage(sender = "user", text = current)
        val noDuplicate = GeminiService.buildOutboundConversation(repeated, current)
        assertEquals(1, noDuplicate.count { it.sender == "user" && it.text.contains("[ACCOUNT REDACTED]") })
    }

    @Test
    fun testGeminiOutboundHistoryKeepsAtMostElevenPriorTurns() {
        val history = (1..20).map { ChatMessage(sender = if (it % 2 == 0) "user" else "model", text = "turn $it") }
        val outbound = GeminiService.buildOutboundConversation(history, "latest")
        assertEquals(12, outbound.size)
        assertEquals("latest", outbound.last().text)
    }

    @Test
    fun testGeminiCloudCallRequiresExplicitConsent() = runBlocking {
        val result = GeminiService.sendChatMessage(emptyList(), "hello")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("cloud sharing is off") == true)
    }

    @Test
    fun testQrParserAcceptsOnlyValidUpiAndDoesNotTruncateAmounts() {
        val valid = UpiQrParser.parse("upi://pay?pa=merchant%40okaxis&pn=Corner%20Shop&am=25&cu=INR")
        assertTrue(valid.isValidUpi)
        assertEquals("merchant@okaxis", valid.upiId)
        assertEquals("Corner Shop", valid.payeeName)
        assertEquals(25L, valid.amount)

        val arbitrary = UpiQrParser.parse("https://example.com/pay?pa=merchant@okaxis")
        assertFalse(arbitrary.isValidUpi)
        assertEquals("", arbitrary.upiId)

        val fractional = UpiQrParser.parse("upi://pay?pa=merchant%40okaxis&am=25.50&cu=INR")
        assertFalse(fractional.isValidUpi)
        assertNull(fractional.amount)

        val duplicate = UpiQrParser.parse("upi://pay?pa=merchant%40okaxis&pa=attacker%40ybl&am=25")
        assertFalse(duplicate.isValidUpi)
        assertNull(duplicate.amount)

        val wrongCurrency = UpiQrParser.parse("upi://pay?pa=merchant%40okaxis&am=25&cu=USD")
        assertFalse(wrongCurrency.isValidUpi)
    }

    @Test
    fun testNewLedgerRowsAreUnknownNotVerifiedHistory() {
        val payee = PayeeLedgerEntity(upiId = "merchant@okaxis")
        assertEquals(0, payee.paymentCount)
        assertEquals(DataProvenance.UNKNOWN_LEGACY, payee.provenance)
        assertFalse(payee.isUserMarkedKnown)
        assertNotEquals(DataProvenance.PROVIDER_CONFIRMED, payee.provenance)
    }

    @Test
    fun testUserKnownMarkDoesNotReduceRiskAndQrStaysUnverified() {
        fun evaluate(
            markedKnown: Boolean,
            channel: PaymentSourceChannel,
            firstTimePayee: Boolean = true
        ) =
            UnifiedAttackChainEngine.evaluate(
                payeeUpi = "merchant@okaxis",
                payeeName = "Sample Shop",
                amount = 1000L,
                isFirstTimePayee = firstTimePayee,
                knownPayeeTxnCount = if (firstTimePayee) 0 else 4,
                isUserMarkedKnown = markedKnown,
                sourceChannel = channel,
                isActiveCall = false
            )

        val unmarkedQr = evaluate(false, PaymentSourceChannel.UNVERIFIED_QR)
        val markedQr = evaluate(true, PaymentSourceChannel.UNVERIFIED_QR)
        val directContext = evaluate(false, PaymentSourceChannel.DIRECT_SHOP_QR)
        val providerHistoryQr = evaluate(true, PaymentSourceChannel.UNVERIFIED_QR, firstTimePayee = false)
        assertEquals(unmarkedQr.score, markedQr.score)
        assertEquals(unmarkedQr.riskTier, markedQr.riskTier)
        assertTrue(unmarkedQr.score > directContext.score)
        assertTrue(unmarkedQr.signals.any { it.title.lowercase().contains("not independently verified") })
        assertEquals(AttackChainRiskTier.CAUTION, providerHistoryQr.riskTier)
    }
}
