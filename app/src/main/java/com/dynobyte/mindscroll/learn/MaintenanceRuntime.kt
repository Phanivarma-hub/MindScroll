package com.dynobyte.mindscroll.learn

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager

/**
 * The only bridge from the always-on CollectionService to the learning loop.
 *
 * The accessibility service owns the model objects; the collection tick only asks the
 * attached trainer to consider a nightly refit. Battery charging and platform idle are
 * checked here so the caller stays a two-line platform hook.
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

    fun onCollectionTick(context: Context) {
        val active = trainer ?: return
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return
        if (!power.isDeviceIdleMode) return
        if (!battery.isCharging) return
        active.requestNightly()
    }
}
