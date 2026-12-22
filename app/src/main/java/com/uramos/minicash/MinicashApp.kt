package com.uramos.minicash

import android.app.Application
import com.uramos.minicash.i18n.AppStrings

class MinicashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStrings.init(this)
    }
}
