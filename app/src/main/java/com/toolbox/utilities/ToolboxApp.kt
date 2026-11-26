package com.toolbox.utilities

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class ToolboxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        // Drop yesterday's temporary input/output files without blocking startup.
        Thread { runCatching { com.toolbox.utilities.util.FileUtils.purgeStaleCache(applicationContext) } }.start()
    }
}
