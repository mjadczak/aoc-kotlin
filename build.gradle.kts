plugins {
    application
    kotlin("jvm") version "2.4.10"
}

group = "uk.co.mjdk"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2")
    implementation("org.apache.commons:commons-math3:3.6.1")
    implementation("me.alllex.parsus:parsus:0.6.1") // TODO a year of unreleased changes on the github!
    implementation("org.ojalgo:ojalgo:58.0.0")
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        progressiveMode = true
    }
}
