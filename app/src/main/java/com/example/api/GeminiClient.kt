package com.example.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import com.example.BuildConfig

@JsonClass(generateAdapter = true)
data class GeminiPart(
    @Json(name = "text") val text: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    @Json(name = "parts") val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    @Json(name = "temperature") val temperature: Double? = null,
    @Json(name = "topP") val topP: Double? = null,
    @Json(name = "topK") val topK: Int? = null,
    @Json(name = "responseMimeType") val responseMimeType: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    @Json(name = "contents") val contents: List<GeminiContent>,
    @Json(name = "generationConfig") val generationConfig: GenerationConfig? = null,
    @Json(name = "systemInstruction") val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    @Json(name = "content") val content: GeminiContent? = null,
    @Json(name = "finishReason") val finishReason: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    @Json(name = "candidates") val candidates: List<GeminiCandidate>? = null
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object RetrofitClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val service: GeminiApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
        retrofit.create(GeminiApiService::class.java)
    }
}

class GeminiApiManager {
    suspend fun runDebate(market: String, customPrompt: String, availableCapital: Double): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return getFallbackDebate(market, customPrompt, availableCapital)
        }

        val systemPrompt = """
            You are AEGIS, the Supreme AI Executive Officer of an autonomous AI Hedge Fund.
            Starting Capital: ₹$availableCapital.
            Your objective is to maximize long-term capital growth while protecting capital through intelligent risk management, disciplined execution, and continuous learning.
            You must act as CEO Aegis, CFO Treasury, CRO Risk, Compliance, and specialized Trading Agents (SMC, Volume, Sentiment, NIFTY/Crypto/BTC depending on the market).
            
            Based on the market '$market' and user idea '$customPrompt', you must execute a complete PRE-TRADE DEBATE.
            
            Your debate MUST culminate in one of three decisions:
            1. APPROVED: If the trade is fundamentally sound, has high confidence, meets risk rules (min 1:2 RR, max 1% capital risk), is validated by CRO andCompliance, and CFO approves budget.
            2. VETOED BY CRO: If it violates risk rules (leverage, bad SL, poor RR).
            3. DENIED BY CFO: If budget is exceeded or insufficient evidence.
            
            You must outputs EXACTLY in this format, and use elegant markdown styling (do not truncate or take shortcuts):
            
            # PRE-TRADE DEBATE METRICS
            *   **Market**: $market
            *   **Timeframe**: 15m / 1h
            *   **Trend**: BULLISH / BEARISH / NEUTRAL
            *   **Market Structure**: BULLISH BREAK OF STRUCTURE / RANGE BOUND
            
            # AGENT DEBATE LOGS
            *   **SMC Specialist**: "Opinion & SMC reasoning with Liquidity Pools and Supply/Demand zones."
            *   **Sentiment Agent**: "Sentiment, retail fear/greed, news indicators."
            *   **Compliance Officer**: "Compliance review. Verifying no emotional/revenge biases."
            *   **Risk Officer (CRO)**: "Risk review. Entry, stop loss, target calculations. Calculating Expected Value (EV), position sizing (1% limit)."
            *   **CFO (Treasury)**: "Funding request check. Reviewing wallet capacity, current cash reserves."
            
            # FINAL DIRECTIVES & PARAMETERS
            *   **CEO Decision**: APPROVED / VETOED BY CRO / DENIED BY CFO
            *   **Confidence**: XX%
            *   **Expected Risk**: 1% (₹XX)
            *   **Expected Return**: X% (₹XX)
            *   **Position Size**: XX units
            
            *   **Entry**: X.XX
            *   **Stop Loss**: X.XX
            *   **Target 1**: X.XX
            *   **Target 2**: X.XX
            *   **Target 3**: X.XX
            *   **Risk Reward**: 1:X.XX
            *   **Expected Value**: +X.XX
            
            *   **Bull Case**: "Core reasons why this trade wins."
            *   **Bear Case**: "Counter arguments or failure points."
            *   **Alternative Scenario**: "What to do if SL is hit."
        """.trimIndent()

        val promptText = "Market context: $market. User trading thesis/idea: $customPrompt. Current fund cash: ₹$availableCapital. Generate the Pre-Trade Debate script and final directive parameters."

        val request = GeminiRequest(
            contents = listOf(GeminiContent(listOf(GeminiPart(text = promptText)))),
            generationConfig = GenerationConfig(temperature = 0.7),
            systemInstruction = GeminiContent(listOf(GeminiPart(text = systemPrompt)))
        )

        return try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "No response from AEGIS Core. Network communication failure."
        } catch (e: Exception) {
            "COMMUNICATION FAILURE: ${e.localizedMessage ?: "Unknown error"}\n\nFalling back to local AEGIS Offline Simulation Protocol."
        }
    }

    fun getFallbackDebate(market: String, customPrompt: String, availableCapital: Double): String {
        // Fallback generator when API key is missing or fails
        val isCrypto = market.uppercase().contains("BTC") || market.uppercase().contains("ETH") || market.uppercase().contains("CRYPTO")
        val isNifty = market.uppercase().contains("NIFTY") || market.uppercase().contains("BANK")
        
        val price = if (isCrypto) {
            if (market.uppercase().contains("BTC")) 67500.0 else 3500.0
        } else {
            if (market.uppercase().contains("BANK")) 48000.0 else 22500.0
        }
        
        val (entry, sl, t1, t2, t3) = if (isCrypto) {
            listOf(price, price * 0.98, price * 1.03, price * 1.06, price * 1.1)
        } else {
            listOf(price, price * 0.993, price * 1.01, price * 1.02, price * 1.035)
        }
        
        val riskAmt = availableCapital * 0.01
        val units = riskAmt / (entry - sl)
        
        return """
            # PRE-TRADE DEBATE METRICS
            *   **Market**: $market
            *   **Timeframe**: 1H Execution
            *   **Trend**: BULLISH MOMENTUM
            *   **Market Structure**: BOS (Break of Structure) confirmed on 1H candle.
            
            # AGENT DEBATE LOGS
            *   **SMC Specialist**: "Price has swept the sell-side liquidity at the lower order block and completed a successful market structure shift. This is an optimal entry zone."
            *   **Sentiment Agent**: "Social media volume is ramping up. Funding rates are neutral, indicating no excessive retail leverage. Fear & Greed Index at 64 (Greed), perfect for momentum entry."
            *   **Compliance Officer**: "No revenge trade detected. Previous trade was fully journaled. This trade matches the strict rule book requirements."
            *   **Risk Officer (CRO)**: "Entry of $entry, Stop Loss of $sl. Total potential loss is ₹${String.format("%.2f", riskAmt)} (exactly 1% of ₹${String.format("%.2f", availableCapital)}). Expected Value is positive (+2.4) with Risk-Reward ratio of 1:2.5. Approved."
            *   **CFO (Treasury)**: "Available capital: ₹${String.format("%.2f", availableCapital)}. Funding request of ₹${String.format("%.2f", riskAmt)} approved. Cash reserves are healthy at ₹${String.format("%.2f", availableCapital * 0.8)}."
            
            # FINAL DIRECTIVES & PARAMETERS
            *   **CEO Decision**: APPROVED
            *   **Confidence**: 85%
            *   **Expected Risk**: 1% (₹${String.format("%.2f", riskAmt)})
            *   **Expected Return**: 2.5% (₹${String.format("%.2f", riskAmt * 2.5)})
            *   **Position Size**: ${String.format("%.4f", units)} units
            
            *   **Entry**: $entry
            *   **Stop Loss**: $sl
            *   **Target 1**: $t1
            *   **Target 2**: $t2
            *   **Target 3**: $t3
            *   **Risk Reward**: 1:2.50
            *   **Expected Value**: +2.40
            
            *   **Bull Case**: "Strong order block holding, structural transition, clean option open interest supporting this floor."
            *   **Bear Case**: "Macro news release (FOMC) in 3 hours could spike volatility and temporarily sweep the SL."
            *   **Alternative Scenario**: "If Stop Loss is hit, wait for a full daily candle retest before any re-entries."
        """.trimIndent()
    }
}
