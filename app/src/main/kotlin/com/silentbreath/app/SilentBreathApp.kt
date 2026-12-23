package com.silentbreath.app

import android.app.Application
import com.silentbreath.app.audio.MetronomeEngine
import com.silentbreath.app.audio.SessionController
import com.silentbreath.app.audio.SoundCacheManager
import com.silentbreath.app.audio.SoundEngine
import com.silentbreath.app.data.CustomPracticeRepository
import com.silentbreath.app.data.SoundSettingsRepository
import com.silentbreath.app.data.VisualSettingsRepository

class SilentBreathApp : Application() {

    lateinit var soundCacheManager: SoundCacheManager
        private set

    lateinit var soundSettingsRepository: SoundSettingsRepository
        private set

    lateinit var visualSettingsRepository: VisualSettingsRepository
        private set

    lateinit var customPracticeRepository: CustomPracticeRepository
        private set

    lateinit var soundEngine: SoundEngine
        private set

    lateinit var metronomeEngine: MetronomeEngine
        private set

    lateinit var sessionController: SessionController
        private set

    override fun onCreate() {
        super.onCreate()
        soundCacheManager = SoundCacheManager(this)
        soundSettingsRepository = SoundSettingsRepository(this)
        visualSettingsRepository = VisualSettingsRepository(this)
        customPracticeRepository = CustomPracticeRepository(this)
        soundEngine = SoundEngine(this, soundCacheManager)
        metronomeEngine = MetronomeEngine()
        sessionController = SessionController(
            appContext = this,
            cacheManager = soundCacheManager,
            settingsRepository = soundSettingsRepository,
            visualSettingsRepository = visualSettingsRepository,
            customPracticeRepository = customPracticeRepository,
            soundEngine = soundEngine,
            metronomeEngine = metronomeEngine
        )
        soundCacheManager.ensurePreloaded()
    }
}
