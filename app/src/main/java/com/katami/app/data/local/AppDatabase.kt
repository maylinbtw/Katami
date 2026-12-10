package com.katami.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Node

@Database(entities = [Node::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun nodes(): NodeDao
}
