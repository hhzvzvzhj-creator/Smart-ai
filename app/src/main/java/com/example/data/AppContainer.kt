package com.example.data

import android.content.Context
import com.example.data.ai.AiRepository
import com.example.data.ai.FirebaseAiRepository
import com.example.data.firebase.CloudSyncRepository
import com.example.data.local.SmartAiDatabase
import com.example.data.local.UserPreferences
import com.example.data.remote.NewsService
import com.example.data.remote.WeatherService
import com.example.data.voice.VoiceAssistantManager
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val database: SmartAiDatabase by lazy {
        SmartAiDatabase.getInstance(appContext)
    }

    val dao by lazy { database.dao() }

    val preferences: UserPreferences by lazy {
        UserPreferences(appContext)
    }

    val weatherService: WeatherService by lazy {
        WeatherService(okHttpClient)
    }

    val newsService: NewsService by lazy {
        NewsService(okHttpClient)
    }

    // Wired to live Gemini AI via Firebase AI Logic (no API key required).
    val aiRepository: AiRepository by lazy {
        FirebaseAiRepository()
    }

    // Wired to provisioned named Cloud Firestore database for authenticated sync.
    val cloudSyncRepository: CloudSyncRepository by lazy {
        CloudSyncRepository(appContext)
    }

    val voiceManager: VoiceAssistantManager by lazy {
        VoiceAssistantManager(appContext)
    }
}
