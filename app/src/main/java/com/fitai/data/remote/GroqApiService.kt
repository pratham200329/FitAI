package com.fitai.data.remote

import com.fitai.data.remote.model.GroqRequest
import com.fitai.data.remote.model.GroqResponse
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming

interface GroqApiService {
    @POST("chat/completions")
    suspend fun getChatCompletion(
        @Header("Authorization") authorization: String,
        @Body request: GroqRequest
    ): Response<GroqResponse>

    @Streaming
    @POST("chat/completions")
    fun getChatCompletionStream(
        @Header("Authorization") authorization: String,
        @Body request: GroqRequest
    ): Call<ResponseBody>
}
