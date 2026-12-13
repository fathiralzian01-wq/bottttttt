package com.example.shopeebot

object BotState {
    @Volatile var armed = false
    @Volatile var startAt = 0L
    @Volatile var stopAt = 0L
    @Volatile var variants: List<String> = emptyList()
    @Volatile var serviceRunning = false
    @Volatile var status = "Siap"
    @Volatile var debugAt = 0L
    @Volatile var tapArmed = false
    @Volatile var tapAt = 0L
    @Volatile var tapNext = 0L
    @Volatile var tapLeft = 0
    @Volatile var tapXPct = 84f
    @Volatile var tapYPct = 94.5f
    @Volatile var debugResult = ""
}
