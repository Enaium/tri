package cn.enaium.tri.examples.basic

import platform.posix._SC_NPROCESSORS_ONLN
import platform.posix.sysconf

internal actual fun platformName(): String = "Linux"

internal actual fun processorCount(): Int =
    sysconf(_SC_NPROCESSORS_ONLN).toInt()
