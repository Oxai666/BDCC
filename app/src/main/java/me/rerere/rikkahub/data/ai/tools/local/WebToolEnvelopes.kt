package me.rerere.rikkahub.data.ai.tools.local

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart

/**
 * 工具结果信封。WebFetchTool / WebExtractTool 用这两个构造返回值。
 *
 * 原本定义在 Ultra 的 FileManagerTool.kt 里，这里单独拎出来，
 * 免得为了两个函数把整个文件管理器工具拖进来。
 */
internal fun fmErrEnvelope(code: String, detail: String): String =
    buildJsonObject {
        put("error", code)
        put("detail", detail)
    }.toString()

internal fun fmTextPart(s: String) = listOf(UIMessagePart.Text(s))
