package id.branchworld.game.brand

import androidx.compose.ui.graphics.Color
import id.branchworld.game.ui.brand.BRAND_ACCENT
import id.branchworld.game.ui.brand.BRAND_SEA
import id.branchworld.game.ui.brand.BrandArt
import id.branchworld.game.ui.brand.BrandArtwork
import id.branchworld.game.ui.brand.BrandPaint
import java.io.File
import java.security.MessageDigest

internal const val RECEIPT_PATH = "assets/brand/export.sha256"
internal const val WEB_ROOT = "webApp/src/jsMain/resources"
internal const val ANDROID_RES = "androidApp/src/main/res"
internal const val IOS_CATALOG = "iosApp/iosApp/Assets.xcassets"
internal const val EXPORT_COMMAND = "./gradlew :desktopApp:exportBrand"

private const val LOADER_BEGIN = "<!-- brand-loader:start -->"
private const val LOADER_END = "<!-- brand-loader:end -->"
private val IOS_ICON_APPEARANCES = listOf("any", "dark", "tinted")

internal class BinaryAsset(val path: String, val format: IconFormat, val rasters: List<Raster>) {
    fun encode() = when (format) {
        IconFormat.Icns -> icns(rasters)
        IconFormat.Ico -> ico(rasters)
        else -> rasters.single().png(format)
    }

    val recipe: String
        get() = buildString {
            appendLine(format.name)
            for (image in rasters) {
                appendLine("${image.width}x${image.height}")
                appendLine(image.drawing)
            }
        }
}

fun main(args: Array<String>) {
    val root = File(".").canonicalFile
    check(root.resolve("settings.gradle.kts").isFile) { "Run from the BranchWorld repository root." }
    if (args.contentEquals(arrayOf("--wordmark"))) {
        exportWordmark(root)
        println("Refreshed Fredoka outlines. Run $EXPORT_COMMAND again to regenerate exports.")
        return
    }
    require(args.isEmpty()) { "Use $EXPORT_COMMAND or $EXPORT_COMMAND --args=--wordmark." }

    val text = textAssets()
    val binary = binaryAssets()
    for ((path, contents) in text) {
        val file = root.resolve(path)
        file.parentFile.mkdirs()
        file.writeText(contents)
    }
    val index = root.resolve("$WEB_ROOT/index.html")
    val html = index.readText()
    val start = html.indexOf(LOADER_BEGIN)
    val end = html.indexOf(LOADER_END)
    check(start >= 0 && end > start) { "Missing brand loader markers in ${index.path}" }
    index.writeText(html.replaceRange(start, end + LOADER_END.length, loaderFragment()))
    val exporter = exporterDigest(root)
    val receipts = binary.joinToString("\n", postfix = "\n") { asset ->
        val file = root.resolve(asset.path)
        file.parentFile.mkdirs()
        val bytes = asset.encode()
        file.writeBytes(bytes)
        asset.receipt(bytes, exporter)
    }
    root.resolve(RECEIPT_PATH).writeText(receipts)
    println("Exported ${text.size} text assets and ${binary.size} icon and preview files.")
}

internal fun textAssets(): Map<String, String> = buildMap {
    put("assets/brand/mark.svg", svg(BrandArt.MARK))
    put("assets/brand/mark-small.svg", svg(BrandArt.SMALL_MARK))
    put("assets/brand/mark-monochrome.svg", svg(BrandArt.MONO_MARK))
    put("assets/brand/wordmark-beech.svg", svg(BrandArt.WORDMARK_ON_BEECH))
    put("assets/brand/wordmark-island.svg", svg(BrandArt.WORDMARK_ON_ISLAND))
    put("assets/brand/wordmark-walnut.svg", svg(BrandArt.MONO_WALNUT))
    put("assets/brand/wordmark-cream.svg", svg(BrandArt.MONO_CREAM))
    put("assets/brand/branchworld.svg", svg(BrandArt.HORIZONTAL))
    put("assets/brand/branchworld-island.svg", svg(BrandArt.HORIZONTAL_ON_ISLAND))
    put("assets/brand/branchworld-stacked.svg", svg(BrandArt.STACKED))
    put("assets/brand/icon.svg", svg(appIcon(1024)))
    put("$ANDROID_RES/drawable/ic_launcher_foreground.xml", androidVector(androidMark(BrandArt.MARK)))
    put(
        "$ANDROID_RES/drawable/ic_launcher_background.xml",
        androidVector(BrandArtwork(108f, 108f, listOf(sea(108f, 108f)))),
    )
    val mono = BrandArt.MONO_MARK.copy(
        layers = BrandArt.MONO_MARK.layers.map {
            it.copy(paint = BrandPaint.Solid(Color.Black))
        },
    )
    put("$ANDROID_RES/drawable/ic_launcher_monochrome.xml", androidVector(androidMark(mono)))
    put("$ANDROID_RES/drawable/brand_splash_mark.xml", androidVector(androidMark(BrandArt.MARK, splash = true)))
    put("$ANDROID_RES/mipmap-anydpi-v26/ic_launcher.xml", adaptiveIcon())
    put("$ANDROID_RES/mipmap-anydpi-v26/ic_launcher_round.xml", adaptiveIcon())
    put(
        "$ANDROID_RES/values/brand_colors.xml",
        """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="brand_sea">${BRAND_SEA.hex()}</color>
</resources>
""",
    )
    put("$IOS_CATALOG/AppIcon.appiconset/Contents.json", appIconCatalog(IOS_ICON_APPEARANCES))
    put("$IOS_CATALOG/LaunchMark.imageset/Contents.json", launchMarkCatalog())
    put("$IOS_CATALOG/LaunchBackground.colorset/Contents.json", colourCatalog(BRAND_SEA))
    put("$IOS_CATALOG/AccentColor.colorset/Contents.json", colourCatalog(BRAND_ACCENT))
    put("$WEB_ROOT/favicon.svg", svg(appIcon(16)))
    put("$WEB_ROOT/manifest.webmanifest", webManifest(BRAND_SEA.hex()))
}

