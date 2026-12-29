pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "BloqueadorChamadas"
include(":app")
// Simulador do WhatsApp: só para testes no emulador; não vai para o GitHub.
if (file("simulador").exists()) include(":simulador")
