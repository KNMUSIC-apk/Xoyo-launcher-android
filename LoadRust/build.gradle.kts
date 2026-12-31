plugins {
    alias(libs.plugins.android.library)
}

/*
 * Module thuần jniLibs bằng Rust cho bước LOAD: giải nén gói runtime ở lần
 * khởi động đầu tiên thật nhanh (xem RuntimePack.extractZip trong app).
 * Thư viện chỉ được nạp (System.loadLibrary "xoyoload") khi tới bước load đó
 * và không tham gia đường chơi game — luồng code Kotlin gọi qua
 * XoyoLoadNative nằm ở app module.
 */
android {
    namespace = "com.movtery.xoyoload"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

/*
 * Rust 交叉编译：经 cargo-ndk 构建 cdylib 并注入 jniLibs。
 * 需要本机安装 rustup、cargo-ndk（cargo install cargo-ndk），
 * 以及四个 Android target（rustup target add <triple>）。
 */
val rustAbis = mapOf(
    "arm64-v8a" to "aarch64-linux-android",
    "armeabi-v7a" to "armv7-linux-androideabi",
    "x86" to "i686-linux-android",
    "x86_64" to "x86_64-linux-android",
)
val loadJniLibs = layout.buildDirectory.dir("loadrust-jniLibs")

val cargoBuild = tasks.register("cargoBuild") {
    group = "build"
    description = "Cross-compiles the xoyoload Rust core (cdylib) for all ABIs via cargo-ndk."
    inputs.dir("rust/src")
    inputs.file("rust/Cargo.toml")
    outputs.dir(loadJniLibs)
    doLast {
        fun tool(command: String, args: List<String>): String? = try {
            val process = ProcessBuilder(listOf(command) + args)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            if (process.exitValue() == 0) output.trim() else null
        } catch (_: java.io.IOException) {
            null
        }

        if (tool("cargo", listOf("--version")) == null) {
            throw GradleException(
                "Rust toolchain is required to build LoadRust. Install it from https://rustup.rs and retry."
            )
        }
        if (tool("cargo", listOf("ndk", "--version")) == null) {
            throw GradleException(
                "cargo-ndk is required to build LoadRust. Install it with: cargo install cargo-ndk"
            )
        }
        val installedTargets = tool("rustup", listOf("target", "list", "--installed")) ?: ""
        val missing = rustAbis.values.filter { triple -> !installedTargets.contains(triple) }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Missing Rust Android targets for LoadRust. Install them with: rustup target add ${missing.joinToString(" ")}"
            )
        }

        val outDir = loadJniLibs.get().asFile.apply { mkdirs() }
        val command = listOf(
            "cargo", "ndk",
            "--platform", "26",
            "--output-dir", outDir.absolutePath,
        ) + rustAbis.values.flatMap { listOf("--target", it) } +
            listOf("build", "--release")
        val process = ProcessBuilder(command)
            .directory(project.file("rust"))
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        println(output)
        if (exit != 0) {
            throw GradleException("cargo-ndk build failed with exit code $exit.\n$output")
        }
    }
}

androidComponents {
    onVariants { variant ->
        // cargo-ndk 产物目录（build/loadrust-jniLibs/<abi>/libxoyoload.so）。
        variant.sources.jniLibs?.addStaticSourceDirectory(
            loadJniLibs.get().asFile.apply { mkdirs() }.absolutePath
        )
    }
}

tasks.named("preBuild") {
    dependsOn(cargoBuild)
}
