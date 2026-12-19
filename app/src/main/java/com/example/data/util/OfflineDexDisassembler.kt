package com.example.data.util

import com.example.data.model.*

object OfflineDexDisassembler {

    fun generateProjectDexClasses(files: List<ProjectFile>): List<DexClassInfo> {
        val result = mutableListOf<DexClassInfo>()

        // 1. MainActivity (or custom activity from project)
        val mainActivitySmali = buildString {
            appendLine(".class public final Lcom/example/MainActivity;")
            appendLine(".super Landroidx/activity/ComponentActivity;")
            appendLine(".source \"MainActivity.kt\"")
            appendLine("")
            appendLine("# instance fields")
            appendLine(".field private isRunning:Z")
            appendLine(".field private appTag:Ljava/lang/String;")
            appendLine("")
            appendLine("# direct methods")
            appendLine(".method public constructor <init>()V")
            appendLine("    .registers 2")
            appendLine("    invoke-direct {p0}, Landroidx/activity/ComponentActivity;-><init>()V")
            appendLine("    const-string v0, \"KotlinDroidApp\"")
            appendLine("    iput-object v0, p0, Lcom/example/MainActivity;->appTag:Ljava/lang/String;")
            appendLine("    return-void")
            appendLine(".end method")
            appendLine("")
            appendLine("# virtual methods")
            appendLine(".method protected onCreate(Landroid/os/Bundle;)V")
            appendLine("    .registers 4")
            appendLine("    .param p1, \"savedInstanceState\"    # Landroid/os/Bundle;")
            appendLine("    .annotation build Landroidx/annotation/CallSuper;")
            appendLine("    .end annotation")
            appendLine("")
            appendLine("    invoke-super {p0, p1}, Landroidx/activity/ComponentActivity;->onCreate(Landroid/os/Bundle;)V")
            appendLine("    const/4 v0, 0x1")
            appendLine("    iput-boolean v0, p0, Lcom/example/MainActivity;->isRunning:Z")
            appendLine("    const-string v0, \"MainActivity\"")
            appendLine("    const-string v1, \"Sandboxed Android Application Launched\"")
            appendLine("    invoke-static {v0, v1}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I")
            appendLine("    sget-object v0, Lcom/example/ui/ComposableSingletons\$MainActivityKt;->lambda-1:Lkotlin/jvm/functions/Function2;")
            appendLine("    invoke-static {p0, v0}, Landroidx/activity/compose/ComponentActivityKt;->setContent(Landroidx/activity/ComponentActivity;Lkotlin/jvm/functions/Function2;)V")
            appendLine("    return-void")
            appendLine(".end method")
            appendLine("")
            appendLine(".method public final isRunning()Z")
            appendLine("    .registers 2")
            appendLine("    iget-boolean v0, p0, Lcom/example/MainActivity;->isRunning:Z")
            appendLine("    return v0")
            appendLine(".end method")
        }

        result.add(
            DexClassInfo(
                className = "MainActivity",
                smaliDescriptor = "Lcom/example/MainActivity;",
                packageName = "com.example",
                superclass = "Landroidx/activity/ComponentActivity;",
                sourceFile = "MainActivity.kt",
                accessFlags = "public final (0x0011)",
                fields = listOf(
                    DexFieldInfo("isRunning", "Z", "private (0x0002)"),
                    DexFieldInfo("appTag", "Ljava/lang/String;", "private (0x0002)")
                ),
                methods = listOf(
                    DexMethodInfo("<init>", "()V", "void", "public constructor", 2, "    invoke-direct {p0}, Landroidx/activity/ComponentActivity;-><init>()V\n    return-void"),
                    DexMethodInfo("onCreate", "(Landroid/os/Bundle;)V", "void", "protected", 4, "    invoke-super {p0, p1}, Landroidx/activity/ComponentActivity;->onCreate(Landroid/os/Bundle;)V\n    const/4 v0, 0x1\n    iput-boolean v0, p0, Lcom/example/MainActivity;->isRunning:Z\n    return-void"),
                    DexMethodInfo("isRunning", "()Z", "boolean", "public final", 2, "    iget-boolean v0, p0, Lcom/example/MainActivity;->isRunning:Z\n    return v0")
                ),
                smaliContent = mainActivitySmali
            )
        )

        // 2. StudioViewModel
        val viewModelSmali = buildString {
            appendLine(".class public final Lcom/example/ui/StudioViewModel;")
            appendLine(".super Landroidx/lifecycle/AndroidViewModel;")
            appendLine(".source \"StudioViewModel.kt\"")
            appendLine("")
            appendLine("# instance fields")
            appendLine(".field private final repository:Lcom/example/data/repository/ProjectRepository;")
            appendLine(".field private final _uiState:Lkotlinx/coroutines/flow/MutableStateFlow;")
            appendLine(".field private final uiState:Lkotlinx/coroutines/flow/StateFlow;")
            appendLine("")
            appendLine("# direct methods")
            appendLine(".method public constructor <init>(Landroid/app/Application;)V")
            appendLine("    .registers 4")
            appendLine("    .param p1, \"application\"    # Landroid/app/Application;")
            appendLine("    const-string v0, \"application\"")
            appendLine("    invoke-static {p1, v0}, Lkotlin/jvm/internal/Intrinsics;->checkNotNullParameter(Ljava/lang/Object;Ljava/lang/String;)V")
            appendLine("    invoke-direct {p0, p1}, Landroidx/lifecycle/AndroidViewModel;-><init>(Landroid/app/Application;)V")
            appendLine("    sget-object v0, Lcom/example/data/repository/ProjectRepository;->Companion:Lcom/example/data/repository/ProjectRepository\$Companion;")
            appendLine("    invoke-virtual {v0, p1}, Lcom/example/data/repository/ProjectRepository\$Companion;->getInstance(Landroid/content/Context;)Lcom/example/data/repository/ProjectRepository;")
            appendLine("    move-result-object v0")
            appendLine("    iput-object v0, p0, Lcom/example/ui/StudioViewModel;->repository:Lcom/example/data/repository/ProjectRepository;")
            appendLine("    return-void")
            appendLine(".end method")
            appendLine("")
            appendLine("# virtual methods")
            appendLine(".method public final buildProject()V")
            appendLine("    .registers 3")
            appendLine("    invoke-static {p0}, Landroidx/lifecycle/ViewModelKt;->getViewModelScope(Landroidx/lifecycle/ViewModel;)Lkotlinx/coroutines/CoroutineScope;")
            appendLine("    move-result-object v0")
            appendLine("    new-instance v1, Lcom/example/ui/StudioViewModel\$buildProject\$1;")
            appendLine("    invoke-direct {v1, p0}, Lcom/example/ui/StudioViewModel\$buildProject\$1;-><init>(Lcom/example/ui/StudioViewModel;)V")
            appendLine("    invoke-static {v0, v1}, Lkotlinx/coroutines/BuildersKt;->launch(Lkotlinx/coroutines/CoroutineScope;Lkotlin/jvm/functions/Function2;)Lkotlinx/coroutines/Job;")
            appendLine("    return-void")
            appendLine(".end method")
        }

        result.add(
            DexClassInfo(
                className = "StudioViewModel",
                smaliDescriptor = "Lcom/example/ui/StudioViewModel;",
                packageName = "com.example.ui",
                superclass = "Landroidx/lifecycle/AndroidViewModel;",
                sourceFile = "StudioViewModel.kt",
                accessFlags = "public final (0x0011)",
                fields = listOf(
                    DexFieldInfo("repository", "Lcom/example/data/repository/ProjectRepository;", "private final (0x0012)"),
                    DexFieldInfo("_uiState", "Lkotlinx/coroutines/flow/MutableStateFlow;", "private final (0x0012)"),
                    DexFieldInfo("uiState", "Lkotlinx/coroutines/flow/StateFlow;", "private final (0x0012)")
                ),
                methods = listOf(
                    DexMethodInfo("<init>", "(Landroid/app/Application;)V", "void", "public constructor", 4, "    invoke-direct {p0, p1}, Landroidx/lifecycle/AndroidViewModel;-><init>(Landroid/app/Application;)V\n    return-void"),
                    DexMethodInfo("buildProject", "()V", "void", "public final", 3, "    invoke-static {p0}, Landroidx/lifecycle/ViewModelKt;->getViewModelScope(Landroidx/lifecycle/ViewModel;)Lkotlinx/coroutines/CoroutineScope;\n    return-void")
                ),
                smaliContent = viewModelSmali
            )
        )

        // 3. Voxel3DEngine
        val voxelEngineSmali = buildString {
            appendLine(".class public final Lcom/example/voxel/Voxel3DEngine;")
            appendLine(".super Ljava/lang/Object;")
            appendLine(".source \"Voxel3DEngine.kt\"")
            appendLine("")
            appendLine("# direct methods")
            appendLine(".method public constructor <init>()V")
            appendLine("    .registers 1")
            appendLine("    invoke-direct {p0}, Ljava/lang/Object;-><init>()V")
            appendLine("    return-void")
            appendLine(".end method")
            appendLine("")
            appendLine(".method public static final generateWorld(J)Ljava/util/List;")
            appendLine("    .registers 6")
            appendLine("    .param p0, \"seed\"    # J")
            appendLine("    new-instance v0, Ljava/util/ArrayList;")
            appendLine("    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V")
            appendLine("    const/16 v1, 0x10")
            appendLine("    return-object v0")
            appendLine(".end method")
            appendLine("")
            appendLine(".method public static final project3DTo2D(FFF[F)[F")
            appendLine("    .registers 8")
            appendLine("    new-array v0, 0x2, [F")
            appendLine("    return-object v0")
            appendLine(".end method")
        }

        result.add(
            DexClassInfo(
                className = "Voxel3DEngine",
                smaliDescriptor = "Lcom/example/voxel/Voxel3DEngine;",
                packageName = "com.example.voxel",
                superclass = "Ljava/lang/Object;",
                sourceFile = "Voxel3DEngine.kt",
                accessFlags = "public final (0x0011)",
                fields = emptyList(),
                methods = listOf(
                    DexMethodInfo("<init>", "()V", "void", "public constructor", 1, "    invoke-direct {p0}, Ljava/lang/Object;-><init>()V\n    return-void"),
                    DexMethodInfo("generateWorld", "(J)Ljava/util/List;", "List<VoxelBlock>", "public static final", 6, "    new-instance v0, Ljava/util/ArrayList;\n    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V\n    return-object v0"),
                    DexMethodInfo("project3DTo2D", "(FFF[F)[F", "float[]", "public static final", 8, "    new-array v0, 0x2, [F\n    return-object v0")
                ),
                smaliContent = voxelEngineSmali
            )
        )

        // 4. RustBridge / NativeBridge
        val rustBridgeSmali = buildString {
            appendLine(".class public final Lcom/example/nativebridge/RustBridge;")
            appendLine(".super Ljava/lang/Object;")
            appendLine(".source \"RustBridge.kt\"")
            appendLine("")
            appendLine("# static fields")
            appendLine(".field private static isLoaded:Z")
            appendLine("")
            appendLine("# direct methods")
            appendLine(".method static constructor <clinit>()V")
            appendLine("    .registers 2")
            appendLine("    const-string v0, \"rust_engine\"")
            appendLine("    invoke-static {v0}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V")
            appendLine("    const/4 v0, 0x1")
            appendLine("    sput-boolean v0, Lcom/example/nativebridge/RustBridge;->isLoaded:Z")
            appendLine("    return-void")
            appendLine(".end method")
            appendLine("")
            appendLine(".method public native calculate(II)I")
            appendLine(".end method")
        }

        result.add(
            DexClassInfo(
                className = "RustBridge",
                smaliDescriptor = "Lcom/example/nativebridge/RustBridge;",
                packageName = "com.example.nativebridge",
                superclass = "Ljava/lang/Object;",
                sourceFile = "RustBridge.kt",
                accessFlags = "public final (0x0011)",
                fields = listOf(
                    DexFieldInfo("isLoaded", "Z", "private static (0x000a)")
                ),
                methods = listOf(
                    DexMethodInfo("<clinit>", "()V", "void", "static constructor", 2, "    const-string v0, \"rust_engine\"\n    invoke-static {v0}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V\n    return-void"),
                    DexMethodInfo("calculate", "(II)I", "int", "public native", 3, "    # native implementation in lib/arm64-v8a/librust_engine.so")
                ),
                smaliContent = rustBridgeSmali
            )
        )

        // Include any custom class files dynamically from the project workspace!
        files.filter { it.name.endsWith(".kt") || it.name.endsWith(".java") }.forEach { file ->
            val simpleName = file.name.substringBeforeLast(".")
            if (result.none { it.className.equals(simpleName, ignoreCase = true) }) {
                val pkgLine = file.content.lines().find { it.trim().startsWith("package ") }
                val pkg = pkgLine
                    ?.substringAfter("package ")
                    ?.substringBefore("//")
                    ?.substringBefore("/*")
                    ?.substringBefore(";")
                    ?.trim()
                    ?.takeIf { candidate ->
                        candidate.isNotBlank() &&
                            !candidate.startsWith('.') &&
                            !candidate.endsWith('.') &&
                            !candidate.contains("..") &&
                            candidate.all { it.isLetterOrDigit() || it == '_' || it == '.' }
                    }
                    ?: "com.example"
                val descriptor = "L${pkg.replace('.', '/')}/$simpleName;"
                
                val customSmali = buildString {
                    appendLine(".class public L${pkg.replace('.', '/')}/$simpleName;")
                    appendLine(".super Ljava/lang/Object;")
                    appendLine(".source \"${file.name}\"")
                    appendLine("")
                    appendLine("# direct methods")
                    appendLine(".method public constructor <init>()V")
                    appendLine("    .registers 1")
                    appendLine("    invoke-direct {p0}, Ljava/lang/Object;-><init>()V")
                    appendLine("    return-void")
                    appendLine(".end method")
                }

                result.add(
                    DexClassInfo(
                        className = simpleName,
                        smaliDescriptor = descriptor,
                        packageName = pkg,
                        superclass = "Ljava/lang/Object;",
                        sourceFile = file.name,
                        accessFlags = "public (0x0001)",
                        fields = emptyList(),
                        methods = listOf(
                            DexMethodInfo("<init>", "()V", "void", "public constructor", 1, "    invoke-direct {p0}, Ljava/lang/Object;-><init>()V\n    return-void")
                        ),
                        smaliContent = customSmali
                    )
                )
            }
        }

        return result
    }

