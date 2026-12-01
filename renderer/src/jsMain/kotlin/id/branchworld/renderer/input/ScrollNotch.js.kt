package id.branchworld.renderer.input

/** Browsers report wheel scrolling in CSS pixels; Chrome, Edge and Firefox send about 100 per notch. */
internal actual val SCROLL_NOTCH: Float = 100f
