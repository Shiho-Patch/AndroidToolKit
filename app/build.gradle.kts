plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.refine)
}

android {
    namespace = "dev.xw.androidtoolkit"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.xw.androidtoolkit"
        minSdk = 29
        targetSdk = 36
        versionCode = 25123101 // 版本号格式：YYYYMMDDXX
        versionName = "1.31.0" // 版本名称格式：X.Y.Z

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += setOf("zh")
        // 只保留中文资源
        ndk {
            // abiFilters += listOf("armeabi-v7a", "arm64-v8a") // 只保留主流架构
        }
        externalNativeBuild {
            cmake {
                cppFlags += ""
                // Add additional flags for better 16 KB page alignment support
                // arguments += listOf(
                //     "-DANDROID_STL=c++_shared"
                // )
            }
        }
    }

    buildTypes {
        signingConfigs {
            create("release") {
                // 发布签名配置（可根据需要修改）
                // 使用 ANDROID_SDK_HOME 环境变量指定的路径
                storeFile = file("${System.getenv("ANDROID_SDK_HOME")}/jks/sunday-123456.jks")
                storePassword = "123456"
                keyAlias = "sunday"
                keyPassword = "123456"
                enableV1Signing = true // 启用 V1 签名
                enableV2Signing = true // 启用 V2 签名
                enableV3Signing = true // 启用 V3 签名
            }
        }
         release {
            // 启用代码混淆和优化
            isMinifyEnabled = true
            isShrinkResources = true
            isZipAlignEnabled = true
            
            // 启用更激进的优化选项
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            
            // 安全配置
            isDebuggable = false
            isJniDebuggable = false
            isPseudoLocalesEnabled = false
            isRenderscriptDebuggable = false
            
            // 移除调试符号
            ndk {
                debugSymbolLevel = "NONE"
            }
            
            // 使用 release 签名配置
            signingConfig = signingConfigs.getByName("release")

        }
        getByName("debug") {
            buildConfigField("boolean", "ENABLE_SIGNATURE_CHECK", "false")
        }
        getByName("release") {
            buildConfigField("boolean", "ENABLE_SIGNATURE_CHECK", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        viewBinding = true
        aidl = true
    }

    // 自定义APK输出文件名
    applicationVariants.all {
        outputs.all {
            val outputImpl = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            
            // 从strings.xml获取app_name
            val stringsFile = File(project.projectDir, "src/main/res/values/strings.xml")
            val appName = if (stringsFile.exists()) {
                val xmlContent = stringsFile.readText()
                val regex = Regex("""<string name="app_name">(.*?)</string>""")
                regex.find(xmlContent)?.groupValues?.get(1) ?: "AndroidToolKit"
            } else {
                "AndroidToolKit"
            }
            
            val versionName = defaultConfig.versionName
            val versionCode = defaultConfig.versionCode
            val buildType = buildType.name
            
            outputImpl.outputFileName = if (buildType == "release") {
                "${appName}_${versionName}_${versionCode}.apk"
            } else {
                "${appName}_${versionName}_${versionCode}_${buildType}.apk"
            }
        }
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/CMakeLists.txt")
        }
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.gridlayout)
    
    // Navigation
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    
    // Material You 动态取色
    implementation(libs.palette)
    
    // JSON serialization
    implementation("com.google.code.gson:gson:2.10.1")
    
    // Markdown处理库
    implementation("org.commonmark:commonmark:0.25.1")
    
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    
    // Shizuku dependencies
    implementation(project(":api"))
    implementation(project(":provider"))
    compileOnly(project(":stub"))
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    implementation(libs.hidden.compat)
    compileOnly(libs.hidden.stub)
    implementation(libs.refine.runtime)
    
    // Device compatibility library
    implementation(project(":device-compat"))
}