package cn.sonata.app

import android.app.Application
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.ServerStore

class SonataApp : Application() {
    override fun onCreate() {
        super.onCreate()
        store = ServerStore(this)
    }

    companion object {
        lateinit var store: ServerStore
            private set
    }
}