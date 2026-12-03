package com.yusufmawj.backgroundmedia.sample

import android.app.Application
import com.yusufmawj.backgroundmedia.MediaEngine

class SampleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MediaEngine.initialize(this)
    }
}
