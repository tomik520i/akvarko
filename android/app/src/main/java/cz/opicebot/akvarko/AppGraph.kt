package cz.opicebot.akvarko

import android.content.Context
import cz.opicebot.akvarko.data.Api
import cz.opicebot.akvarko.data.SettingsStore
import cz.opicebot.akvarko.data.SpeciesRepository
import cz.opicebot.akvarko.data.db.AppDatabase

/** Jednoduchý „DI kontejner“ – jedna instance všeho pro celou appku. */
object AppGraph {
    @Volatile private var initialized = false

    lateinit var db: AppDatabase
        private set
    lateinit var species: SpeciesRepository
        private set
    lateinit var settings: SettingsStore
        private set
    lateinit var api: Api
        private set
    lateinit var appContext: Context
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            appContext = app
            db = AppDatabase.create(app)
            species = SpeciesRepository(app)
            settings = SettingsStore(app)
            api = Api(settings)
            cz.opicebot.akvarko.data.TankShare.init(app)
            initialized = true
        }
    }

    val dao get() = db.dao()
}
