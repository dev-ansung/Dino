package dev.ansung.dino

import android.app.Application
import androidx.room.Room
import dev.ansung.dino.data.local.AppDatabase

class DinoApplication : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "dino_database"
        ).build()
    }
}
