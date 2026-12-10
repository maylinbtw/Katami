package com.katami.app

import android.app.Application
import com.katami.app.di.AppContainer

class KatamiApplication : Application() {
    val container by lazy { AppContainer(this) }
}
