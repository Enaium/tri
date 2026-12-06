package cn.enaium.tri.examples.basic

internal actual fun platformName(): String =
    "${System.getProperty("os.name")} ${System.getProperty("os.version")}"

internal actual fun processorCount(): Int =
    Runtime.getRuntime().availableProcessors()
