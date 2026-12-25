package com.toquetraduz.app

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class ToqueTraduzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
