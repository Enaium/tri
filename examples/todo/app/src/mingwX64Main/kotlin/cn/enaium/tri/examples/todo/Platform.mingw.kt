package cn.enaium.tri.examples.todo

import platform.windows.GetActiveProcessorCount

internal actual fun platformName(): String = "Windows"

internal actual fun processorCount(): Int =
    GetActiveProcessorCount(0xFFFFu.toUShort()).toInt()
