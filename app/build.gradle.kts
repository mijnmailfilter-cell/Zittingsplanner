plugins {
    id("com.android.application")
}

android {
    namespace = "nl.zittingsplanner.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "nl.zittingsplanner.app"
        minSdk = 31
        targetSdk = 35
        // Elke build op GitHub krijgt automatisch een hoger versienummer,
        // zodat een nieuwe versie over de oude heen geïnstalleerd kan worden.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    signingConfigs {
        create("release") {
            storeFile = file("release.keystore")
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "whereismycar"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
