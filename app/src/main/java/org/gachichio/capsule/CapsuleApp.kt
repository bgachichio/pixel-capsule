package org.gachichio.capsule

import android.app.Application
import org.gachichio.capsule.engine.Engine

class CapsuleApp : Application() {
    override fun onCreate() { super.onCreate(); Engine.init(this) }
}
