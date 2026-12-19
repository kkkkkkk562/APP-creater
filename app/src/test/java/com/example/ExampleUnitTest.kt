package com.example

import com.example.data.model.FileLanguage
import com.example.data.model.ModuleType
import com.example.data.model.ProjectFile
import com.example.data.repository.ZipModuleImporter
import com.example.voxel.Voxel3DEngine
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun projectFile_languageDetection_isAccurate() {
    val ktFile = ProjectFile(path = "Main.kt", name = "Main.kt", content = "")
    assertEquals(FileLanguage.KOTLIN, ktFile.language)

    val gradleFile = ProjectFile(path = "build.gradle.kts", name = "build.gradle.kts", content = "")
    assertEquals(FileLanguage.GRADLE, gradleFile.language)

    val cppFile = ProjectFile(path = "native.cpp", name = "native.cpp", content = "")
    assertEquals(FileLanguage.CPP, cppFile.language)

    val rustFile = ProjectFile(path = "lib.rs", name = "lib.rs", content = "")
    assertEquals(FileLanguage.RUST, rustFile.language)

    val xmlFile = ProjectFile(path = "layout.xml", name = "layout.xml", content = "")
    assertEquals(FileLanguage.XML, xmlFile.language)
  }

  @Test
  fun voxelEngine_generatesValidTerrain() {
    val blocks = Voxel3DEngine.generateWorld(sizeX = 8, sizeY = 8, sizeZ = 8, seed = 12345L)
    assertTrue("Voxel world should generate blocks", blocks.isNotEmpty())
    assertTrue("Voxel world should have multiple block types", blocks.values.distinct().size > 2)
  }

  @Test
  fun zipModuleImporter_createsAndUnzipsArchive() {
    val bytes = ZipModuleImporter.createSampleArchive(ModuleType.CPP_NDK, "physics_cxx")
    val result = ZipModuleImporter.importArchive("physics_cxx.zip", ByteArrayInputStream(bytes))
    assertEquals("physics_cxx", result.module.name)
    assertEquals(ModuleType.CPP_NDK, result.module.type)
    assertTrue("Should extract files from archive", result.extractedFiles.isNotEmpty())
  }

  @Test
  fun testAllJavaDailyModules_extractCorrectlyAndAreFunctional() {
    val javaModules = listOf(
      "Java-Json-Parser" to listOf("SimpleJson.java", "JsonObject.java"),
      "Java-Date-Formatter" to listOf("DateHelper.java"),
      "Java-AES-Crypto" to listOf("AesSecurity.java"),
      "Java-CSV-Toolkit" to listOf("CsvToolkit.java")
    )

    for ((modName, expectedFiles) in javaModules) {
      val zipBytes = ZipModuleImporter.createSampleArchive(ModuleType.JAVA_KOTLIN_LIB, modName)
      assertTrue("$modName zip payload should not be empty", zipBytes.isNotEmpty())

      val importResult = ZipModuleImporter.importArchive("$modName.zip", ByteArrayInputStream(zipBytes))
      assertEquals(modName, importResult.module.name)
      assertEquals(ModuleType.JAVA_KOTLIN_LIB, importResult.module.type)
      assertTrue("$modName should contain files", importResult.extractedFiles.isNotEmpty())

      for (expectedFile in expectedFiles) {
        val found = importResult.extractedFiles.any { it.name == expectedFile && it.content.length > 50 }
        assertTrue("Module $modName must contain functional file $expectedFile with code", found)
      }
    }
  }

  @Test
  fun testAllKotlinDailyModules_extractCorrectlyAndAreFunctional() {
    val kotlinModules = listOf(
      "Kotlin-Validation-Kit" to listOf("FormValidator.kt", "ValidationResult.kt"),
      "Kotlin-Network-Cache" to listOf("LruCacheHelper.kt", "DataResource.kt"),
      "Kotlin-Async-Flow" to listOf("FlowUtils.kt")
    )

    for ((modName, expectedFiles) in kotlinModules) {
      val zipBytes = ZipModuleImporter.createSampleArchive(ModuleType.JAVA_KOTLIN_LIB, modName)
      assertTrue("$modName zip payload should not be empty", zipBytes.isNotEmpty())

      val importResult = ZipModuleImporter.importArchive("$modName.zip", ByteArrayInputStream(zipBytes))
      assertEquals(modName, importResult.module.name)
      assertEquals(ModuleType.JAVA_KOTLIN_LIB, importResult.module.type)
      assertTrue("$modName should contain files", importResult.extractedFiles.isNotEmpty())

      for (expectedFile in expectedFiles) {
        val found = importResult.extractedFiles.any { it.name == expectedFile && it.content.length > 50 }
        assertTrue("Module $modName must contain functional file $expectedFile with code", found)
      }
    }
  }

  @Test
  fun testAllRustDailyModules_extractCorrectlyAndAreFunctional() {
    val rustModules = listOf(
      "Rust-SIMD-Math" to listOf("Cargo.toml", "lib.rs", "RustMath.kt"),
      "Rust-Fast-Hasher" to listOf("Cargo.toml", "lib.rs", "RustHasher.kt"),
      "Rust-Image-Compressor" to listOf("Cargo.toml", "lib.rs", "RustImage.kt")
    )

    for ((modName, expectedFiles) in rustModules) {
      val zipBytes = ZipModuleImporter.createSampleArchive(ModuleType.RUST_CRATE, modName)
      assertTrue("$modName zip payload should not be empty", zipBytes.isNotEmpty())

      val importResult = ZipModuleImporter.importArchive("$modName.zip", ByteArrayInputStream(zipBytes))
      assertEquals(modName, importResult.module.name)
      assertEquals(ModuleType.RUST_CRATE, importResult.module.type)
      assertTrue("$modName should contain files", importResult.extractedFiles.isNotEmpty())

      for (expectedFile in expectedFiles) {
        val found = importResult.extractedFiles.any { it.name == expectedFile && it.content.length > 20 }
        assertTrue("Module $modName must contain functional file $expectedFile with code", found)
      }
    }
  }
}

