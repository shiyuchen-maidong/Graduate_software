import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    java
    application
    alias(libs.plugins.javafxplugin)
}

group = "com.kaoyan11408"
version = "0.1.0"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

javafx {
    version = libs.versions.javafx.get()
    modules = listOf("javafx.controls", "javafx.fxml", "javafx.swing")
}

application {
    mainClass = "com.kaoyan11408.Launcher"
}

dependencies {
    implementation(libs.atlantafx.base)
    implementation(libs.controlsfx)
    implementation(libs.ikonli.javafx)
    implementation(libs.ikonli.fontawesome5)
    implementation(libs.validatorfx)
    implementation(libs.sqlite.jdbc)
    implementation(libs.flyway.core)
    implementation(libs.flyway.sqlite)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.logback.classic)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.testfx.junit5)
    testImplementation(libs.hamcrest)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("kaoyan.log.dir", layout.buildDirectory.dir("test-logs").get().asFile.absolutePath)
    systemProperty("kaoyan.test.noNotifications", "1")
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = TestExceptionFormat.FULL
        showStandardStreams = true
    }
}
