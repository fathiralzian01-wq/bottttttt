package com.example.shopeebot

data class TapStep(
    val x: Float,
    val y: Float,
    val delayMs: Long,
    val group: List<Pair<Float, Float>> = emptyList()
)

object BotState {
    @Volatile var armed = false
    @Volatile var startAt = 0L
    @Volatile var stopAt = 0L
    @Volatile var variants: List<String> = emptyList()
    @Volatile var serviceRunning = false
    @Volatile var status = "Siap"
    @Volatile var debugAt = 0L
    @Volatile var refreshAt = 0L
    @Volatile var refreshMethod = 1
    @Volatile var refreshLink = ""
    @Volatile var seqText = ""
    @Volatile var seqArmed = false
    @Volatile var seqSteps: List<TapStep> = emptyList()
    @Volatile var seqIndex = 0
    @Volatile var seqNext = 0L
    @Volatile var seqStartAt = 0L
    @Volatile var seqWaitIdx = 1
    @Volatile var recordAt = 0L
    @Volatile var tapArmed = false
    @Volatile var tapAt = 0L
    @Volatile var tapNext = 0L
    @Volatile var tapLeft = 0
    @Volatile var tapXPct = 84f
    @Volatile var tapYPct = 94.5f
    @Volatile var debugResult = ""
}
