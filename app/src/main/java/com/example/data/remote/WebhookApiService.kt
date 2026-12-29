package com.example.data.remote

import com.example.data.model.LocalApiAuthType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface WebhookApiService {
    @POST
    suspend fun sendLocalWhatsAppText(
        @Url fullUrl: String,
        @Header("X-Api-Key") xApiKey: String?,
        @Header("Authorization") authorization: String?,
        @Body payload: WhatsAppWebhookPayload
    ): Response<ResponseBody>
}

object WebhookClientFactory {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(18, TimeUnit.SECONDS)
            .addInterceptor(logger)
            .build()
    }

    val apiService: WebhookApiService by lazy {
        Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WebhookApiService::class.java)
    }

    fun isValidEndpointUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        return (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)) &&
            trimmed.length > 10
    }

    fun resolveAuthHeaders(
        rawKey: String,
        authType: LocalApiAuthType
    ): Pair<String?, String?> {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return null to null
        return when (authType) {
            LocalApiAuthType.X_API_KEY -> trimmed to null
            LocalApiAuthType.BEARER_TOKEN -> {
                val bearer = if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
                    trimmed
                } else {
                    "Bearer $trimmed"
                }
                null to bearer
            }
        }
    }

    fun toPrettyJson(payload: WhatsAppWebhookPayload): String {
        return moshi.adapter(WhatsAppWebhookPayload::class.java)
            .indent("  ")
            .toJson(payload)
    }
}
