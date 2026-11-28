package com.jesus.audioclean

import android.app.Application
import com.jesus.audioclean.data.repository.MusicRepository

class AudioCleanApplication : Application() {
    val musicRepository: MusicRepository by lazy { MusicRepository(this) }
}