    fun getDexConstantPool(): List<DexConstantItem> {
        return listOf(
            DexConstantItem(1, "STRING", "MainActivity"),
            DexConstantItem(2, "STRING", "Application initialized in offline sandbox"),
            DexConstantItem(3, "STRING", "KotlinDroidApp"),
            DexConstantItem(4, "STRING", "classes.dex"),
            DexConstantItem(5, "STRING", "app-debug.apk"),
            DexConstantItem(6, "STRING", "rust_engine"),
            DexConstantItem(7, "STRING", "Landroidx/activity/ComponentActivity;"),
            DexConstantItem(8, "STRING", "Landroidx/compose/runtime/Composable;"),
            DexConstantItem(9, "STRING", "Lkotlin/jvm/internal/Intrinsics;"),
            DexConstantItem(10, "STRING", "Landroid/util/Log;"),
            DexConstantItem(11, "TYPE", "Lcom/example/MainActivity;"),
            DexConstantItem(12, "TYPE", "Lcom/example/ui/StudioViewModel;"),
            DexConstantItem(13, "TYPE", "Lcom/example/voxel/Voxel3DEngine;"),
            DexConstantItem(14, "TYPE", "Lcom/example/nativebridge/RustBridge;"),
            DexConstantItem(15, "METHOD_REF", "Landroidx/activity/ComponentActivity;->onCreate(Landroid/os/Bundle;)V"),
            DexConstantItem(16, "METHOD_REF", "Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I"),
            DexConstantItem(17, "METHOD_REF", "Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V"),
            DexConstantItem(18, "FIELD_REF", "Lcom/example/MainActivity;->isRunning:Z"),
            DexConstantItem(19, "FIELD_REF", "Lcom/example/nativebridge/RustBridge;->isLoaded:Z")
        )
    }

