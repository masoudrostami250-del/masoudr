package com.danemadsen.atlas.nav

import com.danemadsen.atlas.routing.TurnCommand
import com.danemadsen.atlas.routing.formatDistance
import com.danemadsen.atlas.routing.formatDuration
import kotlin.math.roundToInt

/** Persian navigation status text for the notification shade. */
fun navigationStatusText(
    snapshot: NavigationProgress.Snapshot?,
    arrived: Boolean,
    recalculating: Boolean,
    formatter: com.danemadsen.atlas.formatting.AtlasFormatter = com.danemadsen.atlas.formatting.AtlasFormatter(),
): String = when {
    arrived -> "به مقصد رسیدید"
    recalculating -> "در حال محاسبهٔ دوبارهٔ مسیر"
    snapshot == null -> "در حال مسیریابی به مقصد"
    else -> {
        val remaining = formatter.distance(snapshot.remainingMeters)
        val eta = formatDuration(snapshot.remainingSeconds)
        val turnText = snapshot.nextTurn?.let { turn ->
            when {
                turn.command == TurnCommand.ARRIVE -> " — رسیدن به مقصد"
                else -> " — " + turnInstruction(turn.command, turn.streetName, turn.exitNumber)
            }
        } ?: ""
        "$remaining • $eta$turnText"
    }
}

/** Persian text used by the speech engine and route status. */
fun turnInstruction(command: TurnCommand, street: String?, exitNumber: Int? = null): String {
    val verb = when (command) {
        TurnCommand.STRAIGHT -> "مستقیم ادامه بده"
        TurnCommand.TURN_LEFT -> "به چپ بپیچ"
        TurnCommand.TURN_SLIGHT_LEFT -> "کمی به چپ بپیچ"
        TurnCommand.TURN_SHARP_LEFT -> "به‌شدت به چپ بپیچ"
        TurnCommand.TURN_RIGHT -> "به راست بپیچ"
        TurnCommand.TURN_SLIGHT_RIGHT -> "کمی به راست بپیچ"
        TurnCommand.TURN_SHARP_RIGHT -> "به‌شدت به راست بپیچ"
        TurnCommand.KEEP_LEFT -> "سمت چپ بمان"
        TurnCommand.KEEP_RIGHT -> "سمت راست بمان"
        TurnCommand.U_TURN -> "دور بزن و برگرد"
        TurnCommand.ROUNDABOUT -> exitNumber?.takeIf { it > 0 }?.let {
            "در میدان، از خروجی شماره $it خارج شو"
        } ?: "وارد میدان شو و از خروجی مناسب خارج شو"
        TurnCommand.ROUNDABOUT_LEFT -> exitNumber?.takeIf { it > 0 }?.let {
            "در میدان، از خروجی شماره $it خارج شو"
        } ?: "در میدان به سمت چپ برو و خارج شو"
        TurnCommand.EXIT_LEFT -> "از خروجی سمت چپ خارج شو"
        TurnCommand.EXIT_RIGHT -> "از خروجی سمت راست خارج شو"
        TurnCommand.ARRIVE -> "به مقصد رسیدی"
    }

    if (street.isNullOrBlank() || command == TurnCommand.ARRIVE) return verb
    return "$verb و وارد $street شو"
}

private fun ordinal(number: Int): String = number.toString()
