import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.fabric.loom)
}

base {
    archivesName = "krypton"
    group = "io.github.apiiidj"
    version = "1.0.0"
}

repositories {
    maven {
        name = "meteor-snapshots"
        url = uri("https://maven.meteordev.org/snapshots")
    }
    maven {
        name = "meteor-releases"
        url = uri("https://maven.meteordev.org/releases")
    }
    maven {
        name = "bawnorton"
        url = uri("https://maven.bawnorton.com/releases")
    }
    maven {
        // Hosts nether-pathfinder, which Baritone's elytra process loads on startup.
        name = "babbaj"
        url = uri("https://babbaj.github.io/maven/")
    }
    maven {
        name = "jitpack"
        url = uri("https://jitpack.io")
    }
    mavenCentral()
}

// Compile against these and bundle them jar-in-jar (Loom registers them in fabric.mod.json).
val modInclude: Configuration by configurations.creating
configurations {
    modImplementation.configure { extendsFrom(modInclude) }
    include.configure { extendsFrom(modInclude) }
}

// Upstream mod jars that Krypton ships unchanged, jar-in-jar. URLs and hashes are pinned so
// every build bundles exactly the same files; they are fetched at build time, never committed.
data class NestedJar(val fileName: String, val url: String, val sha256: String, val devMod: Boolean = true)

val nestedJars = listOf(
    NestedJar(
        "fabric-api-0.141.7+1.21.11.jar",
        "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.141.7%2B1.21.11/fabric-api-0.141.7%2B1.21.11.jar",
        "63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be"
    ),
    NestedJar(
        "baritone-meteor.jar",
        "https://maven.meteordev.org/snapshots/meteordevelopment/baritone/1.21.11-SNAPSHOT/baritone-1.21.11-20260103.131549-1.jar",
        "3e8c7ab86b7c0148f8711ca2e7cb608712dbc2a97253de0f131ec3db41a2bd3c", devMod = false
    ),
    NestedJar(
        "opsec-1.21.11+v1.1.7.1.jar",
        "https://github.com/aurickk/OpSec/releases/download/V1.1.7.1/opsec-1.21.11%2Bv1.1.7.1.jar",
        "999da53ce2c33e3a9690a63add35c13067b9b2a8a575a08e77209954e1d5fcae", devMod = false
    ),
    NestedJar(
        "glazed-1.21.11-n-17.2.jar",
        "https://github.com/realnnpg/glazed/releases/download/v17.2/glazed-1.21.11-n-17.2.jar",
        "a6a80bc654edf6bfe8c6f9eaab8ccc4d2928d45aa68a5f048f3a4bcdb2ef753b", devMod = false
    ),
    NestedJar(
        "meteor-rejects-addon-0.3.jar",
        "https://github.com/AntiCope/meteor-rejects/releases/download/latest-1.21.11/meteor-rejects-addon-0.3.jar",
        "7aa5e6c22664eeea6f2927727c82c67206c29495eebbb2e3c29e8c134278d94f", devMod = false
    ),
    NestedJar(
        "meteorist-1.21.11-2.jar",
        "https://github.com/Zgoly/Meteorist/releases/download/v1.21.11-2/meteorist-1.21.11-2.jar",
        "f83fbd14d545f69d2ebe4be3055d9ddbff03466ff1998cf76f273db51e2ad7a4", devMod = false
    ),
    NestedJar(
        "MeteorAdditions-1.2.0.jar",
        "https://github.com/JFronny/MeteorAdditions/releases/download/latest-1.21.11/MeteorAdditions-1.2.0.jar",
        "7c9c02bd31d5bc2a52c2168ac8b4590f2be53ff6281af2a14d82bbff51869754"
    ),
    NestedJar(
        "nerv-printer-1.21.11.jar",
        "https://github.com/Julflips/nerv-printer-addon/releases/download/1.21.11/nerv-printer-1.21.11.jar",
        "70afa933ac321a6861403c6c615e4f699227562bb6f68e443d61309b3cea51f4", devMod = false
    ),
    NestedJar(
        "asteroide-0.2.4-1.21.11.jar",
        "https://github.com/asteroide-development/Asteroide/releases/download/v0.2.4/asteroide-0.2.4-1.21.11.jar",
        "7adcf18171134853bd6b21b8b237e4f3ea1559b0e96f2c53b975c9496e072eb2", devMod = false
    ),
    NestedJar(
        "villager-roller-1.4.18+mc1.21.11-rev.82b8feb.jar",
        "https://github.com/maxsupermanhd/meteor-villager-roller/releases/download/1.4.18/villager-roller-1.4.18%2Bmc1.21.11-rev.82b8feb.jar",
        "32764c8e3e4abd55ed2432edc6bb28e79ec665014f9c27f9f0b24a06fb5ef088", devMod = false
    )
)

