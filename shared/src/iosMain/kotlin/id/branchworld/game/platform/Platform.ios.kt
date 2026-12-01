package id.branchworld.game.platform

import platform.UIKit.UIDevice

private class IosPlatform : Platform {
    override val name: String = "${UIDevice.currentDevice.systemName()} ${UIDevice.currentDevice.systemVersion}"
    override val touchFirst: Boolean = true
}

actual fun getPlatform(): Platform = IosPlatform()
