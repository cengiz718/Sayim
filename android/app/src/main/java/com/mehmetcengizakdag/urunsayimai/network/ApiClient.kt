package com.mehmetcengizakdag.urunsayimai.network

import android.content.Context
import android.net.Uri
import com.google.gson.annotations.SerializedName
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import java.io.File
import java.util.concurrent.TimeUnit

interface ScanApi {
    @Multipart @POST("scan") suspend fun scan(@Part image: MultipartBody.Part): ScanResponse
}
data class ScanResponse(val total: Int, val counts: Map<String, Int>, @SerializedName("ocr_text") val ocrText: List<String>, val engine: String)

class ApiClient(baseUrl: String) {
    private val api: ScanApi = Retrofit.Builder().baseUrl(if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/")
        .client(OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS).build())
        .addConverterFactory(GsonConverterFactory.create()).build().create(ScanApi::class.java)

    suspend fun scan(context: Context, uri: Uri): ScanResponse {
        val temp = File.createTempFile("sayim_", ".jpg", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri).use { input -> requireNotNull(input) { "Fotoğraf okunamadı" }.copyTo(temp.outputStream()) }
            return api.scan(MultipartBody.Part.createFormData("image", temp.name, temp.asRequestBody("image/jpeg".toMediaType())))
        } finally { temp.delete() }
    }
}
