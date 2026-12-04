import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    java
    `maven-publish`
    signing
    id("io.github.gradle-nexus.publish-plugin") version "2.0.0"
}

defaultTasks("clean", "build")

// The doc-layer tripwires: cited D_/R_ slugs resolve, decision headings are questions, the size
// caps hold, CLAUDE.md is a symlink to AGENTS.md. The bash script is the single implementation;
// this task only runs it, hooked onto `check` so `./gradlew build` covers it. Skipped outside a
// git checkout (the script enumerates via `git ls-files`), so a source-tarball build still works.
val designTripwires: TaskProvider<Exec> = tasks.register<Exec>("designTripwires") {
    group = "verification"
    description = "Design docs: cited slugs resolve, headings and caps hold, CLAUDE.md is a symlink"
    workingDir = rootDir
    commandLine("bash", "design/verify_design_tripwires.sh")
    onlyIf { rootDir.resolve(".git").exists() }
}
tasks.named("check") { dependsOn(designTripwires) }

// v-herd.app builds the demo with a Heroku buildpack, which runs `./gradlew stage` at the root and
// starts what the `Procfile` names; `testapp` switches to production mode when it sees this task.
tasks.register("stage") {
    group = "build"
    description = "Installs the testapp demo as a production build, for v-herd.app"
    dependsOn(":testapp:installDist")
}

allprojects {
    group = "com.github.mvysny.vaadintabscope"
    version = "0.4-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply {
        plugin("java")
        plugin("maven-publish")
        plugin("org.gradle.signing")
    }

    java {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // creates a reusable function which configures proper deployment to Maven Central.
    // Only the library module calls this; testapp never does, so nothing tries to publish the demo.
    ext["publishing"] = { artifactId: String ->
        java {
            withJavadocJar()
            withSourcesJar()
        }

        tasks.withType<Javadoc> {
            isFailOnError = false
            // Drop doclint's `missing` group: it demands a comment on every element, including
            // synthetic default constructors and private fields, which would force the tautological
            // "creates an instance" docs the writing-javadoc house style explicitly bans. Keep the
            // load-bearing checks (broken links, malformed HTML, bad references).
            (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:all,-missing", "-quiet")
        }

        // The JDK 22+ standard doclet embeds ~4 MB of DejaVu web fonts into the javadoc HTML
        // (JDK-8324774), dwarfing our few KB of actual API docs. Strip them from the published
        // jar so releases stay tiny. Done as a jar-exclude rather than the JDK 23+ `--no-fonts`
        // flag (JDK-8326683) so the build still works on JDK <= 22; pages fall back to system fonts.
        tasks.named<Jar>("javadocJar") {
            exclude("resource-files/fonts/**")
        }

        publishing {
            publications {
                create("mavenJava", MavenPublication::class.java).apply {
                    groupId = project.group.toString()
                    this.artifactId = artifactId
                    version = project.version.toString()
                    pom {
                        description = "Vaadin Flow: tab-scoped values and routes, without Spring"
                        name = artifactId
                        url = "https://github.com/mvysny/vaadin-tab-scope"
                        licenses {
                            license {
                                name = "The MIT License"
                                url = "https://opensource.org/licenses/MIT"
                                distribution = "repo"
                            }
                        }
                        developers {
                            developer {
                                id = "mavi"
                                name = "Martin Vysny"
                                email = "martin@vysny.me"
                            }
                        }
                        scm {
                            url = "https://github.com/mvysny/vaadin-tab-scope"
                            connection = "scm:git:https://github.com/mvysny/vaadin-tab-scope.git"
                            developerConnection = "scm:git:git@github.com:mvysny/vaadin-tab-scope.git"
                        }
                    }
                    from(components["java"])
                }
            }
        }

        signing {
            sign(publishing.publications["mavenJava"])
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
        testLogging {
            // to see the stacktraces of failed tests in the CI console.
            exceptionFormat = TestExceptionFormat.FULL
            showCauses = true
            showStackTraces = true
            showStandardStreams = true
        }
    }
}

nexusPublishing {
    repositories {
        // see https://central.sonatype.org/publish/publish-portal-ossrh-staging-api/#configuration
        sonatype {
            nexusUrl.set(uri("https://ossrh-staging-api.central.sonatype.com/service/local/"))
            snapshotRepositoryUrl.set(uri("https://central.sonatype.com/repository/maven-snapshots/"))
        }
    }
}
