package dev.ansung.dino

import android.app.Application
import androidx.room.Room
import dev.ansung.dino.data.local.AppDatabase
import dev.ansung.dino.engine.InferenceRunner
import dev.ansung.dino.engine.NanoEngineImpl

class DinoApplication : Application() {
    val engine: NanoEngineImpl by lazy { NanoEngineImpl() }

    val inferenceRunner: InferenceRunner by lazy {
        InferenceRunner(engine, database.fossilDao(), database.followUpDao())
    }

    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "dino_database"
        ).addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6).build()
    }
}
