package com.example.shopeebot

object BotState {
    @Volatile var armed = false
    @Volatile var startAt = 0L
    @Volatile var stopAt = 0L
    @Volatile var variants: List<String> = emptyList()
    @Volatile var serviceRunning = false
    @Volatile var status = "Siap"
    @Volatile var debugAt = 0L
    @Volatile var debugResult = ""
}
