// Legacy buildscript classpath: the AGP plugin-marker artifacts are not in
// the local Gradle cache, but com.android.tools.build:gradle:8.7.3 and the
// Kotlin Gradle plugin 1.9.24 are, so this resolves fully offline.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.7.3")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:1.9.24")
    }
}
