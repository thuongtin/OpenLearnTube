pluginManagement {
    repositories {
        google()
        val central = mavenCentral()
        gradlePluginPortal()
        // KSP publishes its marker and implementation together on Maven Central.
        exclusiveContent {
            forRepositories(central)
            filter { includeGroup("com.google.devtools.ksp") }
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google(); mavenCentral()
        exclusiveContent { forRepository { maven("https://jitpack.io") }; filter { includeGroup("com.github.TeamNewPipe") } }
    }
}
rootProject.name = "OpenLearnTube"
include(":app")
