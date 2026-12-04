package me.rerere.rikkahub.data.ai.tools.local

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.root.RootShell

/**
 * 以 root 身份跑 shell 命令。
 *
 * 走 `su -c`，能碰系统分区、能改别的应用数据、能读写 /data。
 *
 * su 不存在时不抛异常，返回结构化错误，让模型知道是环境问题而不是命令写错。
 *
 * 三层防护：
 *  1. 助手级开关 [LocalToolOption.Root] 控制这个工具是否注册
 *  2. `needsApproval = { true }`，每次调用都要用户点确认（YOLO 除外）
 *  3. `command` 过 [me.rerere.rikkahub.data.ai.tools.HardlineCommandGuard]，
 *     `rm -rf /`、`mkfs`、`dd` 到块设备、fork 炸弹这类即使 YOLO 也拦
 *
 * 静态过滤刻意只兜住「必然毁机」的那一档，不做细粒度命令审查 —— 真 root 权限下
 * 一行正常的 `cp` 也能毁掉一台机器，正则拦截给不了真实安全感。要收紧就收紧这个
 * 工具本身：别开它，或者用提示词约束成只读用途。
 */
internal fun buildRootShellTool(): Tool = Tool(
    name = "root_shell",
    needsApproval = { true },
    description = """
        Run a shell command as root via su. Returns exit_code, timed_out, stdout and stderr.
        Use it for things a normal app cannot do: writing /system or /data,
        inspecting other packages' private data, changing kernel parameters, controlling services.
        Requires the device to be rooted (Magisk / KernelSU / APatch) and the assistant's
        Root tool toggle to be on.
        Note: on Android 14+, `dumpsys activity activities` no longer prints `mResumedActivity`;
        grep for `topResumedActivity` instead.
    """.trimIndent().replace("\n", " "),
    // 这段会进 system prompt（ChatRequestFactory 会遍历所有工具拼一遍）。
    // 描述负责"这个工具是干什么的"，systemPrompt 负责"什么时候不该用它"。
    systemPrompt = { _, _ ->
        """
        ROOT ACCESS (`root_shell`)
        This tool runs commands as uid 0. It is not a sandbox and there is no undo.
        · Prefer ordinary tools first. Use root_shell only when the task genuinely requires
          root: writing /system or /data, reading another app's private data, changing kernel
          parameters, controlling system services.
        · Do NOT use it to make a failing command pass. If a normal tool rejects something,
          report the rejection instead of escalating.
        · Do not touch /system, /vendor, /boot or /data/adb (bootloop risk) unless the user
          explicitly asked for that exact change and understands the risk.
        · Before a destructive multi-step operation, state what will change and confirm first.
        · Each call prompts the user for approval. Batch related commands into one call
          rather than asking repeatedly.
        """.trimIndent()
    },
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("command", buildJsonObject {
                    put("type", "string")
                    put("description", "Shell command to run as root, e.g. 'id' or 'ls /data/data'")
                })
                put("timeout_ms", buildJsonObject {
                    put("type", "integer")
                    put(
                        "description",
                        "Timeout in milliseconds. Default ${RootShell.defaultTimeoutMs}, " +
                            "max ${RootShell.maxTimeoutMs}."
                    )
                })
            },
            required = listOf("command")
        )
    },
    execute = { input ->
        val command = input.jsonObject["command"]?.jsonPrimitive?.contentOrNull
        if (command.isNullOrBlank()) {
            return@Tool listOf(
                UIMessagePart.Text(
                    buildJsonObject { put("error", "command is required") }.toString()
                )
            )
        }
        val timeoutMs = (input.jsonObject["timeout_ms"]?.jsonPrimitive?.intOrNull
            ?: RootShell.defaultTimeoutMs.toInt()).toLong()
            .coerceIn(RootShell.minTimeoutMs, RootShell.maxTimeoutMs)
        // root 也要过 HARDLINE：rm -rf /、mkfs、dd 到块设备这些照样拦
        me.rerere.rikkahub.data.ai.tools.HardlineCommandGuard.checkCommand(command)?.let { blocked ->
            return@Tool listOf(
                UIMessagePart.Text(
                    buildJsonObject {
                        put("error", "blocked_by_hardline")
                        put("detail", blocked)
                    }.toString(),
                ),
            )
        }
        val result = RootShell.exec(command, timeoutMs)
        val payload = buildJsonObject {
            put("exit_code", result.exitCode)
            put("timed_out", result.timedOut)
            put("ok", result.ok)
            put("stdout", result.stdout)
            put("stderr", result.stderr)
        }
        listOf(UIMessagePart.Text(payload.toString()))
    }
)