internal fun binaryAssets(): List<BinaryAsset> = buildList {
    add(
        BinaryAsset(
            "desktopApp/icons/branchworld.icns",
            IconFormat.Icns,
            ICNS_TYPES.keys.map {
                raster(appIcon(it, rounded = true), it)
            },
        ),
    )
    add(
        BinaryAsset(
            "desktopApp/icons/branchworld.ico",
            IconFormat.Ico,
            listOf(16, 32, 48, 64, 128, 256).map {
                raster(appIcon(it, rounded = true), it)
            },
        ),
    )
    add(png("desktopApp/icons/branchworld.png", appIcon(512, rounded = true), 512))
    add(png("$IOS_CATALOG/AppIcon.appiconset/app-icon-1024.png", appIcon(1024), 1024, format = IconFormat.RgbPng))
    add(
        png(
            "$IOS_CATALOG/AppIcon.appiconset/app-icon-dark-1024.png",
            BrandArt.MARK.inCanvas(1024f, 1024f, 1.76f),
            1024,
        ),
    )
    add(
        png(
            "$IOS_CATALOG/AppIcon.appiconset/app-icon-tinted-1024.png",
            tintedIcon(),
            1024,
            format = IconFormat.GrayPng,
        ),
    )
    for (density in 1..3) {
        val artwork = BrandArt.MARK.inCanvas(144f, 120f, 0.28f)
        add(png("$IOS_CATALOG/LaunchMark.imageset/launch-mark@${density}x.png", artwork, 144 * density, 120 * density))
    }
    add(
        BinaryAsset(
            "$WEB_ROOT/favicon.ico",
            IconFormat.Ico,
            listOf(16, 32, 48).map {
                raster(appIcon(it, rounded = true), it)
            },
        ),
    )
    add(png("$WEB_ROOT/apple-touch-icon.png", appIcon(180), 180))
    add(png("$WEB_ROOT/icon-192.png", appIcon(192, rounded = true), 192))
    add(png("$WEB_ROOT/icon-512.png", appIcon(512, rounded = true), 512))
    add(png("$WEB_ROOT/icon-maskable-512.png", appIcon(512, inset = true), 512))
    add(png("$WEB_ROOT/og-image.png", sharingCard(), 1200, 630))
}

private fun png(path: String, art: BrandArtwork, width: Int, height: Int = width, format: IconFormat = IconFormat.Png) =
    BinaryAsset(path, format, listOf(raster(art, width, height)))

internal fun loaderFragment() = "$LOADER_BEGIN\n${svg(BrandArt.STACKED)}$LOADER_END"

internal fun ByteArray.sha256(): String = MessageDigest.getInstance("SHA-256").digest(this)
    .joinToString("") { "%02x".format(it) }

internal fun exporterDigest(root: File): String {
    val sources = root.resolve("desktopApp/src/test/kotlin/id/branchworld/game/brand")
        .listFiles { file -> file.name.startsWith("BrandExport") && file.extension == "kt" }
    return checkNotNull(sources).sortedBy(File::getName)
        .joinToString("\n") {
            val sourceHash = it.readText().replace("\r\n", "\n").encodeToByteArray().sha256()
            "${it.name} $sourceHash"
        }.encodeToByteArray().sha256()
}

internal fun BinaryAsset.receipt(bytes: ByteArray, exporter: String) =
    "${bytes.sha256()} ${("$exporter\n$recipe").encodeToByteArray().sha256()} $path"
