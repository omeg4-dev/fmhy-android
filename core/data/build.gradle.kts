import java.net.URI
import java.security.MessageDigest

// Pure Kotlin/JVM: dataset access, search and DatasetSync. No Android APIs here, so the unit tests
// run on the JVM against the real bundled SQLite (FTS5 + trigram).
plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

val embedRuntime: Configuration by configurations.creating

dependencies {
  api(libs.androidx.sqlite)
  api(libs.androidx.sqlite.bundled)
  api(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  api(libs.okhttp)
  // ONNX Runtime is supplied by the consumer: the JVM jar for the snapshot builder and tests,
  // onnxruntime-android for the GitHub app flavor. The F-Droid flavor ships without it.
  compileOnly(libs.onnxruntime.jvm)
  embedRuntime(libs.onnxruntime.jvm)

  testImplementation(libs.onnxruntime.jvm)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)
}

tasks.named<ProcessResources>("processResources") {
  from(rootProject.file("schema")) {
    include("dataset.sql", "user.sql")
  }
}

sourceSets {
  create("parityTest") {
    kotlin.srcDir("src/parityTest/kotlin")
    compileClasspath += sourceSets["main"].output + sourceSets["test"].output
    runtimeClasspath += output + compileClasspath
  }
}

val parityTestImplementation by configurations.getting {
  extendsFrom(configurations["testImplementation"], configurations["implementation"])
}
val parityTestRuntimeOnly by configurations.getting {
  extendsFrom(configurations["testRuntimeOnly"])
}

tasks.register<Test>("parityTest") {
  description = "Runs parity tests against reference Python parser output in .cache/parity"
  group = "verification"
  testClassesDirs = sourceSets["parityTest"].output.classesDirs
  classpath = sourceSets["parityTest"].runtimeClasspath
  workingDir = rootProject.rootDir
  maxHeapSize = "2g"
  testLogging {
    showStandardStreams = true
  }
}

// bge-small-en-v1.5, int8 ONNX export, pinned to one Hugging Face revision and checked by SHA-256.
// Lands in .cache/embed-assets/embed/, which the GitHub app flavor packages as assets/embed/.
val fetchEmbedModel by tasks.registering {
  description = "Downloads the semantic search model into .cache/embed-assets"
  group = "build"
  val base = "https://huggingface.co/Xenova/bge-small-en-v1.5/resolve/ea104dacec62c0de699686887e3f920caeb4f3e3"
  val files = mapOf(
    "model.onnx" to ("$base/onnx/model_quantized.onnx" to "6c9c6101a956d62dfb5e7190c538226c0c5bb9cb27b651234b6df063ee7dbfe4"),
    "vocab.txt" to ("$base/vocab.txt" to "07eced375cec144d27c900241f3e339478dec958f92fddbc551f295c992038a3"),
  )
  val dir = rootProject.file(".cache/embed-assets/embed")
  outputs.dir(dir)
  doLast {
    fun sha256(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
    dir.mkdirs()
    for ((name, source) in files) {
      val (url, sha) = source
      val target = File(dir, name)
      if (target.exists() && sha256(target) == sha) continue
      val tmp = File(dir, "$name.part")
      URI(url).toURL().openStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
      check(sha256(tmp) == sha) { "$name from $url does not match SHA-256 $sha" }
      check(tmp.renameTo(target)) { "Could not move $tmp to $target" }
    }
  }
}

tasks.register<JavaExec>("buildSnapshot") {
  description = "Builds the bundled dataset snapshot from local caches"
  group = "build"
  classpath = sourceSets["main"].runtimeClasspath + embedRuntime
  mainClass.set("io.github.omeg4dev.fmhy.data.snapshot.SnapshotBuilder")
  dependsOn(fetchEmbedModel)
  maxHeapSize = "2g"
  workingDir = rootProject.rootDir
  args(
    "--docs", ".cache/fmhy-edit/docs",
    "--rentry", ".cache/rentry-FMHYB64.html",
    "--unsafe", ".cache/filterlist-domains.txt",
    "--reasons", ".cache/filterlists-reasons.json",
    "--sitelist", ".cache/sitelist.txt",
    "--sitelist-plus", ".cache/sitelist-plus.txt",
    "--fmhy-sites", ".cache/fmhy-sites.txt",
    "--history", ".cache/state/history.sqlite",
    "--embed-model", ".cache/embed-assets/embed/model.onnx",
    "--embed-vocab", ".cache/embed-assets/embed/vocab.txt",
    "--out", "app/src/main/assets/dataset"
  )
}
