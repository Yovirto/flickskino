package io.github.yovirto.kinokino

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import android.os.Process
import io.github.yovirto.kinokino.di.AppContainer

class KinoKinoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (!isMainProcess()) {
            return
        }
        container.geckoManager.initializeRuntime()
    }

    private fun isMainProcess(): Boolean {
        val currentProcess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            val pid = Process.myPid()
            val manager = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
            manager?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
        }
        return currentProcess.isNullOrEmpty() || currentProcess == packageName
    }
}
