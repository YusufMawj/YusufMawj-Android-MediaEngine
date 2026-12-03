plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    `maven-publish`
}

android {
    namespace = "com.yusufmawj.backgroundmedia.player"
    compileSdk = 34
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

dependencies {
    api(project(":core"))
    api(project(":extractors"))
    api("androidx.media3:media3-exoplayer:1.3.1")
    api("androidx.media3:media3-common:1.3.1")
    constraints {
        // GHSA-xxph-c9ww-hj94: Guava 32.1.3-android (pulled by Media3) is vulnerable, fixed in 33.7.2-android.
        api("com.google.guava:guava:33.7.2-android") { because("GHSA-xxph-c9ww-hj94") }
    }
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("junit:junit:4.13.2")
}

afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                artifactId = "ybme-player"
                from(components["release"])
            }
        }
    }
}
