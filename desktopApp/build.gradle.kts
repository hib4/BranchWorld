import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget


plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":renderer"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)
    // Java Sound reads only PCM; this MIT-licensed pure-Java decoder plays the MP3 music.
    implementation(libs.javamp3)

    implementation(libs.compose.uiToolingPreview)
    testImplementation(libs.kotlin.testJunit)
}

kotlin {
    jvmToolchain(21)
    compilerOptions.jvmTarget = JvmTarget.JVM_17
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// A run can keep its saves in another folder, so `make desktop-fresh` starts like a first launch without touching the
// player's own: ./gradlew :desktopApp:run -Pbranchworld.dataDir=<folder>. Packaged apps never carry it.
val dataDir = providers.gradleProperty("branchworld.dataDir")
tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    jvmArgumentProviders.add(
        CommandLineArgumentProvider { listOfNotNull(dataDir.orNull?.let { "-Dbranchworld.dataDir=$it" }) },
    )
}

val exportBrand by tasks.registering(JavaExec::class) {
    group = "graphics"
    description = "Exports BranchWorld artwork to each platform from shared Kotlin."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "id.branchworld.game.brand.BrandExportKt"
    workingDir = rootProject.projectDir
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
    systemProperty("java.awt.headless", "true")
}

// These files live outside the test classpath, so editing just an icon must still invalidate the test task.
val brandInputs = rootProject.fileTree(".") {
    include(
        "assets/brand/**",
        "androidApp/src/main/res/drawable/ic_launcher_*.xml",
        "androidApp/src/main/res/drawable/brand_splash_mark.xml",
        "androidApp/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml",
        "androidApp/src/main/res/values/brand_colors.xml",
        "desktopApp/icons/**",
        "iosApp/iosApp/Assets.xcassets/**",
        "shared/src/commonMain/composeResources/font/fredoka_bold.ttf",
        "webApp/src/jsMain/resources/*",
    )
}
tasks.test {
    inputs.files(brandInputs).withPathSensitivity(PathSensitivity.RELATIVE)
    mustRunAfter(exportBrand)
}

compose.desktop {
    application {
        mainClass = "id.branchworld.game.MainKt"

        nativeDistributions {
            modules("jdk.unsupported")
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "id.branchworld.game"
            packageVersion = "1.0.0"
            macOS { iconFile.set(project.file("icons/branchworld.icns")) }
            windows { iconFile.set(project.file("icons/branchworld.ico")) }
            linux { iconFile.set(project.file("icons/branchworld.png")) }
        }
    }
}
