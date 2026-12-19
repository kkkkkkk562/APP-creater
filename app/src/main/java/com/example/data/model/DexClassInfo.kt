package com.example.data.model

data class DexFieldInfo(
    val name: String,
    val type: String,
    val accessFlags: String
)

data class DexMethodInfo(
    val name: String,
    val descriptor: String,
    val returnType: String,
    val accessFlags: String,
    val registers: Int,
    val smaliBody: String
)

data class DexClassInfo(
    val className: String,
    val smaliDescriptor: String,
    val packageName: String,
    val superclass: String,
    val sourceFile: String,
    val accessFlags: String,
    val fields: List<DexFieldInfo>,
    val methods: List<DexMethodInfo>,
    val smaliContent: String
)

data class DexConstantItem(
    val index: Int,
    val type: String,
    val value: String
)
