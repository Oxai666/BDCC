package me.rerere.rikkahub.data.ai.tools

/**
 * 文件工具读到凭证类文件时的兜底：只留键名与结构，值与私钥正文一律掩掉。
 *
 * 上游用的是完整版（按 JSON / dotenv / PEM / 裸 token 分别处理）；这里取够用的子集，
 * 目的是让 AI 知道「这个文件在配什么」，但拿不到可直接使用的密钥。
 */

internal const val CREDENTIAL_WITHHELD_NOTE =
    "值已脱敏：该文件是凭证类文件，仅返回键名与结构。"

private val SENSITIVE_FILE_NAMES = listOf(
    "id_rsa",
    "id_dsa",
    "id_ecdsa",
    "id_ed25519",
    ".netrc",
    ".npmrc",
    ".pgpass",
    ".git-credentials",
    "credentials",
)

private val SENSITIVE_FILE_SUFFIXES = listOf(".pem", ".key", ".p12", ".pfx", ".jks", ".keystore")

/** 公钥与主机指纹本就是公开信息，掩掉反而不便；其余（私钥、ssh config）一律视为凭证。 */
internal fun isSensitiveCredentialPath(path: String): Boolean {
    val normalized = path.replace('\\', '/')
    val name = normalized.substringAfterLast('/')
    if (name.endsWith(".pub")) return false
    if (name.startsWith(".rikkahub-env-")) return true
    if (SENSITIVE_FILE_NAMES.any { name == it || name.startsWith("$it.") }) return true
    if (SENSITIVE_FILE_SUFFIXES.any { name.endsWith(it, ignoreCase = true) }) return true
    if (normalized.contains("/.ssh/")) {
        val publicByDesign = name == "authorized_keys" || name == "known_hosts" || name.endsWith(".pub")
        return !publicByDesign
    }
    if (normalized.endsWith("/.kube/config") || normalized.endsWith("/.docker/config.json")) return true
    return false
}

/** PEM 块整段丢弃正文；`KEY=VALUE` 形式只保留键名；裸长串按长度掩掉。 */
internal fun redactCredentialFileText(text: String): String {
    val out = StringBuilder(text.length)
    var inPemBlock = false
    text.lineSequence().forEach { line ->
        val trimmed = line.trim()
        when {
            trimmed.startsWith("-----BEGIN") -> {
                inPemBlock = true
                out.append(trimmed)
                out.append(" [body redacted]")
            }

            inPemBlock && trimmed.startsWith("-----END") -> {
                inPemBlock = false
                out.append('\n').append(trimmed)
            }

            inPemBlock -> Unit

            else -> out.append(redactValueInLine(line))
        }
        out.append('\n')
    }
    return out.toString().trimEnd('\n')
}

private val KEY_VALUE_LINE = Regex("""^(\s*(?:export\s+)?[A-Za-z0-9_.\-]+\s*[=:]\s*)(.+)$""")
private val LONG_OPAQUE_TOKEN = Regex("""[A-Za-z0-9+/=_\-]{20,}""")

private fun redactValueInLine(line: String): String {
    val match = KEY_VALUE_LINE.find(line) ?: return LONG_OPAQUE_TOKEN.replace(line) { "***" }
    val (prefix, value) = match.destructured
    val redactedValue = if (LONG_OPAQUE_TOKEN.matches(value.trim().trim('"', '\''))) {
        "***"
    } else {
        LONG_OPAQUE_TOKEN.replace(value) { "***" }
    }
    return prefix + redactedValue
}
