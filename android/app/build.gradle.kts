plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// L'application web (index.html, icônes, rates.json…) est à la racine du dépôt :
// elle est copiée dans l'APK à chaque compilation, rien à recopier à la main.
val webDir = rootProject.file("..")
val webAssets = layout.buildDirectory.dir("generated/web")
val copyWeb by tasks.registering(Sync::class) {
    from(webDir) {
        include("index.html", "rates.json", "icon-192.png", "icon-512.png")
    }
    into(webAssets.map { it.dir("web") })
}

android {
    namespace = "com.dzchange.devise"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dzchange.devise"
        minSdk = 23
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"

        // Publicité AdMob. Ce sont les identifiants de TEST de Google :
        // à remplacer par ceux du compte AdMob de sab avant la vraie publication.
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
        buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
    }

    buildFeatures {
        buildConfig = true
    }

    sourceSets["main"].assets.srcDir(webAssets)

    // Clé de signature : fournie par GitHub Actions (secrets), jamais dans le dépôt.
    val keystore = System.getenv("DZ_KEYSTORE")?.takeIf { it.isNotBlank() }
    signingConfigs {
        create("release") {
            if (keystore != null) {
                storeFile = file(keystore)
                storePassword = System.getenv("DZ_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("DZ_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "dzchange"
                keyPassword = System.getenv("DZ_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystore != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

tasks.named("preBuild") { dependsOn(copyWeb) }

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
}
