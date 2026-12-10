package com.katami.app.di

import android.content.Context
import androidx.room.Room
import com.katami.app.data.local.AppDatabase
import com.katami.app.data.photo.PhotoStorage
import com.katami.app.data.repository.NodeRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "katami.db").build()
    }

    val nodes by lazy { NodeRepository(database.nodes()) }
    val photos by lazy { PhotoStorage(appContext) }
}
