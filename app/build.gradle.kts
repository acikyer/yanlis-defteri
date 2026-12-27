import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePath = providers.environmentVariable("KEYSTORE_FILE").orNull
val keystorePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull
val releaseSigned = !keystorePath.isNullOrEmpty() && !keystorePassword.isNullOrEmpty()
val extraAbis =
    providers
        .gradleProperty("extraAbi")
        .orNull
        ?.split(",")
        .orEmpty()
val phoneAbis = listOf("arm64-v8a", "armeabi-v7a")

// Cihaz testleri düğme listesini docs'tan okur; depoda ikinci kopya tutulmaz.
abstract class CopyCatalogTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val catalog: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun copy() {
        val source = catalog.get().asFile
        source.copyTo(outputDirectory.get().file(source.name).asFile, overwrite = true)
    }
}

val copyCatalog =
    tasks.register<CopyCatalogTask>("copyCatalog") {
        catalog.set(rootProject.layout.projectDirectory.file("docs/test/dugme-listesi.md"))
    }

androidComponents {
    onVariants { variant ->
        variant.androidTest
            ?.sources
            ?.assets
            ?.addGeneratedSourceDirectory(copyCatalog, CopyCatalogTask::outputDirectory)
    }
}

// "2/4": birim testlerinin dört parçasından üçüncüsü; verilmezse hepsi koşar.
val testShard =
    providers.gradleProperty("testShard").orNull?.let { shard ->
        val (index, count) = shard.split("/").map(String::toInt)
        require(index in 0 until count) { "Geçersiz test parçası: $shard" }
        index to count
    }

android {
    namespace = "com.yanlisdefteri.app"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.yanlisdefteri.app"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("versionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("versionName").orNull ?: "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // İzinler ve uygulama verisi her testte sıfırlanır; çıktılar silinmesin diye test deposuna yazılır.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        testInstrumentationRunnerArguments["useTestStorageService"] = "true"
    }

    signingConfigs {
        if (releaseSigned) {
            create("release") {
                storeFile = file(checkNotNull(keystorePath))
                storePassword = keystorePassword
                keyAlias = "yanlisdefteri"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        debug {
            ndk.abiFilters += phoneAbis + listOf("x86", "x86_64")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            ndk.abiFilters += phoneAbis + extraAbis
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    sourceSets {
        getByName("test").kotlin.directories.add("src/sharedTest/kotlin")
        getByName("androidTest").kotlin.directories.add("src/sharedTest/kotlin")
    }

    testOptions {
        animationsDisabled = true
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Türkçe dosya adları JVM'in POSIX yerelinde yazılamaz.
                it.environment("LC_ALL", "C.UTF-8")
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.systemProperty("catalogStrict", providers.gradleProperty("catalogStrict").getOrElse("false"))
                // Kapsam testi bu dosyaları okur; değişince test yeniden koşmalı, rapor önbellekten de gelmeli.
                it.inputs.dir(rootProject.file("docs/test")).withPathSensitivity(PathSensitivity.RELATIVE)
                it.inputs.dir(rootProject.file(".github/workflows")).withPathSensitivity(PathSensitivity.RELATIVE)
                // Covers kaynakta kaldığı için kod değişikliği sınıf dosyasını değiştirmez.
                listOf("src/androidTest", "src/sharedTest", "src/test").forEach { sources ->
                    it.inputs.dir(file(sources)).withPathSensitivity(PathSensitivity.RELATIVE)
                }
                it.outputs.dir(layout.buildDirectory.dir("reports/catalog"))
                testShard?.let { (index, count) ->
                    it.exclude { file ->
                        // İç sınıf dosyaları dış sınıfıyla aynı parçada kalır.
                        val testClass = file.name.substringBefore('.').substringBefore('$')
                        !file.isDirectory && Math.floorMod(testClass.hashCode(), count) != index
                    }
                }
            }
        }
    }
}

val checkReleaseSigning =
    tasks.register("checkReleaseSigning") {
        val signed = releaseSigned
        doLast {
            if (!signed) {
                throw GradleException("Release imzası yok: KEYSTORE_FILE ve KEYSTORE_PASSWORD ortam değişkenlerini ayarla.")
            }
        }
    }

tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseSigning) }

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data"))
    implementation(project(":imaging"))
    implementation(libs.opencv.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.core)
    implementation(libs.serialization.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.exifinterface)
    implementation(libs.zxing.core)
    implementation(libs.work.runtime)
    implementation(libs.serialization.json)

    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.opencv.desktop)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.runner)
    testImplementation(libs.uiautomator)
    testImplementation(libs.espresso.intents)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.zxing.core)
    testImplementation(libs.exifinterface)
    testImplementation(project(":core"))
    testImplementation(libs.work.testing)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.uiautomator)
    androidTestImplementation(libs.espresso.intents)
    androidTestImplementation(libs.zxing.core)
    androidTestImplementation(libs.exifinterface)
    androidTestImplementation(project(":core"))
    androidTestImplementation(libs.work.testing)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestUtil(libs.androidx.test.services)
}
