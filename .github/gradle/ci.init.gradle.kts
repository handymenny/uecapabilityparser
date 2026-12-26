// Gradle settings only for CI, the workflows copy this file to ~/.gradle/init.d

// Maven Central rate-limits the shared IPs of the GitHub runners (HTTP 429)
val mavenCentralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

beforeSettings {
    pluginManagement.repositories {
        // The plugin portal redirects to Maven Central the artifacts it doesn't host
        maven(mavenCentralMirror)
        gradlePluginPortal()
    }
}

// Added before the repositories of the project, which are used for what the mirror doesn't have
allprojects { repositories { maven(mavenCentralMirror) } }
