package com.example.network

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// --- Moshi Serializable Data Models ---

data class MoshiPart(
    @Json(name = "text") val text: String? = null
)

data class MoshiContent(
    @Json(name = "parts") val parts: List<MoshiPart>
)

data class MoshiGenerateRequest(
    @Json(name = "contents") val contents: List<MoshiContent>,
    @Json(name = "systemInstruction") val systemInstruction: MoshiContent? = null
)

data class MoshiCandidate(
    @Json(name = "content") val content: MoshiContent
)

data class MoshiGenerateResponse(
    @Json(name = "candidates") val candidates: List<MoshiCandidate>?
)

// --- Retrofit API Service ---

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: MoshiGenerateRequest
    ): MoshiGenerateResponse
}

// --- Retrofit Client Singleton ---

object RetrofitClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .build()

    val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }
}

// --- Gemini Content Provider class ---

object GeminiSafetyProvider {

    suspend fun getSafetyAssessment(prompt: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return "A.I. Companion offline: API Key is not configured in Secrets. Please advise your contact or use built-in safety resources."
        }

        val request = MoshiGenerateRequest(
            contents = listOf(
                MoshiContent(parts = listOf(MoshiPart(text = prompt)))
            ),
            systemInstruction = MoshiContent(
                parts = listOf(
                    MoshiPart(
                        text = "You are the 'SafeHer AI Co-Pilot', a supportive, extremely calm, and analytical artificial intelligence assistant built into a Women's Safety App. " +
                                "Your absolute highest-priority directive is to keep the user safe. " +
                                "If the user describes an active threat, emergency, or high-risk scenario, IMMEDIATELY tell them to press the large Red SOS Button to alert their emergency contacts and contact direct emergency services (911 / 112 / police). " +
                                "Otherwise, give helpful, actionable, clear, and comforting safety advice, de-escalation tips, route selection feedback, or traveling survival instructions. Keep your answers clear, supportive, highly practical, and under 150 words."
                    )
                )
            )
        )

        return try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "No safety assessment returned. Stay alert and contact help immediately if needed."
        } catch (e: Exception) {
            "Safety Co-Pilot error: ${e.localizedMessage ?: "Network issue"}. Please rely on local help contacts."
        }
    }
}
