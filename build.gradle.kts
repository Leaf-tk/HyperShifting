plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9's built-in Kotlin resolves to KGP 2.2.10 by default (metadata up to 2.3.0).
    // Declaring the Compose compiler plugin here upgrades the shared plugin classpath to
    // Kotlin 2.5.0, which Miuix 0.9.5-rc06 was compiled with.
    alias(libs.plugins.compose.compiler) apply false
}
