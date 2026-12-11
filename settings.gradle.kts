pluginManagement {
    includeBuild("build-logic")
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "radar-tricolor-backend"

include("core", "persistence", "integrations", "collector-app", "api-app")
