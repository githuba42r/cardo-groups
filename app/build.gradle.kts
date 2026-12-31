import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// Version comes from version.properties at the project root (written by the release workflow).
val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionCode = versionProps.getProperty("VERSION_CODE").toInt()
val appVersionName = listOf("VERSION_MAJOR", "VERSION_MINOR", "VERSION_PATCH")
    .joinToString(".") { versionProps.getProperty(it) }

// Release signing. CI exports the KEYSTORE_* variables from repository secrets. Locally, pass
// -PkeystoreProperties=/path/to/keystore.properties (storeFile, storePassword, keyAlias, keyPassword).
// With neither, the release build is unsigned.
val ciKeystoreBase64 = System.getenv("KEYSTORE_BASE64")
val ciKeystorePassword = System.getenv("KEYSTORE_PASSWORD")
val ciKeyAlias = System.getenv("KEY_ALIAS")
val ciKeyPassword = System.getenv("KEY_PASSWORD")
val hasCiKeystore = !ciKeystoreBase64.isNullOrBlank() && !ciKeystorePassword.isNullOrBlank() &&
    !ciKeyAlias.isNullOrBlank() && !ciKeyPassword.isNullOrBlank()
val localKeystoreProps = (findProperty("keystoreProperties") as String?)?.let { path ->
    Properties().apply { file(path).inputStream().use { load(it) } }
}

android {
    namespace = "com.a42r.cardogroups"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.a42r.cardogroups"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        // Shown on the About page.
        buildConfigField("long", "BUILD_TIME", "${System.currentTimeMillis()}L")
    }

    signingConfigs {
        if (hasCiKeystore) {
            create("release") {
                val keystoreFile = File(
                    System.getenv("RUNNER_TEMP") ?: layout.buildDirectory.dir("ci").get().asFile.path,
                    "cardo-groups-release.jks",
                )
                keystoreFile.parentFile.mkdirs()
                keystoreFile.writeBytes(Base64.getDecoder().decode(ciKeystoreBase64!!.replace(Regex("\\s"), "")))
                storeFile = keystoreFile
                storePassword = ciKeystorePassword
                keyAlias = ciKeyAlias
                keyPassword = ciKeyPassword
            }
        } else if (localKeystoreProps != null) {
            create("release") {
                storeFile = file(localKeystoreProps.getProperty("storeFile"))
                storePassword = localKeystoreProps.getProperty("storePassword")
                keyAlias = localKeystoreProps.getProperty("keyAlias")
                keyPassword = localKeystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)

    testImplementation(libs.junit)
    testImplementation("org.json:json:20231013")
}
