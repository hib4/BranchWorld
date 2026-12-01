package id.branchworld.game.platform

import android.os.Build

private class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
    override val touchFirst: Boolean = true
}

actual fun getPlatform(): Platform = AndroidPlatform()
