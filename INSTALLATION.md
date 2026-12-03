# Installation

## From GitHub Packages (Maven)

GitHub Packages needs a token even for public packages. Create a classic token with `read:packages`.

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google(); mavenCentral()
        maven {
            url = uri("https://maven.pkg.github.com/YusufMawj/YusufMawj-Android-MediaEngine")
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.token").orNull ?: System.getenv("GITHUB_TOKEN")
            }
        }
    }
}
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("com.yusufmawj.backgroundmedia:ybme:<version>")
}
```

`ybme` pulls in the other modules (`ybme-core`, `ybme-extractors`, `ybme-player`, `ybme-background`).

## From the release files (no token)

Each GitHub release has the AARs and `ybme-maven-repo-<version>.zip`. Unzip the repo zip into a folder and add it as a local Maven repository:

```kotlin
maven { url = uri("libs/ybme-repo") }
```

## Manifest

The library manifest already declares the service, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE` and `WAKE_LOCK`. They merge into your app. On Android 13+ ask the user for the notification permission at runtime or the notification will be hidden.

## Versions

Kotlin 1.9+, AGP 8.5+, compileSdk 34, Java 17, minSdk 26.
