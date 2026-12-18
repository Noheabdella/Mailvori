plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
    namespace = "com.mailvori.android"
    compileSdk = 35
    defaultConfig { applicationId = "com.mailvori.android"; minSdk = 29; targetSdk = 35; versionCode = 3; versionName = "0.3.0-design-dev" }
    buildFeatures { compose = true }
    // Preserve all third-party notices instead of dropping duplicate resources.
    packaging { resources { merges += setOf("META-INF/NOTICE.md", "META-INF/LICENSE.md") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":core:model"))
    testImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
}

