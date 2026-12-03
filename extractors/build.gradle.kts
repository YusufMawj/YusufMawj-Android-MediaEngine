plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
    `maven-publish`
}

kotlin { jvmToolchain(17) }
java { withSourcesJar() }

dependencies {
    api(project(":core"))
    // org.json ships with Android. It is only needed on the JVM for compiling and tests.
    compileOnly("org.json:json:20240303")
    testImplementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}

publishing {
    publications {
        create<MavenPublication>("release") {
            artifactId = "ybme-extractors"
            from(components["java"])
        }
    }
}
