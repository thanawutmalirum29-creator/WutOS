package com.android.systemui.wutos

import android.app.ActivityManager.RunningTaskInfo
import android.content.res.Resources
import android.view.Display
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.DozeStateModel
import com.android.systemui.keyguard.shared.model.Edge
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.power.shared.model.WakefulnessState
import com.android.systemui.qs.QSHost
import com.android.systemui.res.R
import com.android.systemui.scene.shared.model.Scenes
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.shade.domain.interactor.ShadeInteractor
import com.android.systemui.shared.system.ActivityManagerWrapper
import com.android.systemui.shared.system.TaskStackChangeListener
import com.android.systemui.shared.system.TaskStackChangeListeners
import com.android.systemui.statusbar.policy.BatteryController
import com.android.systemui.wutos.DisplayController.Doze
import com.android.systemui.wutos.DisplayController.Entry
import com.android.systemui.wutos.DisplayController.Power
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import java.io.PrintWriter
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Module
interface WutDisplayModule {
    @Binds
    @IntoMap
    @ClassKey(WutDisplayStartable::class)
    fun bindWutDisplay(startable: WutDisplayStartable): CoreStartable
}

/** A process-lifetime observer on the userdebug reference phone. No app names or auth data. */
@SysUISingleton
class WutDisplayStartable @Inject constructor(
    @Application private val scope: CoroutineScope,
    private val power: PowerInteractor,
    private val keyguard: KeyguardInteractor,
    private val transitions: KeyguardTransitionInteractor,
    private val battery: BatteryController,
    private val shade: ShadeInteractor,
    @param:ShadeDisplayAware private val resources: Resources,
) : CoreStartable {
    private val display = DisplayController()
    private data class Battery(val charging: Boolean, val level: Int)

    // Keep each pair from a single callback. -1 means no reading has arrived yet.
    private val batteryState = MutableStateFlow(Battery(false, -1))
    private val home = MutableStateFlow(false)

    override fun start() {
        battery.addCallback(object : BatteryController.BatteryStateChangeCallback {
            override fun onBatteryLevelChanged(level: Int, pluggedIn: Boolean, isCharging: Boolean) {
                batteryState.value = Battery(isCharging, level)
            }
        })
        // Keep just the activity type. Never request task lists, snapshots or app identities.
        TaskStackChangeListeners.getInstance().registerTaskStackListener(
            object : TaskStackChangeListener {
                override fun onTaskMovedToFront(task: RunningTaskInfo) {
                    if (task.displayId == Display.DEFAULT_DISPLAY) {
                        home.value = ActivityManagerWrapper.isHomeTask(task)
                    }
                }
            }
        )
    }

    override fun onBootCompleted() {
        scope.launch {
            // Supply both scene-container and legacy transition edges for this AOSP release.
            val entry = combine(
                keyguard.primaryBouncerShowing,
                keyguard.alternateBouncerShowing,
                transitions.isInTransition(
                    Edge.create(to = Scenes.Gone),
                    Edge.create(to = KeyguardState.GONE),
                ),
                transitions.isFinishedIn(Scenes.Gone, KeyguardState.GONE),
            ) { primary, alternate, leaving, gone ->
                when {
                    primary || alternate -> Entry.BOUNCER
                    leaving -> Entry.DISMISSING
                    gone -> Entry.GONE
                    else -> Entry.SHOWING
                }
            }
            combine(power.detailedWakefulness, keyguard.dozeTransitionModel, entry, home, batteryState) {
                wake, doze, gate, atHome, reading ->
                val state = when (wake.internalWakefulnessState) {
                    WakefulnessState.STARTING_TO_WAKE -> Power.WAKING
                    WakefulnessState.AWAKE -> Power.AWAKE
                    WakefulnessState.STARTING_TO_SLEEP -> Power.SLEEPING
                    WakefulnessState.ASLEEP -> Power.ASLEEP
                }
                // DozeMachine can request an illuminated panel while wakefulness is ASLEEP.
                // Keep this exhaustive so an AOSP state change requires an explicit decision.
                val ambient = when (doze.to) {
                    DozeStateModel.DOZE_AOD, DozeStateModel.DOZE_AOD_DOCKED,
                    DozeStateModel.DOZE_AOD_MINMODE -> Doze.AOD
                    DozeStateModel.DOZE_PULSING, DozeStateModel.DOZE_PULSING_WITHOUT_UI,
                    DozeStateModel.DOZE_PULSING_AUTH_UI, DozeStateModel.DOZE_PULSING_BRIGHT ->
                        Doze.PULSE
                    DozeStateModel.INITIALIZED, DozeStateModel.DOZE_AOD_PAUSING,
                    DozeStateModel.DOZE_REQUEST_PULSE, DozeStateModel.DOZE_PULSE_DONE ->
                        Doze.TRANSITION
                    DozeStateModel.UNINITIALIZED, DozeStateModel.DOZE, DozeStateModel.FINISH,
                    DozeStateModel.DOZE_SUSPEND_TRIGGERS, DozeStateModel.DOZE_AOD_PAUSED -> Doze.OFF
                }
                display.update(state, ambient, gate, atHome, reading.charging, reading.level)
            }.collect()
        }
    }

    private fun expansion(value: Float) = when (value) {
        0f -> "CLOSED"
        1f -> "OPEN"
        else -> "MOVING"
    }

    override fun dump(pw: PrintWriter, args: Array<out String>) {
        pw.println(display.describe())
        // Sample only on demand. Never subscribe to notification contents or record tile choices.
        pw.println(
            "WutPanel shade=${expansion(shade.shadeExpansion)} qs=${expansion(shade.qsExpansion)}" +
                " interacting=${shade.isUserInteracting.value}" +
                " shadeEnabled=${shade.isShadeEnabled.value} qsEnabled=${shade.isQsEnabled.value}"
        )
        val defaults = QSHost.getDefaultSpecs(resources).joinToString(",")
        val autoExpand = resources.getBoolean(R.bool.config_autoExpandFirstNotification)
        val actions = resources.getStringArray(R.array.config_keyguardQuickAffordanceDefaults)
        pw.println("WutDefaults tiles=$defaults autoExpand=$autoExpand lock=${actions.joinToString(",")}")
    }
}
