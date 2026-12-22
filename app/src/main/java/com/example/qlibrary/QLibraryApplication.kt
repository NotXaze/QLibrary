package com.example.qlibrary

import android.app.Application
import com.example.qlibrary.di.AppContainer

class QLibraryApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(this) }
}
