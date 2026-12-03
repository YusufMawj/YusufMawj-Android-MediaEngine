plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
    `maven-publish`
}

kotlin { jvmToolchain(17) }
java { withSourcesJar() }

dependencies {
    testImplementation("junit:junit:4.13.2")
}

publishing {
    publications {
        create<MavenPublication>("release") {
            artifactId = "yusuf-network"
            from(components["java"])
        }
    }
}
