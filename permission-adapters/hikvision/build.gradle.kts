import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.refin)
}

android {
    namespace = "com.guodong.android.system.permission.adapter.hikvision"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.kotlin.coroutines.android)

    debugImplementation(libs.hidden.compat.debug)
    releaseImplementation(libs.hidden.compat.release)
    debugCompileOnly(libs.hidden.stub.debug)
    releaseCompileOnly(libs.hidden.stub.release)

    api(project(":permission-adapters:aosp"))

    debugImplementation(project(":permission-aars:hikvision"))
    releaseImplementation(libs.permission.aar.hikvision)
    implementation(libs.gson)
    implementation(libs.xstream) {
        exclude(group = "xmlpull", module = "xmlpull")
    }
}