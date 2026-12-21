plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "consumer"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "consumer.app"
        minSdk = 24
        targetSdk = 37
    }
    buildTypes {
        release { isMinifyEnabled = true }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    val group = providers.gradleProperty("GROUP").getOrElse("io.github.liquidglass")
    val version = providers.gradleProperty("VERSION_NAME").getOrElse("1.0.0")
    implementation("$group:liquidglass:$version")
    implementation(libs.activity.compose)
}
