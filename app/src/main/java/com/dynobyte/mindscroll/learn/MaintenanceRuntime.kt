package com.dynobyte.mindscroll.learn

import android.content.Context
import android.os.BatteryManager

/**
 * Lightweight bridge from natural lifecycle events (screen off / app resume) to [ModelTrainer].
 */
object MaintenanceRuntime {

    @Volatile
    private var trainer: ModelTrainer? = null

    fun attach(trainer: ModelTrainer) {
        this.trainer = trainer
    }

    fun detach(trainer: ModelTrainer) {
        if (this.trainer === trainer) this.trainer = null
    }

    fun maybeRunNightly(context: Context) {
        val active = trainer ?: return
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return
        if (!battery.isCharging) return
        active.requestNightly()
    }
}
