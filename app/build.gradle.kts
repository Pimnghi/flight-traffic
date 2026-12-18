import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val appVersion = Properties().apply {
    val file = rootProject.layout.projectDirectory.file("version.properties")
    providers.fileContents(file).asText.get().reader().use { load(it) }
}

// Keep offline builds free of SDK code.
val mapOverride = providers.gradleProperty("withAmap").orNull?.toBooleanStrict()
val candidate = providers.gradleProperty("rc").orNull
if (candidate != null) {
    require(candidate.matches(Regex("[1-9][0-9]{0,3}"))) { "rc 必须是 1 至 9999 的整数。" }
    require(mapOverride != null) { "候选构建请显式指定 -PwithAmap=true 或 false。" }
}
val candidateSuffix = candidate?.let { "-rc.$it" }.orEmpty()
val amapKeys = Properties().apply {
    if (mapOverride != false && candidate == null) {
        providers.fileContents(rootProject.layout.projectDirectory.file("secrets.properties"))
            .asText.orNull?.reader()?.use { load(it) }
    }
}
val debugAmapKey = amapKeys.getProperty("AMAP_DEBUG_KEY", "").trim()
val releaseAmapKey = amapKeys.getProperty("AMAP_RELEASE_KEY", "").trim()

val demo = providers.gradleProperty("demo").orNull?.toBooleanStrict() ?: false
val debugMaps = !demo && (mapOverride ?: debugAmapKey.isNotEmpty())
val releaseMaps = mapOverride ?: releaseAmapKey.isNotEmpty()

// Only an explicit distribution build may read the local signing credentials.
val signRelease = providers.gradleProperty("signRelease").orNull?.toBooleanStrict() ?: false
val acceptance = providers.gradleProperty("acceptance").orNull?.toBooleanStrict() ?: false
check(candidate == null || (!demo && !signRelease)) { "无凭据候选构建不能启用演示或正式签名。" }
check(!acceptance || (!signRelease && !demo)) { "独立验收包不能与正式签名或演示模式同时启用。" }
val distributionKeys = if (signRelease) {
    check(!demo && releaseMaps && releaseAmapKey.isNotBlank()) {
        "高德发布构建需要关闭演示模式、启用高德并配置 AMAP_RELEASE_KEY。"
    }
    val local = providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
        .asText.orNull ?: error("请按 keystore.properties.example 配置本机发布签名。")
    Properties().apply {
        local.reader().use { load(it) }
        for (field in listOf("storeFile", "storePassword", "keyAlias", "keyPassword")) {
            check(!getProperty(field).isNullOrBlank()) { "发布签名缺少 $field。" }
        }
    }
} else null

fun registerAmapCheck(variant: String, configured: Boolean) {
    tasks.register("checkAmap${variant}Key") {
        group = "verification"
        val enabledForBuild = mapOverride != false && !(variant == "Debug" && demo)
        doLast {
            check(enabledForBuild) { "请关闭演示模式并使用 -PwithAmap=true 开启高德构建。" }
            check(configured) { "请在根目录 secrets.properties 中填写 $variant 的高德 Android Key。" }
            logger.lifecycle("$variant 高德 Key 已配置，尚未验证在线鉴权。")
        }
    }
}

registerAmapCheck("Debug", debugAmapKey.isNotEmpty())
registerAmapCheck("Release", releaseAmapKey.isNotEmpty())

android {
    namespace = "com.flight.traffic"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.flight.traffic"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersion.getProperty("versionCode").toInt()
        versionName = appVersion.getProperty("versionName")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val distribution = distributionKeys?.let { keys ->
        signingConfigs.create("distribution") {
            val localStore = rootProject.file(keys.getProperty("storeFile"))
            check(localStore.isFile) { "发布签名文件不存在，请检查 storeFile。" }
            storeFile = localStore
            storePassword = keys.getProperty("storePassword")
            keyAlias = keys.getProperty("keyAlias")
            keyPassword = keys.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "DEMO", demo.toString())
            if (demo) applicationIdSuffix = ".demo"
            buildConfigField("boolean", "WITH_AMAP", debugMaps.toString())
            if (debugMaps) ndk.abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            manifestPlaceholders["amapKey"] = debugAmapKey
            buildConfigField("boolean", "HAS_MAP_KEY", (debugMaps && debugAmapKey.isNotBlank()).toString())
        }
        release {
            versionNameSuffix = candidateSuffix
            if (distribution != null) signingConfig = distribution
            buildConfigField("boolean", "DEMO", "false")
            buildConfigField("boolean", "WITH_AMAP", releaseMaps.toString())
            if (releaseMaps) ndk.abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            manifestPlaceholders["amapKey"] = releaseAmapKey
            buildConfigField("boolean", "HAS_MAP_KEY", releaseAmapKey.isNotBlank().toString())
            proguardFiles("proguard-rules.pro")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }


    val variants = mutableMapOf("debug" to debugMaps, "release" to releaseMaps)
    if (acceptance) {
        buildTypes.create("acceptance") {
            initWith(buildTypes.getByName("release"))
            applicationIdSuffix = ".qa"
            versionNameSuffix = "$candidateSuffix-qa"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            manifestPlaceholders["amapKey"] = ""
            buildConfigField("boolean", "HAS_MAP_KEY", "false")
        }
        variants["acceptance"] = releaseMaps
    }
    for ((variant, enabled) in variants) {
        sourceSets.getByName(variant).apply {
            kotlin.srcDir(if (enabled) "src/amap/kotlin" else "src/offline/kotlin")
            if (enabled) {
                manifest.srcFile("src/amap/AndroidManifest.xml")
                res.srcDir("src/amap/res")
            }
        }
    }
    if (debugMaps) {
        sourceSets.getByName("testDebug").kotlin.srcDir("src/amapTest/kotlin")
        sourceSets.getByName("androidTest").kotlin.srcDir("src/amapAndroidTest/kotlin")
    }
    if (releaseMaps) sourceSets.getByName("testRelease").kotlin.srcDir("src/amapTest/kotlin")
}

dependencies {
    if (debugMaps) debugImplementation(libs.amap.bundle)
    if (releaseMaps) releaseImplementation(libs.amap.bundle)
    if (acceptance && releaseMaps) add("acceptanceImplementation", libs.amap.bundle)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