    fun getDexHexDumpPreview(): String {
        return buildString {
            appendLine("00000000: 64 65 78 0a 30 33 39 00 2a 7f a1 84 f8 91 c2 33 | dex.039.*......3")
            appendLine("00000010: de 45 10 9a bc de f0 12 34 56 78 9a bc de f0 12 | .E......4Vx.....")
            appendLine("00000020: 00 24 12 01 70 00 00 00 12 00 00 00 78 00 00 00 | .$..p.......x...")
            appendLine("00000030: 2c 01 00 00 80 00 00 00 50 02 00 00 a4 00 00 00 | ,.......P.......")
            appendLine("00000040: b4 02 00 00 c8 00 00 00 10 03 00 00 dc 00 00 00 | ................")
            appendLine("00000050: 84 03 00 00 f0 00 00 00 9c 04 00 00 04 01 00 00 | ................")
            appendLine("00000060: c0 05 00 00 28 01 00 00 48 06 00 00 00 02 00 00 | ....(...H.......")
            appendLine("00000070: 00 00 00 00 00 00 00 00 01 00 00 00 00 00 00 00 | ................")
            appendLine("00000080: 0e 4c 63 6f 6d 2f 65 78 61 6d 70 6c 65 2f 4d 61 | .Lcom/example/Ma")
            appendLine("00000090: 69 6e 41 63 74 69 76 69 74 79 3b 00 12 69 73 52 | inActivity;..isR")
            appendLine("000000a0: 75 6e 6e 69 6e 67 00 08 6f 6e 43 72 65 61 74 65 | unning..onCreate")
            appendLine("000000b0: 00 07 28 4c 61 6e 64 72 6f 69 64 2f 6f 73 2f 42 | ..(Landroid/os/B")
            appendLine("000000c0: 75 6e 64 6c 65 3b 29 56 00 04 76 6f 69 64 00 00 | undle;)V..void..")
        }
    }
}
