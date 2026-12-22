import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun oauthClientId(key: String): String =
    (localProps.getProperty(key) ?: System.getenv(key) ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"")

val copyLicenseTask = tasks.register<Copy>("copyAgplLicense") {
    from(rootProject.file("LICENSE"))
    into(layout.buildDirectory.dir("generated/res/agpl/raw"))
    rename { "license_agpl3.txt" }
}

android {
    namespace = "com.ak.remindme"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ak.remindme"
        minSdk = 26
        targetSdk = 36
        versionCode = 22
        versionName = "2.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        manifestPlaceholders["appAuthRedirectScheme"] = "com.ak.remindme"
        val googleClient = oauthClientId("oauth.google.clientId").removeSuffix(".apps.googleusercontent.com")
        manifestPlaceholders["googleRedirectScheme"] = "com.googleusercontent.apps.${googleClient.ifEmpty { "unconfigured" }}"

        buildConfigField("String", "GOOGLE_OAUTH_CLIENT_ID", "\"${oauthClientId("oauth.google.clientId")}\"")
        buildConfigField("String", "DROPBOX_OAUTH_CLIENT_ID", "\"${oauthClientId("oauth.dropbox.clientId")}\"")
        buildConfigField("String", "ONEDRIVE_OAUTH_CLIENT_ID", "\"${oauthClientId("oauth.onedrive.clientId")}\"")
    }

    sourceSets {
        getByName("main") {
            res.srcDir(layout.buildDirectory.dir("generated/res/agpl"))
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            )
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
        warningsAsErrors = false
        disable += setOf("ObsoleteLintCustomCheck", "GradleDependency", "NewerVersionAvailable")
    }
}

tasks.named("preBuild").configure {
    dependsOn(copyLicenseTask)
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.documentfile)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.okhttp)
    implementation(libs.appauth)
    implementation(libs.bouncycastle.bcprov)
    implementation(libs.tink)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.junit)
}
