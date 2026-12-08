// Matrix - Kod Yağmuru tema paketi: Android projesinin Gradle ayarları.
// Ekran koruyucudan (src/android-screensaver) ayrıdır. Proje tek parçadır: tema
// uygulaması simge paketini de içerir.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "matrixcoderain-theme"
