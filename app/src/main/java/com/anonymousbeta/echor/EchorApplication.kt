
package com.anonymousbeta.echor

import android.app.Application
import com.anonymousbeta.echor.network.EchorConnectionRepository

class EchorApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        EchorConnectionRepository.initialize(
            applicationContext
        )
    }
}
