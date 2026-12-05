// ForgeAuth v2.0 — root build script
// 构建矩阵（钉版，源文档 §2 / spec D-08）：
//   AGP 9.5.3 · Gradle 9.6.0 · JDK 17 · Kotlin 2.4.20 · Compose(JB) 1.12.0
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
    // ⚠️ 源文档 §13-2：AGP 9+ 内置 Kotlin 支持。
    //    app 模块【禁止】声明 org.jetbrains.kotlin.android —— 显式声明直接构建失败。
    kotlin("jvm") version "2.4.20" apply false            // core 纯 JVM 模块用这个（不受 §13-2 限制）
    id("org.jetbrains.compose") version "1.12.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    kotlin("plugin.serialization") version "2.4.20" apply false
}
