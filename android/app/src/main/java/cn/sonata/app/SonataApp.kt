package cn.sonata.app

import android.app.Application
import cn.sonata.app.data.QueueStore
import cn.sonata.app.data.ServerStore

class SonataApp : Application() {
    override fun onCreate() {
        super.onCreate()
        store = ServerStore(this)
        queueStore = QueueStore(this)
    }

    companion object {
        lateinit var store: ServerStore
            private set
        lateinit var queueStore: QueueStore
            private set
    }
}