val nestedDir = layout.buildDirectory.dir("generated/nested-jars")

fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

dependencies {
    minecraft(libs.minecraft)
    mappings(variantOf(libs.yarn) { classifier("v2") })
    modImplementation(libs.fabric.loader)

    val fapi = libs.versions.fabric.api.get()
    modImplementation(fabricApi.module("fabric-key-binding-api-v1", fapi))
    modImplementation(fabricApi.module("fabric-lifecycle-events-v1", fapi))
    // Modules the bundled mods use at runtime; in dev the full Fabric API jar's nested
    // modules are not loaded, so they are declared individually here.
    modImplementation(fabricApi.module("fabric-item-group-api-v1", fapi))
    modImplementation(fabricApi.module("fabric-networking-api-v1", fapi))
    modImplementation(fabricApi.module("fabric-command-api-v2", fapi))

    modInclude("meteordevelopment:meteor-client:1.21.11-SNAPSHOT")
    modCompileOnly("meteordevelopment:orbit:0.2.4")

    // Baritone touches NetherPathfinder during BaritoneAPI's static init, so the dev client
    // crashes on startup without it. Runtime-only: in the released jar it stays nested
    // inside Baritone's own jar.
    runtimeOnly("dev.babbaj:nether-pathfinder:1.4.1")
    // Asteroide connects its chat relay at init and links Java-WebSocket eagerly; in the
    // released jar the library stays nested inside Asteroide's own jar.
    runtimeOnly("org.java-websocket:Java-WebSocket:1.5.4")
    // Glazed links its Spotify integration at addon init; same story in the released jar.
    runtimeOnly("com.github.LabyStudio:java-spotify-api:1.4.7")
    // Meteor Rejects bundles the SeedCrackerX API the same way.
    runtimeOnly("com.github.19MisterX98.SeedcrackerX:seedcrackerx-api:2.10.1") { isTransitive = false }

    val mixinsquared = "com.github.bawnorton.mixinsquared:mixinsquared-fabric:0.3.7-beta.1"
    implementation(mixinsquared)
    include(mixinsquared)

    // The bundled mods, so dev runs (and the screenshot test) load the whole bundle.
    val nestedFiles = nestedDir.get().asFile
    for (jar in nestedJars.filter { it.devMod }) {
        add("modImplementation", files(File(nestedFiles, jar.fileName)))
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

loom {
    runs {
        register("ScreenTest") {
            client()
            runDir("run-screen-test")
            vmArg("-Dkrypton.screenshots=true")
            programArg("--width")
            programArg("1920")
            programArg("--height")
            programArg("1080")
        }
    }
}

fun downloadNestedJars(dir: File) {
    dir.mkdirs()
    for (jar in nestedJars) {
        val file = File(dir, jar.fileName)
        if (file.exists() && sha256(file) == jar.sha256) continue

        println("Downloading ${jar.fileName}")
        val connection = URI.create(jar.url).toURL().openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "Krypton build")
        connection.inputStream.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }

        val actual = sha256(file)
        check(actual == jar.sha256) {
            "SHA-256 mismatch for ${jar.fileName}: expected ${jar.sha256}, got $actual (from ${jar.url})"
        }
    }
}

// Loom already wants the bundled mod files while configuring the project, so fetch them now;
// the task below then only re-verifies them.
downloadNestedJars(nestedDir.get().asFile)

val fetchNestedJars = tasks.register("fetchNestedJars") {
    description = "Downloads the pinned upstream mod jars bundled jar-in-jar."
    val outputDir = nestedDir.get().asFile
    outputs.dir(outputDir)

    doLast {
        downloadNestedJars(outputDir)
    }
}

tasks.withType<JavaCompile>().configureEach {
    dependsOn(fetchNestedJars)
}

// Loom reads the downloaded jars when it builds its remap classpath. Declaring the producer
// explicitly keeps Gradle's task-input validation happy on a clean build.
tasks.matching { it.name == "generateRemapClasspath" }.configureEach {
    dependsOn(fetchNestedJars)
}

tasks.processResources {
    dependsOn(fetchNestedJars)
    from(nestedDir) {
        into("META-INF/jars")
    }
    filesMatching("fabric.mod.json") {
        expand(mapOf("version" to project.version.toString()))
    }
    inputs.properties(mapOf("version" to project.version.toString()))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
