plugins {
    id("com.android.library")
    id("com.vanniktech.maven.publish")
}

group = "com.synqt"
version = "0.3.1" // the payment sheet and the card add-on publish the same version and depend on this one

android {
    namespace = "com.synqt.sdk.core"
    compileSdk = 37
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814") // android.jar's org.json is a stub in local unit tests
}

// Every public declaration must say so, so nothing becomes SDK API by accident.
kotlin {
    explicitApi()
    // The core's own tests drive the client against a stub server, through the internal constructor.
    compilerOptions { optIn.add("com.synqt.sdk.InternalSynqtApi") }
}

// `./gradlew :synqt-sdk-core:publishToMavenCentral` puts com.synqt:synqt-android-core on Maven Central (Central
// Portal). Credentials and the signing key come from Gradle properties or the environment (mavenCentralUsername,
// mavenCentralPassword, signingInMemoryKey, signingInMemoryKeyPassword, or ORG_GRADLE_PROJECT_ versions of them),
// never from a file in this repo.
mavenPublishing {
    configure(
        com.vanniktech.maven.publish.AndroidSingleVariantLibrary(
            javadocJar = com.vanniktech.maven.publish.JavadocJar.Empty(),
            sourcesJar = com.vanniktech.maven.publish.SourcesJar.Sources(),
            variant = "release",
        ),
    )
    publishToMavenCentral()
    // Without a key (publishToMavenLocal) publish unsigned; Central refuses unsigned uploads.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    coordinates("com.synqt", "synqt-android-core", version.toString())
    pom {
        name = "SYNQT Android core"
        description = "SYNQT payins for Android: the API models and client, with no UI. The payment sheet is com.synqt:synqt-android-ui."
        url = "https://github.com/synqt-pay/synqt-android-core"
        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                distribution = "repo"
            }
        }
        developers {
            developer {
                id = "synqt"
                name = "SYNQT"
                url = "https://synqt.com"
            }
        }
        scm {
            url = "https://github.com/synqt-pay/synqt-android-core"
            connection = "scm:git:git://github.com/synqt-pay/synqt-android-core.git"
            developerConnection = "scm:git:ssh://git@github.com/synqt-pay/synqt-android-core.git"
        }
    }
}
