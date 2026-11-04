// AGP 9+ używa wbudowanego wsparcia Kotlina (bez pluginu org.jetbrains.kotlin.android).
// Przypinamy wersję KGP, aby zgodziła się z pluginami Compose i serializacji.
buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
