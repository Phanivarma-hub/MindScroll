package com.dynobyte.mindscroll.logo

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand

private const val TAG = "MS_ICON"

class AndroidIconComponentSwitcher(context: Context) : IconComponentSwitcher {

    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager
    private val pkg: String = appContext.packageName

    override fun currentAlias(): AliasSnapshot {
        val enabledBands = MindyMoodBand.entries.filter { band ->
            val component = ComponentName(pkg, DynamicIconAliases.classNameFor(band))
            val state = try {
                pm.getComponentEnabledSetting(component)
            } catch (t: Throwable) {
                DebugLog.e(TAG, "Failed reading component state for ${band.name}", t)
                return AliasSnapshot.Invalid
            }
            isAliasEnabled(band, state)
        }
        return if (enabledBands.size == 1) {
            AliasSnapshot.Single(enabledBands.first())
        } else {
            AliasSnapshot.Invalid
        }
    }

    override fun applyAlias(target: MindyMoodBand): Boolean {
        val targetComponent = ComponentName(pkg, DynamicIconAliases.classNameFor(target))
        try {
            // Enable the target alias FIRST so the launcher never sees zero active launcher components.
            val currentTargetState = pm.getComponentEnabledSetting(targetComponent)
            if (currentTargetState != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (t: Throwable) {
            DebugLog.e(TAG, "Failed enabling launcher alias for ${target.name}", t)
            return false
        }

        MindyMoodBand.entries
            .filter { it != target }
            .forEach { other ->
                val otherComponent = ComponentName(pkg, DynamicIconAliases.classNameFor(other))
                try {
                    val state = pm.getComponentEnabledSetting(otherComponent)
                    if (state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            otherComponent,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                } catch (t: Throwable) {
                    DebugLog.e(TAG, "Failed disabling launcher alias for ${other.name}", t)
                }
            }

        DebugLog.i(TAG, "ICON_SWITCH band=${target.name} alias=${DynamicIconAliases.classNameFor(target)}")
        return true
    }

    companion object {
        /**
         * Manifest declares `.icon.Chill` enabled by default and all other aliases disabled,
         * so `COMPONENT_ENABLED_STATE_DEFAULT` resolves to enabled only for `CHILL`.
         */
        internal fun isAliasEnabled(band: MindyMoodBand, componentState: Int): Boolean =
            when (componentState) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> band == MindyMoodBand.CHILL
                else -> false
            }
    }
}
