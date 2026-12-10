package vn.hp.anhthe

import android.app.Application
import vn.hp.anhthe.engine.ErrorLog

class AnhTheApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ErrorLog.install(this)
        vn.hp.anhthe.engine.Specs.init(this)
    }
}
