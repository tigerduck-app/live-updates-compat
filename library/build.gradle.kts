import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import com.vanniktech.maven.publish.DeploymentValidation
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar
import java.lang.reflect.Modifier
import java.net.URLClassLoader
import java.util.zip.ZipFile
import kotlin.metadata.Visibility
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.visibility

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        // Reads the Kotlin visibility of each class for apiDump, below.
        classpath(libs.kotlin.metadata.jvm)
    }
}

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

/** VERSION_NAME in gradle.properties, the one place the version is set. */
val libraryVersion: String = providers.gradleProperty("VERSION_NAME").get()

android {
    namespace = "app.tigerduck.liveupdates"
    compileSdk = 37

    defaultConfig {
        // Below Android 16 a Live Update is an ordinary ongoing notification, which every
        // version down to this one posts.
        minSdk = 23
        // LiveUpdates.VERSION.
        buildConfigField("String", "VERSION", "\"$libraryVersion\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all { it.systemProperty("liveupdates.version", libraryVersion) }
    }
}

kotlin {
    explicitApi()
    // The public API, written to api/library.api: a change to it fails the check until the
    // file is updated, so every API change shows in its PR.
}

dependencies {
    // NotificationCompat's promoted-ongoing, short critical text and ProgressStyle.
    api(libs.androidx.core)
    testImplementation(libs.junit)
    // The notification as posted, and NotificationManager, on the JVM.
    testImplementation(libs.robolectric)
}

// Released to Maven Central as app.tigerduck:live-updates-compat:<VERSION_NAME>, signed, by the
// release workflow when dev reaches main (tagged v<VERSION_NAME>). The app.tigerduck namespace is
// verified there, so no one else can publish under it.
//
// JitPack still builds a branch or tag for trying it out, with -Pgroup and -Pversion, giving
// com.github.tigerduck-app:live-updates-compat:dev-SNAPSHOT for the dev branch; that is the only
// place those two come from.
mavenPublishing {
    val passed = gradle.startParameter.projectProperties
    coordinates(passed["group"] ?: "app.tigerduck", "live-updates-compat", passed["version"] ?: libraryVersion)
    configure(
        AndroidSingleVariantLibrary(
            // Kotlin, which javadoc cannot read; Central asks for the jar, and the sources jar is
            // what an IDE shows.
            javadocJar = JavadocJar.Empty(),
            sourcesJar = SourcesJar.Sources(),
            variant = "release",
        ),
    )
    // Released as soon as Central has validated it, and the build waits until it is published,
    // so the workflow tags only what anyone can already download.
    publishToMavenCentral(automaticRelease = true, validateDeployment = DeploymentValidation.PUBLISHED)
    // Only where the key is given, the release workflow: a local or JitPack build has none.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    pom {
        name.set("live-updates-compat")
        description.set(
            "One Android Live Update (a promoted ongoing notification) that shows " +
                "correctly on every major Android skin.",
        )
        url.set("https://github.com/tigerduck-app/live-updates-compat")
        licenses {
            license {
                name.set("Apache License 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("tigerduck-app")
                name.set("tigerduck-app")
                url.set("https://github.com/tigerduck-app")
            }
        }
        scm {
            url.set("https://github.com/tigerduck-app/live-updates-compat")
            connection.set("scm:git:https://github.com/tigerduck-app/live-updates-compat.git")
            developerConnection.set("scm:git:ssh://git@github.com/tigerduck-app/live-updates-compat.git")
        }
    }
}

// The public API, kept in api/library.api: each public class as javap prints its public
// members, less what Kotlin marks internal. Kotlin's `internal` is public in bytecode, so the
// Kotlin metadata decides: an internal class is left out, and so is an internal member, whose
// JVM name Kotlin ends in `$<module>`, and so are the compiler's `access$` accessors. apiCheck (part of check) fails when the file differs, so
// every change to the API shows in its PR; apiDump writes it. Neither Kotlin's own ABI dump nor
// the binary-compatibility-validator sees the classes under AGP's built-in Kotlin.
val apiFile: File = layout.projectDirectory.file("api/library.api").asFile
val releaseClasses: Provider<RegularFile> = layout.buildDirectory.file(
    "intermediates/compile_library_classes_jar/release/bundleLibCompileToJarRelease/classes.jar",
)
val androidJar: Provider<List<RegularFile>> = androidComponents.sdkComponents.bootClasspath
val javap: String = File(System.getProperty("java.home"), "bin/javap").path

/** Whether a class Kotlin compiled is part of the public API. */
fun isPublic(metadata: Metadata): Boolean = when (val read = KotlinClassMetadata.readLenient(metadata)) {
    is KotlinClassMetadata.Class -> read.kmClass.visibility == Visibility.PUBLIC
    is KotlinClassMetadata.FileFacade ->
        read.kmPackage.functions.any { it.visibility == Visibility.PUBLIC } ||
            read.kmPackage.properties.any { it.visibility == Visibility.PUBLIC }
    else -> false
}

val internalMember = Regex("\\$" + Regex.escape(project.name) + "\\b")

fun publicApi(jar: File, platform: List<File>): String {
    val names = ZipFile(jar).use { zip ->
        zip.entries().asSequence()
            .map { it.name }
            .filter { it.endsWith(".class") && !it.startsWith("META-INF/") }
            .map { it.removeSuffix(".class").replace('/', '.') }
            .filterNot { it.substringAfterLast('.').let { simple -> simple == "R" || simple.startsWith("R$") } }
            .sorted()
            .toList()
    }
    val loader = URLClassLoader((listOf(jar) + platform).map { it.toURI().toURL() }.toTypedArray(), Metadata::class.java.classLoader)
    val public = loader.use {
        names.filter { name ->
            val type = Class.forName(name, false, it)
            Modifier.isPublic(type.modifiers) &&
                (type.getAnnotation(Metadata::class.java)?.let(::isPublic) ?: true)
        }
    }
    val process = ProcessBuilder(listOf(javap, "-public", "-cp", jar.path) + public)
        .redirectErrorStream(true)
        .start()
    val out = process.inputStream.bufferedReader().readText()
    check(process.waitFor() == 0) { out }
    return out.lineSequence()
        // Internal members, which Kotlin names `<name>$<module>`, and the compiler's accessors.
        .filterNot { it.startsWith("Compiled from") || internalMember.containsMatchIn(it) || "access$" in it }
        .joinToString("\n")
}

val apiDump = tasks.register("apiDump") {
    group = "verification"
    description = "Writes the public API to api/library.api."
    dependsOn("bundleLibCompileToJarRelease")
    doLast {
        apiFile.parentFile.mkdirs()
        apiFile.writeText(publicApi(releaseClasses.get().asFile, androidJar.get().map { it.asFile }))
    }
}

val apiCheck = tasks.register("apiCheck") {
    group = "verification"
    description = "Fails when the public API differs from api/library.api."
    dependsOn("bundleLibCompileToJarRelease")
    doLast {
        val now = publicApi(releaseClasses.get().asFile, androidJar.get().map { it.asFile })
        if (!apiFile.exists() || apiFile.readText() != now) {
            throw GradleException(
                "The public API changed. Run ./gradlew :library:apiDump and commit library/api/library.api.",
            )
        }
    }
}

tasks.named("check") { dependsOn(apiCheck) }
