plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val bundledTeamsSource = rootProject.layout.projectDirectory.dir("../data/teams")

android {
    namespace = "org.tasktelemetry.matchsimulator.android"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "org.tasktelemetry.matchsimulator"
        minSdk = 35
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        create("benchmark") {
            isDebuggable = false
            isMinifyEnabled = false
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
        }
        create("trial") {
            isDebuggable = false
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.all { test ->
            test.useJUnitPlatform()
            test.systemProperty("teams.dir", bundledTeamsSource.asFile.absolutePath)
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

val bundledTeamsDirectory = layout.buildDirectory.dir("generated/bundledTeams")

val copyBundledTeams = tasks.register<Sync>("copyBundledTeams") {
    from(bundledTeamsSource) { include("*") }
    includeEmptyDirs = false
    into(bundledTeamsDirectory.map { it.dir("teams") })
}

android.sourceSets.getByName("main").assets.directories.add(bundledTeamsDirectory.get().asFile.path)

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach {
    dependsOn(copyBundledTeams)
}

val fastBuildTypes = listOf("Benchmark", "Trial")

tasks.matching { task ->
    val isLint = task.name.contains("lint", ignoreCase = true)
    isLint && fastBuildTypes.any { task.name.contains(it) }
}.configureEach {
    dependsOn(copyBundledTeams)
}

dependencies {
    implementation(libs.match.live)
    implementation(libs.match.league)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.coroutines.test)
}
