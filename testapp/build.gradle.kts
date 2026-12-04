plugins {
    alias(libs.plugins.vaadin)
    application
}

// The v-herd.app buildpack runs `./gradlew stage` without `-Pvaadin.productionMode`, and its
// 256 MB box holds no dev server. Declared before `dependencies`, which reads it to drop vaadin-dev.
vaadin {
    productionMode = gradle.startParameter.taskNames.any { it.substringAfterLast(':') == "stage" }
}

dependencies {
    // the tab-scope library being demoed
    implementation(project(":tab-scope"))

    // Vaadin
    implementation(libs.vaadin.core)
    if (!vaadin.effective.productionMode.get()) {
        implementation(libs.vaadin.dev)
    }

    // Vaadin-Boot
    implementation(libs.vaadin.boot)

    implementation(libs.jetbrains.annotations)

    // logging
    // currently we are logging through the SLF4J API to SLF4J-Simple. See src/main/resources/simplelogger.properties file for the logger configuration
    implementation(libs.slf4j.simple)

    // Fast Vaadin unit-testing with Karibu-Testing: https://github.com/mvysny/karibu-testing
    testImplementation(libs.kaributesting)
    testImplementation(libs.junit)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "testapp.Main"
}

// Drop the version from the distribution archive/folder names (testapp.tar, testapp/) so the
// Dockerfile can reference stable paths that don't change on every version bump.
tasks.named<Tar>("distTar") { archiveVersion = "" }
tasks.named<Zip>("distZip") { archiveVersion = "" }
