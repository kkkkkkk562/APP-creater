package com.example.compiler

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin Android Binary XML (AXML / ResXMLTree) encoder.
 * Encodes `AndroidManifest.xml` and `res/layout` XML files into the exact binary format
 * required by Android's PackageManager and LayoutInflater.
 */
object BinaryXmlEncoder {

    private const val ANDROID_NS_URI = "http://schemas.android.com/apk/res/android"

    private const val RES_XML_TYPE: Short = 0x0003
    private const val RES_XML_RESOURCE_MAP_TYPE: Short = 0x0180
    private const val RES_XML_START_NAMESPACE_TYPE: Short = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE: Short = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE: Short = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE: Short = 0x0103

    private const val TYPE_REFERENCE: Byte = 0x01
    private const val TYPE_STRING: Byte = 0x03
    private const val TYPE_INT_DEC: Byte = 0x10
    private const val TYPE_INT_BOOLEAN: Byte = 0x12

    // Verified AOSP android.R.attr resource IDs (resolved dynamically if present, with exact fallbacks)
    private fun androidAttrId(name: String, fallback: Int): Int {
        return try {
            android.R.attr::class.java.getField(name).getInt(null)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun androidThemeId(): Int {
        return try {
            android.R.style.Theme_DeviceDefault
        } catch (_: Exception) {
            0x01030128
        }
    }

    private data class AxmlAttr(
        val namespaceUri: String?,
        val name: String,
        val attrResId: Int?,
        val dataType: Byte,
        val intData: Int = 0,
        val stringData: String? = null
    )

    private sealed class XmlToken {
        data class StartElem(val name: String, val attrs: List<AxmlAttr>, val line: Int) : XmlToken()
        data class EndElem(val name: String, val line: Int) : XmlToken()
    }

    fun encodeManifest(
        packageName: String,
        versionCode: Int,
        versionName: String,
        minSdk: Int,
        targetSdk: Int,
        launcherActivityFqcn: String,
        permissions: List<String> = emptyList(),
        appNameResId: Int = ResourcesArscEncoder.RES_ID_STRING_APP_NAME,
        iconResId: Int = ResourcesArscEncoder.RES_ID_MIPMAP_IC_LAUNCHER
    ): ByteArray {
        val attrTheme = androidAttrId("theme", 0x01010000)
        val attrLabel = androidAttrId("label", 0x01010001)
        val attrIcon = androidAttrId("icon", 0x01010002)
        val attrName = androidAttrId("name", 0x01010003)
        val attrExported = androidAttrId("exported", 0x01010010)
        val attrMinSdk = androidAttrId("minSdkVersion", 0x0101020c)
        val attrVerCode = androidAttrId("versionCode", 0x0101021b)
        val attrVerName = androidAttrId("versionName", 0x0101021c)
        val attrTargetSdk = androidAttrId("targetSdkVersion", 0x01010270)
        val attrAllowBackup = androidAttrId("allowBackup", 0x01010280)
        val attrSupportsRtl = androidAttrId("supportsRtl", 0x010103af)
        val attrRoundIcon = androidAttrId("roundIcon", 0x0101052c)

        val tokens = mutableListOf<XmlToken>()
        var line = 2

        // <manifest xmlns:android="..." package="..." android:versionCode="..." android:versionName="...">
        tokens.add(
            XmlToken.StartElem(
                name = "manifest",
                attrs = listOf(
                    AxmlAttr(ANDROID_NS_URI, "versionCode", attrVerCode, TYPE_INT_DEC, intData = versionCode),
                    AxmlAttr(ANDROID_NS_URI, "versionName", attrVerName, TYPE_STRING, stringData = versionName),
                    AxmlAttr(null, "package", null, TYPE_STRING, stringData = packageName)
                ),
                line = line++
            )
        )

        // <uses-sdk android:minSdkVersion="..." android:targetSdkVersion="..."/>
        tokens.add(
            XmlToken.StartElem(
                name = "uses-sdk",
                attrs = listOf(
                    AxmlAttr(ANDROID_NS_URI, "minSdkVersion", attrMinSdk, TYPE_INT_DEC, intData = minSdk),
                    AxmlAttr(ANDROID_NS_URI, "targetSdkVersion", attrTargetSdk, TYPE_INT_DEC, intData = targetSdk)
                ),
                line = line++
            )
        )
        tokens.add(XmlToken.EndElem("uses-sdk", line++))

        // <uses-permission android:name="..."/>
        for (perm in permissions.distinct()) {
            if (perm.isBlank()) continue
            tokens.add(
                XmlToken.StartElem(
                    name = "uses-permission",
                    attrs = listOf(
                        AxmlAttr(ANDROID_NS_URI, "name", attrName, TYPE_STRING, stringData = perm)
                    ),
                    line = line++
                )
            )
            tokens.add(XmlToken.EndElem("uses-permission", line++))
        }

        // <application ...>
        tokens.add(
            XmlToken.StartElem(
                name = "application",
                attrs = listOf(
                    AxmlAttr(ANDROID_NS_URI, "theme", attrTheme, TYPE_REFERENCE, intData = androidThemeId()),
                    AxmlAttr(ANDROID_NS_URI, "label", attrLabel, TYPE_REFERENCE, intData = appNameResId),
                    AxmlAttr(ANDROID_NS_URI, "icon", attrIcon, TYPE_REFERENCE, intData = iconResId),
                    AxmlAttr(ANDROID_NS_URI, "allowBackup", attrAllowBackup, TYPE_INT_BOOLEAN, intData = -1),
                    AxmlAttr(ANDROID_NS_URI, "supportsRtl", attrSupportsRtl, TYPE_INT_BOOLEAN, intData = -1),
                    AxmlAttr(ANDROID_NS_URI, "roundIcon", attrRoundIcon, TYPE_REFERENCE, intData = iconResId)
                ),
                line = line++
            )
        )

        // <activity android:name="..." android:exported="true" android:label="@string/app_name">
        tokens.add(
            XmlToken.StartElem(
                name = "activity",
                attrs = listOf(
                    AxmlAttr(ANDROID_NS_URI, "label", attrLabel, TYPE_REFERENCE, intData = appNameResId),
                    AxmlAttr(ANDROID_NS_URI, "name", attrName, TYPE_STRING, stringData = launcherActivityFqcn),
                    AxmlAttr(ANDROID_NS_URI, "exported", attrExported, TYPE_INT_BOOLEAN, intData = -1)
                ),
                line = line++
            )
        )

        // <intent-filter>
        tokens.add(XmlToken.StartElem("intent-filter", emptyList(), line++))
        tokens.add(
            XmlToken.StartElem(
                name = "action",
                attrs = listOf(AxmlAttr(ANDROID_NS_URI, "name", attrName, TYPE_STRING, stringData = "android.intent.action.MAIN")),
                line = line++
            )
        )
        tokens.add(XmlToken.EndElem("action", line++))
        tokens.add(
            XmlToken.StartElem(
                name = "category",
                attrs = listOf(AxmlAttr(ANDROID_NS_URI, "name", attrName, TYPE_STRING, stringData = "android.intent.category.LAUNCHER")),
                line = line++
            )
        )
        tokens.add(XmlToken.EndElem("category", line++))
        tokens.add(XmlToken.EndElem("intent-filter", line++))

        tokens.add(XmlToken.EndElem("activity", line++))
        tokens.add(XmlToken.EndElem("application", line++))
        tokens.add(XmlToken.EndElem("manifest", line++))

        return serializeTokens(tokens)
    }

    /**
     * Compiles a simple XML layout file into valid Binary XML for inclusion under `res/layout/`.
     */
    fun encodeSimpleLayout(rootOrientation: String = "vertical", titleText: String = "App"): ByteArray {
        val attrId = androidAttrId("id", 0x010100d0)
        val attrOrientation = androidAttrId("orientation", 0x010100c4)
        val attrLayoutWidth = androidAttrId("layout_width", 0x010100f4)
        val attrLayoutHeight = androidAttrId("layout_height", 0x010100f5)
        val attrText = androidAttrId("text", 0x0101014f)

        val orientVal = if (rootOrientation.equals("horizontal", true)) 0 else 1
        val tokens = listOf(
            XmlToken.StartElem(
                "LinearLayout",
                listOf(
                    AxmlAttr(ANDROID_NS_URI, "orientation", attrOrientation, TYPE_INT_DEC, intData = orientVal),
                    AxmlAttr(ANDROID_NS_URI, "layout_width", attrLayoutWidth, TYPE_INT_DEC, intData = -1),
                    AxmlAttr(ANDROID_NS_URI, "layout_height", attrLayoutHeight, TYPE_INT_DEC, intData = -1)
                ),
                2
            ),
            XmlToken.StartElem(
                "TextView",
                listOf(
                    AxmlAttr(ANDROID_NS_URI, "id", attrId, TYPE_INT_DEC, intData = 0x7f030001),
                    AxmlAttr(ANDROID_NS_URI, "layout_width", attrLayoutWidth, TYPE_INT_DEC, intData = -2),
                    AxmlAttr(ANDROID_NS_URI, "layout_height", attrLayoutHeight, TYPE_INT_DEC, intData = -2),
                    AxmlAttr(ANDROID_NS_URI, "text", attrText, TYPE_STRING, stringData = titleText)
                ),
                3
            ),
            XmlToken.EndElem("TextView", 4),
            XmlToken.EndElem("LinearLayout", 5)
        )
        return serializeTokens(tokens)
    }

    private fun serializeTokens(tokens: List<XmlToken>): ByteArray {
        // 1. Collect all unique android attributes (name -> resId) so they occupy indices 0..N-1
        val resIdMap = LinkedHashMap<String, Int>()
        for (t in tokens) {
            if (t is XmlToken.StartElem) {
                for (attr in t.attrs) {
                    if (attr.attrResId != null && !resIdMap.containsKey(attr.name)) {
                        resIdMap[attr.name] = attr.attrResId
                    }
                }
            }
        }

        val strings = mutableListOf<String>()
        val stringIndex = HashMap<String, Int>()

        fun intern(s: String): Int {
            return stringIndex.getOrPut(s) {
                val idx = strings.size
                strings.add(s)
                idx
            }
        }

        // First: resource-mapped attribute names in exact order
        for (attrName in resIdMap.keys) {
            intern(attrName)
        }

        // Second: namespace prefix & URI
        val prefixIdx = intern("android")
        val uriIdx = intern(ANDROID_NS_URI)

        // Third: element names, non-resource attribute names, and string attribute values
        for (t in tokens) {
            when (t) {
                is XmlToken.StartElem -> {
                    intern(t.name)
                    for (attr in t.attrs) {
                        intern(attr.name)
                        if (attr.stringData != null) {
                            intern(attr.stringData)
                        }
                    }
                }
                is XmlToken.EndElem -> {
                    intern(t.name)
                }
            }
        }

        val stringPoolBytes = ResourcesArscEncoder.encodeStringPoolUtf16(strings)

        // Resource Map chunk (0x0180)
        val resMapSize = 8 + resIdMap.size * 4
        val resMapBuf = ByteBuffer.allocate(resMapSize).order(ByteOrder.LITTLE_ENDIAN)
        resMapBuf.putShort(RES_XML_RESOURCE_MAP_TYPE)
        resMapBuf.putShort(8)
        resMapBuf.putInt(resMapSize)
        for (id in resIdMap.values) {
            resMapBuf.putInt(id)
        }

        // Build XML tree node chunks
        val body = ByteArrayOutputStream()

        // Start Namespace
        body.write(encodeNamespaceNode(RES_XML_START_NAMESPACE_TYPE, 1, prefixIdx, uriIdx))

        for (t in tokens) {
            when (t) {
                is XmlToken.StartElem -> {
                    val sortedAttrs = t.attrs.sortedBy { it.attrResId ?: Int.MAX_VALUE }
                    val attrExtHeader = 20
                    val attrSize = 20
                    val chunkSize = 16 + attrExtHeader + sortedAttrs.size * attrSize
                    val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
                    // ResXMLTree_node (16)
                    buf.putShort(RES_XML_START_ELEMENT_TYPE)
                    buf.putShort(16)
                    buf.putInt(chunkSize)
                    buf.putInt(t.line)
                    buf.putInt(-1) // comment
                    // ResXMLTree_attrExt (20)
                    buf.putInt(-1) // element namespace (-1 = none)
                    buf.putInt(intern(t.name))
                    buf.putShort(20) // attributeStart
                    buf.putShort(20) // attributeSize
                    buf.putShort(sortedAttrs.size.toShort())
                    buf.putShort(0) // idIndex
                    buf.putShort(0) // classIndex
                    buf.putShort(0) // styleIndex

                    for (attr in sortedAttrs) {
                        val nsIdx = if (attr.namespaceUri != null) uriIdx else -1
                        val nameIdx = intern(attr.name)
                        val strIdx = if (attr.stringData != null) intern(attr.stringData) else -1
                        val rawValueIdx = if (attr.dataType == TYPE_STRING) strIdx else -1
                        val finalData = if (attr.dataType == TYPE_STRING) strIdx else attr.intData

                        buf.putInt(nsIdx)
                        buf.putInt(nameIdx)
                        buf.putInt(rawValueIdx)
                        // Res_value (8 bytes)
                        buf.putShort(8)
                        buf.put(0)
                        buf.put(attr.dataType)
                        buf.putInt(finalData)
                    }
                    body.write(buf.array())
                }
                is XmlToken.EndElem -> {
                    val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                    buf.putShort(RES_XML_END_ELEMENT_TYPE)
                    buf.putShort(16)
                    buf.putInt(24)
                    buf.putInt(t.line)
                    buf.putInt(-1)
                    buf.putInt(-1) // ns
                    buf.putInt(intern(t.name))
                    body.write(buf.array())
                }
            }
        }

        // End Namespace
        body.write(encodeNamespaceNode(RES_XML_END_NAMESPACE_TYPE, 100, prefixIdx, uriIdx))

        val bodyBytes = body.toByteArray()
        val totalSize = 8 + stringPoolBytes.size + resMapSize + bodyBytes.size
        val rootBuf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        rootBuf.putShort(RES_XML_TYPE)
        rootBuf.putShort(8)
        rootBuf.putInt(totalSize)
        rootBuf.put(stringPoolBytes)
        rootBuf.put(resMapBuf.array())
        rootBuf.put(bodyBytes)
        return rootBuf.array()
    }

    private fun encodeNamespaceNode(type: Short, line: Int, prefixIdx: Int, uriIdx: Int): ByteArray {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(type)
        buf.putShort(16)
        buf.putInt(24)
        buf.putInt(line)
        buf.putInt(-1) // comment
        buf.putInt(prefixIdx)
        buf.putInt(uriIdx)
        return buf.array()
    }
}
