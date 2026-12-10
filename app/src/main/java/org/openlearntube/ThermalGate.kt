package org.openlearntube

import android.content.Context
import android.os.Build
import android.os.PowerManager

/** Why a caption job is waiting between batches instead of listening. */
enum class Cooling {
    /** Android reports the device at a moderate thermal status or worse. */
    HOT,
    /** The thermal headroom forecast reaches the point where Android throttles hard. */
    NEAR_LIMIT,
    /** The device is no longer hot but not yet cool enough to go on without flapping. */
    SETTLING,
}

/**
 * One look at the device's heat. [status] is a `PowerManager.THERMAL_STATUS_*` value and
 * [headroom] the forecast from `PowerManager.getThermalHeadroom`: 1.0 means severe throttling,
 * NaN means the device does not know.
 */
internal data class Heat(val status:Int,val headroom:Float)

/**
 * When a caption job pauses for heat, and when it goes on. It pauses only at a moderate thermal
 * status or a headroom of 1.0, so a device sitting just under its first throttling step (the
 * emulator reports a constant 0.903 with status NONE) keeps working. Once paused it goes on only
 * at a light status or cooler and a headroom under 0.95, so a reading that hovers around the
 * pause point does not stop and start the job on every batch.
 */
internal object ThermalGate {
    /** Mirror `PowerManager.THERMAL_STATUS_LIGHT` and `_MODERATE`, which need API 29 to name. */
    const val LIGHT=1
    const val MODERATE=2
    const val PAUSE_HEADROOM=1.0f
    const val RESUME_HEADROOM=0.95f

    /** Why a job that is listening should pause before its next batch, or null to go on. */
    fun pause(h:Heat?):Cooling? = when {
        h==null -> null
        h.status>=MODERATE -> Cooling.HOT
        h.headroom>=PAUSE_HEADROOM -> Cooling.NEAR_LIMIT
        else -> null
    }

    /** Why a paused job keeps waiting, or null once the device is cool enough to go on. */
    fun hold(h:Heat?):Cooling? = when {
        h==null -> null
        else -> pause(h) ?: if(h.status>LIGHT || h.headroom>=RESUME_HEADROOM) Cooling.SETTLING else null
    }

    /** The job's next state from its current one ([now], null while listening) and a fresh reading. */
    fun next(now:Cooling?,h:Heat?):Cooling? = if(now==null) pause(h) else hold(h)

    /** What the lesson and the notification say while the job waits, with the reason. */
    fun text(c:Cooling)=when(c) {
        Cooling.HOT -> "Máy đang nóng (Android báo mức nhiệt từ vừa trở lên), tạm nghỉ cho máy nguội rồi nghe tiếp…"
        Cooling.NEAR_LIMIT -> "Máy sắp nóng tới mức Android phải giảm tốc, tạm nghỉ cho máy nguội rồi nghe tiếp…"
        Cooling.SETTLING -> "Máy đã bớt nóng, chờ nguội thêm một chút rồi nghe tiếp…"
    }
}

/** The device's heat now, or null where Android offers no thermal status (before API 29). */
internal fun deviceHeat(ctx:Context):Heat? {
    if(Build.VERSION.SDK_INT<Build.VERSION_CODES.Q) return null
    val power=ctx.getSystemService(PowerManager::class.java) ?: return null
    // The forecast is NaN when asked more than once a second; the job asks every 15 seconds.
    val headroom=if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.R) power.getThermalHeadroom(10) else Float.NaN
    return Heat(power.currentThermalStatus,headroom)
}
