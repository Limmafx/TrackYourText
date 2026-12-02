package com.example.ui

import android.content.Context
import com.example.data.local.StudioDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StudioRepository
import com.example.domain.LocalGeminiNanoEngine

class AppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val database: StudioDatabase = StudioDatabase.getInstance(appContext)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val studioRepository: StudioRepository = StudioRepository(
        context = appContext,
        scriptDao = database.scriptDao(),
        sessionDao = database.sessionDao()
    )
    val geminiNanoEngine: LocalGeminiNanoEngine = LocalGeminiNanoEngine()

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            return instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
        }
    }
}
