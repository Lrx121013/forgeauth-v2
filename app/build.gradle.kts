import java.util.Properties

plugins {
    id("com.android.application")
    // ⚠️ 无 org.jetbrains.kotlin.android（源文档 §13-2 / spec D-08）：AGP 9.5 内置 Kotlin。
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// ---- 云配置全部来自 CI secrets（spec D-13 / C-05）；缺省空串 → 云模块惰性禁用 ----
val cloudProps = Properties().apply {
    val f = rootProject.file("cloud.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun cloudVal(name: String): String =
    (System.getenv(name) ?: cloudProps.getProperty(name) ?: "").replace("\"", "\\\"")

android {
    namespace = "com.lrxstudio.forgeauth"
    compileSdk = 37                        // miuix 0.9.4 AAR 硬约束（§13-1），不得下调

    defaultConfig {
        applicationId = "com.lrxstudio.forgeauth"
        minSdk = 32                        // Android 12+（C-02，取代源文档 §2 的 29）
        targetSdk = 36
        versionCode = 100                  // C-03
        versionName = "2.0.0"              // C-03

        buildConfigField("String", "SUPABASE_URL", "\"${cloudVal("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${cloudVal("SUPABASE_ANON_KEY")}\"")

        vectorDrawables { useSupportLibrary = true }
    }

    // keystore：secrets/本地文件存在则用发布签名，否则 debug 兜底（源文档 §11）
    signingConfigs {
        create("releaseCfg") {
            val propsFile = rootProject.file("keystore.properties")
            val props = if (propsFile.exists()) Properties().apply { propsFile.inputStream().use { load(it) } } else null
            val ksPath = System.getenv("KEYSTORE_PATH") ?: props?.getProperty("storeFile")
            if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: props?.getProperty("storePassword")
                keyAlias = System.getenv("KEY_ALIAS") ?: props?.getProperty("keyAlias")
                keyPassword = System.getenv("KEY_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
                    ?: props?.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // debug 也不开混淆，保持与 release 行为一致，减少一类差异
            isMinifyEnabled = false
        }
        getByName("release") {
            // ⚠️ 源文档 §13-3 / spec D-24：R8 全模式导致 ContentProvider 阶段启动闪退，
            //    最终方案 = 关闭混淆（D-21 体积不设上限）。keep 规则保留仅作防线。
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val sc = signingConfigs.getByName("releaseCfg")
            // CI 兜底（§11）：无 KEYSTORE secrets 时用 debug 签名出「可安装」包——
            // 不签名的 release APK 在设备上就是「解析包时出现问题」
            signingConfig = if (sc.storeFile != null) sc else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))

    // Compose（JB 总线 1.12.0，与 miuix 对齐 — §2）。
    // ⚠️ compose.* 访问器在 AGP9/JB 插件下已弃用（提示直接指定依赖），照提示改为显式坐标。
    // C-07：org.jetbrains.compose.material3:material3:1.12.0 在 Maven Central/镜像均不存在
    //       （JB 该版本未发布 m3 包装层；其 alpha 仅到 1.12.0-alpha03），改用 androidx 直依。
    implementation("org.jetbrains.compose.runtime:runtime:1.12.0")
    implementation("org.jetbrains.compose.foundation:foundation:1.12.0")
    implementation("androidx.compose.material3:material3:1.5.0")   // androidx google() 最新稳定
    implementation("androidx.compose.material:material-icons-extended:1.7.3") // 插件同款钉版
    implementation("org.jetbrains.compose.ui:ui:1.12.0")
    implementation("org.jetbrains.compose.components:components-resources:1.12.0")

    // Miuix 0.9.4（HyperOS 主题，Apache-2.0）
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.4")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.6")
    implementation("androidx.fragment:fragment-ktx:1.8.9")          // BiometricPrompt 需 FragmentActivity 宿主

    implementation("androidx.glance:glance-appwidget:1.1.1")        // §13-5 API 限制

    implementation("com.journeyapps:zxing-android-embedded:4.3.0")  // §13-9 无 setDesiredBeamWidth

    implementation("androidx.biometric:biometric:1.1.0")            // §13-4 要求 FragmentActivity

    implementation("androidx.datastore:datastore-preferences:1.1.1") // §13-6 多实例同名会崩

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
}
