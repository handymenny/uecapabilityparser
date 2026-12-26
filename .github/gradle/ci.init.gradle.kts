// Gradle settings only for CI, the workflows copy this file to ~/.gradle/init.d

// Maven Central rate-limits the shared IPs of the GitHub runners (HTTP 429)
val mavenCentralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

beforeSettings {
    pluginManagement.repositories {
        // The plugin portal redirects to Maven Central the artifacts it doesn't host
        maven(mavenCentralMirror)
        gradlePluginPortal()
    }

    caches {
        // Replaces the cleanup of setup-gradle, which removes everything the last build didn't use,
        // including the POMs that Gradle needs again in the next builds
        cleanup = Cleanup.ALWAYS

        // Two weeks, so that the weekly jobs still find what they need
        releasedWrappers { setRemoveUnusedEntriesAfterDays(14) }
        snapshotWrappers { setRemoveUnusedEntriesAfterDays(14) }
        downloadedResources { setRemoveUnusedEntriesAfterDays(14) }
        createdResources { setRemoveUnusedEntriesAfterDays(14) }
        buildCache { setRemoveUnusedEntriesAfterDays(14) }
    }
}

// Added before the repositories of the project, which are used for what the mirror doesn't have
allprojects { repositories { maven(mavenCentralMirror) } }
