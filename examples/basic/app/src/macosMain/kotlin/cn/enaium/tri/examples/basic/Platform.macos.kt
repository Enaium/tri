package cn.enaium.tri.examples.basic

import platform.Foundation.NSProcessInfo

internal actual fun platformName(): String =
    "macOS ${NSProcessInfo.processInfo.operatingSystemVersionString}"

internal actual fun processorCount(): Int =
    NSProcessInfo.processInfo.processorCount.toInt()
