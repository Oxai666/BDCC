package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.DiffMetadata
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.toMetadata
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.repository.WorkspaceRepository
import me.rerere.rikkahub.service.BackgroundShellManager
import me.rerere.rikkahub.service.BackgroundShellTask
import me.rerere.rikkahub.utils.generateUnifiedDiff
import me.rerere.workspace.WorkspaceCapabilities
import me.rerere.workspace.WorkspaceFileEntry
import me.rerere.workspace.WorkspaceLayout
import me.rerere.workspace.WorkspaceManager
import org.koin.java.KoinJavaComponent.getKoin
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.uuid.Uuid

private const val SHELL_TIMEOUT_MAX_SECONDS = 600L
private const val MAX_READ_FILE_BYTES = 8L * 1024 * 1024

val WorkspaceToolDefaultApprovals: Map<String, Boolean> = mapOf(
    "workspace_read_file" to false,
    "workspace_write_file" to false,
    "workspace_edit_file" to false,
    "workspace_zip" to true,
    "workspace_unzip" to true,
    "workspace_list_zip" to false,
    "workspace_shell" to true,
)

/** 直接写文件的工具, 只在支持 [WorkspaceCapabilities.fileWriteTools] 的工作区提供 */
val WorkspaceFileWriteToolNames: Set<String> =
    setOf("workspace_write_file", "workspace_edit_file", "workspace_zip", "workspace_unzip")

fun resolveWorkspaceToolApproval(name: String, overrides: Map<String, Boolean>): Boolean =
    overrides[name] ?: WorkspaceToolDefaultApprovals[name] ?: false

suspend fun createWorkspaceTools(
    workspaceId: String?,
    workspaceRepository: WorkspaceRepository,
    cwd: String? = null,
    conversationId: Uuid? = null,
    backgroundShellManager: BackgroundShellManager? = null,
): List<Tool> {
    if (workspaceId.isNullOrBlank()) return emptyList()
    val layout = workspaceRepository.layout(workspaceId) ?: return emptyList()
    val workspace = workspaceRepository.getById(workspaceId) ?: return emptyList()
    val approvalOverrides = workspace.toolApprovalOverrides()
    fun needsApproval(name: String) = resolveWorkspaceToolApproval(name, approvalOverrides)

    val shellCwd = cwd?.let(layout::relativeToWorkspace)
    // 后台命令按会话归属, 没有会话时不提供
    val background = backgroundShellManager
        ?.takeIf { workspace.capabilities().backgroundShell }
        ?.let { manager -> conversationId?.let { BackgroundShell(manager, it) } }

    return buildList {
        add(createReadFileTool(workspaceId, layout, ::needsApproval, workspaceRepository))
        add(createListZipTool(workspaceId, layout, workspaceRepository))
        if (workspace.capabilities().fileWriteTools) {
            add(createWriteFileTool(workspaceId, layout, ::needsApproval, workspaceRepository))
            add(createEditFileTool(workspaceId, layout, ::needsApproval, workspaceRepository))
            add(createZipTool(workspaceId, layout, ::needsApproval, workspaceRepository))
            add(createUnzipTool(workspaceId, layout, ::needsApproval, workspaceRepository))
        }
        add(createShellTool(workspaceId, layout, ::needsApproval, workspaceRepository, shellCwd, background))
        if (background != null) {
            add(createShellOutputTool(background))
            add(createShellKillTool(background))
        }
    }
}

private val IMAGE_EXTENSIONS = setOf(
    "png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "heic", "heif", "avif", "ico",
)

private fun String.isImagePath(): Boolean =
    substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS

private fun createReadFileTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    needsApproval: (String) -> Boolean,
    workspaceRepository: WorkspaceRepository,
) = Tool(
    name = "workspace_read_file",
    description = """
        Read a file using the assistant's bound workspace Rootfs. Paths must be absolute inside Rootfs.
        Use ${layout.workspaceDir} for the workspace files area.
        Supports UTF-8 text files and image files (png, jpg, jpeg, gif, webp, bmp, svg, heic, heif, avif, ico).
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                putPathProperty(layout, required = true)
            },
            required = listOf("path"),
        )
    },
    needsApproval = { needsApproval("workspace_read_file") },
    execute = {
        val path = it.jsonObject.absolutePath("path")
        if (path.isImagePath()) {
            workspaceRepository.readImageInRootfs(workspaceId, path)
        } else {
            val text = workspaceRepository.readTextInRootfs(workspaceId, path)
            listOf(
                UIMessagePart.Text(
                    buildJsonObject {
                        put("path", path)
                        put("text", text)
                    }.toString()
                )
            )
        }
    },
)

private fun createWriteFileTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    needsApproval: (String) -> Boolean,
    workspaceRepository: WorkspaceRepository,
) = Tool(
    name = "workspace_write_file",
    description = """
        Write a UTF-8 text file using the assistant's bound workspace Rootfs. Paths must be absolute inside Rootfs.
        Use ${layout.workspaceDir} for the workspace files area.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                putPathProperty(layout, required = true)
                put("text", buildJsonObject {
                    put("type", "string")
                    put("description", "UTF-8 text content to write")
                })
                put("overwrite", buildJsonObject {
                    put("type", "boolean")
                    put("description", "Whether to overwrite an existing file. Defaults to true.")
                })
            },
            required = listOf("path", "text"),
        )
    },
    needsApproval = { needsApproval("workspace_write_file") || it.pathOutsideWritableRoots(layout, "path") },
    execute = {
        val params = it.jsonObject
        val path = params.absolutePath("path")
        val text = params.string("text") ?: error("text is required")
        val overwrite = params["overwrite"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: true
        val entry = workspaceRepository.writeAbsoluteText(workspaceId, path, text, overwrite)
        listOf(UIMessagePart.Text(entry.toJson().toString()))
    },
)

private fun createEditFileTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    needsApproval: (String) -> Boolean,
    workspaceRepository: WorkspaceRepository,
) = Tool(
    name = "workspace_edit_file",
    description = """
        Edit a UTF-8 text file using the assistant's bound workspace Rootfs. Paths must be absolute inside Rootfs.
        Use ${layout.workspaceDir} for the workspace files area.
        Provide old_text and new_text. By default old_text must occur exactly once; set replace_all=true to replace every occurrence.
        If no exact match is found, whitespace-tolerant line matching is attempted automatically.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                putPathProperty(layout, required = true)
                put("old_text", buildJsonObject {
                    put("type", "string")
                    put("description", "Exact text to replace")
                })
                put("new_text", buildJsonObject {
                    put("type", "string")
                    put("description", "Replacement text")
                })
                put("replace_all", buildJsonObject {
                    put("type", "boolean")
                    put("description", "Whether to replace every occurrence. Defaults to false.")
                })
            },
            required = listOf("path", "old_text", "new_text"),
        )
    },
    needsApproval = { needsApproval("workspace_edit_file") || it.pathOutsideWritableRoots(layout, "path") },
    execute = {
        val params = it.jsonObject
        val path = params.absolutePath("path")
        val oldText = params.string("old_text") ?: error("old_text is required")
        val newText = params.string("new_text") ?: error("new_text is required")
        val replaceAll = params["replace_all"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
        require(oldText.isNotEmpty()) { "old_text must not be empty" }

        val original = workspaceRepository.readTextInRootfs(workspaceId, path)
        // 逐级尝试 exact -> line_trimmed -> block_anchor 替换器, 见 TextReplacers.kt
        val result = try {
            replaceText(original, oldText, newText, replaceAll)
        } catch (e: IllegalArgumentException) {
            error("${e.message} (path: $path)")
        }
        val entry = workspaceRepository.writeAbsoluteText(workspaceId, path, result.updated, overwrite = true)
        val diff = generateUnifiedDiff(original, result.updated, entry.path)
        listOf(
            UIMessagePart.Text(
                text = buildJsonObject {
                    put("path", entry.path)
                    put("replacements", result.replacements)
                    if (result.strategy != ExactReplacer.name) put("matchStrategy", result.strategy)
                    put("sizeBytes", entry.sizeBytes)
                    put("updatedAt", entry.updatedAt)
                }.toString(),
                // diff 存入 metadata 供 UI 渲染 diff view, 不会随工具结果发送给 API
                metadata = diff?.let { d -> DiffMetadata(diff = d).toMetadata() },
            )
        )
    },
)

// ---------- 归档工具（zip / unzip / list） ----------
//
// 纯 Kotlin 实现，不依赖工作区里装没装 zip/unzip。只用宿主机文件映射
// （WorkspaceRepository.hostFileForPath），所以 SSH 远程工作区拿不到本地落点时会明确报错。
// 解压按 Zip Slip 规则校验每个条目，并限制条目数/单条大小/总解压体积。

private const val ZIP_MAX_ENTRIES = 100_000
private const val ZIP_MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
private const val ZIP_MAX_ENTRY_BYTES = 1L * 1024 * 1024 * 1024
private const val ZIP_LIST_MAX_ENTRIES = 500

private suspend fun WorkspaceRepository.hostFileOrFail(
    workspaceId: String,
    path: String,
): File = hostFileForPath(workspaceId, path)
    ?: error("This workspace has no local file backing (SSH workspace); archive tools need a local workspace.")

private fun JsonObjectBuilder.putArchivePathProperty(
    layout: WorkspaceLayout,
    name: String,
    description: String,
) {
    put(name, buildJsonObject {
        put("type", "string")
        put("description", "$description Use ${layout.workspaceDir} for the workspace files area.")
    })
}

private fun createZipTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    needsApproval: (String) -> Boolean,
    workspaceRepository: WorkspaceRepository,
) = Tool(
    name = "workspace_zip",
    description = """
        Compress files or directories into a .zip archive inside the workspace Rootfs.
        Paths must be absolute inside Rootfs; directories are added recursively.
        Pass base to cut a common prefix from the stored entry names (default: keep paths relative to each input parent).
        Works only on local workspaces. Use this to back up a folder before a risky edit.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("paths", buildJsonObject {
                    put("type", "array")
                    put("description", "Absolute paths inside Rootfs to compress")
                    put("items", buildJsonObject { put("type", "string") })
                })
                putArchivePathProperty(layout, "output", "Absolute path of the .zip file to write.")
                putArchivePathProperty(layout, "base", "Optional common prefix to strip from entry names.")
            },
            required = listOf("paths", "output"),
        )
    },
    needsApproval = {
        needsApproval("workspace_zip") || it.jsonObject["output"]?.let { out ->
            runCatching { !layout.isWritable(out.jsonPrimitive.content) }.getOrDefault(true)
        } ?: true
    },
    execute = {
        val params = it.jsonObject
        val output = params.absolutePath("output")
        val basePath = params.string("base")?.takeIf { it.isNotBlank() }
        val rawPaths = params["paths"]?.jsonArray?.mapNotNull { e -> e.jsonPrimitive.contentOrNull }
            ?: error("paths is required")
        require(rawPaths.isNotEmpty()) { "paths must not be empty" }

        val outputFile = workspaceRepository.hostFileOrFail(workspaceId, output)
        val baseFile = basePath?.let { workspaceRepository.hostFileForPath(workspaceId, it) }
        val sources = rawPaths.map { raw ->
            val normalized = raw.replace('\\', '/').trim()
            require(normalized.startsWith("/")) { "paths must be absolute inside Rootfs: $raw" }
            val file = workspaceRepository.hostFileForPath(workspaceId, normalized)
                ?: error("Path has no local backing: $raw")
            require(file.exists()) { "Path does not exist: $raw" }
            file
        }

        val outputCanonical = outputFile.canonicalPath
        var entries = 0
        var totalBytes = 0L
        outputFile.parentFile?.mkdirs()
        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(outputFile.outputStream())).use { zos ->
            sources.forEach { root ->
                val files = if (root.isFile) listOf(root) else root.walkTopDown().filter { it.isFile }.toList()
                files.forEach { file ->
                    if (file.canonicalPath == outputCanonical) return@forEach
                    val entryName = (baseFile?.let { file.relativeToOrNull(it) }
                        ?: file.relativeToOrNull(root.parentFile ?: root)
                        ?: file).path.replace('\\', '/')
                    if (entryName.isEmpty()) return@forEach
                    totalBytes += file.length()
                    require(totalBytes <= ZIP_MAX_TOTAL_BYTES) {
                        "Archive would exceed ${ZIP_MAX_TOTAL_BYTES / 1024 / 1024}MB of input"
                    }
                    entries += 1
                    require(entries <= ZIP_MAX_ENTRIES) { "Too many files: $ZIP_MAX_ENTRIES" }
                    zos.putNextEntry(java.util.zip.ZipEntry(entryName))
                    file.inputStream().use { input -> input.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }

        listOf(
            UIMessagePart.Text(
                buildJsonObject {
                    put("path", output)
                    put("entries", entries)
                    put("sizeBytes", outputFile.length())
                    put("sourceCount", sources.size)
                }.toString()
            )
        )
    },
)

private fun createUnzipTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    needsApproval: (String) -> Boolean,
    workspaceRepository: WorkspaceRepository,
) = Tool(
    name = "workspace_unzip",
    description = """
        Extract a .zip archive into a directory inside the workspace Rootfs.
        Entry names are validated against path traversal (Zip Slip). Extraction aborts past
        ${ZIP_MAX_TOTAL_BYTES / 1024 / 1024}MB total or $ZIP_MAX_ENTRIES entries.
        Set overwrite=false to keep existing files untouched.
        Works only on local workspaces.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                putArchivePathProperty(layout, "path", "Absolute path of the .zip file to extract.")
                putArchivePathProperty(layout, "destination", "Absolute directory to extract into.")
                put("overwrite", buildJsonObject {
                    put("type", "boolean")
                    put("description", "Whether to overwrite existing files. Defaults to true.")
                })
            },
            required = listOf("path", "destination"),
        )
    },
    needsApproval = {
        needsApproval("workspace_unzip") || it.jsonObject["destination"]?.let { dest ->
            runCatching { !layout.isWritable(dest.jsonPrimitive.content) }.getOrDefault(true)
        } ?: true
    },
    execute = {
        val params = it.jsonObject
        val archivePath = params.absolutePath("path")
        val destinationPath = params.absolutePath("destination")
        val overwrite = params["overwrite"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: true

        val archive = workspaceRepository.hostFileOrFail(workspaceId, archivePath)
        require(archive.isFile) { "Archive not found: $archivePath" }
        val destination = workspaceRepository.hostFileOrFail(workspaceId, destinationPath)
        destination.mkdirs()
        require(destination.isDirectory) { "Destination is not a directory: $destinationPath" }

        val destinationRoot = destination.canonicalFile.toPath()
        var extracted = 0
        var skipped = 0
        var totalBytes = 0L
        java.util.zip.ZipFile(archive).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                require(entry.size <= ZIP_MAX_ENTRY_BYTES || entry.size < 0) {
                    "Entry too large: ${entry.name} (${entry.size} bytes)"
                }
                val target = File(destination, entry.name).canonicalFile
                require(target.toPath().startsWith(destinationRoot)) {
                    "Unsafe entry name: ${entry.name}"
                }
                if (!overwrite && target.exists()) {
                    skipped += 1
                    continue
                }
                totalBytes += maxOf(entry.size, 0L)
                require(totalBytes <= ZIP_MAX_TOTAL_BYTES) {
                    "Extraction would exceed ${ZIP_MAX_TOTAL_BYTES / 1024 / 1024}MB"
                }
                extracted += 1
                require(extracted <= ZIP_MAX_ENTRIES) { "Too many entries: $ZIP_MAX_ENTRIES" }
                target.parentFile?.mkdirs()
                zip.getInputStream(entry).use { input ->
                    target.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                }
            }
        }

        listOf(
            UIMessagePart.Text(
                buildJsonObject {
                    put("path", archivePath)
                    put("destination", destinationPath)
                    put("extracted", extracted)
                    put("skipped", skipped)
                    put("sizeBytes", totalBytes)
                }.toString()
            )
        )
    },
)

private fun createListZipTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    workspaceRepository: WorkspaceRepository,
) = Tool(
    name = "workspace_list_zip",
    description = """
        List the entries of a .zip archive inside the workspace Rootfs without extracting it.
        Returns name, uncompressed size, compressed size and modification time for up to
        $ZIP_LIST_MAX_ENTRIES entries. Works only on local workspaces.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                putArchivePathProperty(layout, "path", "Absolute path of the .zip file to inspect.")
                put("filter", buildJsonObject {
                    put("type", "string")
                    put("description", "Optional case-insensitive substring the entry name must contain.")
                })
            },
            required = listOf("path"),
        )
    },
    needsApproval = { false },
    execute = {
        val params = it.jsonObject
        val archivePath = params.absolutePath("path")
        val filter = params.string("filter")?.takeIf { it.isNotBlank() }?.lowercase()

        val archive = workspaceRepository.hostFileOrFail(workspaceId, archivePath)
        require(archive.isFile) { "Archive not found: $archivePath" }

        val items = buildList {
            java.util.zip.ZipFile(archive).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements() && size < ZIP_LIST_MAX_ENTRIES) {
                    val entry = entries.nextElement()
                    if (filter != null && !entry.name.lowercase().contains(filter)) continue
                    add(buildJsonObject {
                        put("name", entry.name)
                        put("sizeBytes", entry.size)
                        put("compressedBytes", entry.compressedSize)
                        put("isDirectory", entry.isDirectory)
                        put("modifiedAt", entry.time)
                    })
                }
            }
        }

        listOf(
            UIMessagePart.Text(
                buildJsonObject {
                    put("path", archivePath)
                    put("truncated", items.size >= ZIP_LIST_MAX_ENTRIES)
                    put("entries", buildJsonArray { items.forEach { add(it) } })
                }.toString()
            )
        )
    },
)

private class BackgroundShell(val manager: BackgroundShellManager, val conversationId: Uuid)

private fun createShellTool(
    workspaceId: String,
    layout: WorkspaceLayout,
    needsApproval: (String) -> Boolean,
    workspaceRepository: WorkspaceRepository,
    defaultCwd: String? = null,
    background: BackgroundShell? = null,
) = Tool(
    name = "workspace_shell",
    description = buildString {
        append(
            "Run a shell command in the assistant's bound workspace Rootfs. The workspace files area is mounted at ${layout.workspaceDir}. "
        )
        append("Use cwd for a path relative to the workspace files root. ")
        if (!defaultCwd.isNullOrBlank()) {
            append("Defaults to '$defaultCwd'. ")
        }
        if (background != null) {
            append(
                "Set run_in_background for long-running commands such as dev servers, watchers or long builds; " +
                    "processes left running with `&` are killed when the command returns. "
            )
        }
        append("Requires Rootfs to be installed and ready.")
    },
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("command", buildJsonObject {
                    put("type", "string")
                    put("description", "Shell command to run")
                })
                put("description", buildJsonObject {
                    put("type", "string")
                    put(
                        "description",
                        "Clear, concise description of what this command does in active voice, usually 5-10 words, " +
                            "written in the user's language. It is shown to the user in place of the raw command."
                    )
                })
                put("cwd", buildJsonObject {
                    put("type", "string")
                    put(
                        "description",
                        if (!defaultCwd.isNullOrBlank()) {
                            "Working directory relative to the workspace files root. Defaults to '$defaultCwd'."
                        } else {
                            "Working directory relative to the workspace files root. Defaults to root."
                        }
                    )
                })
                put("timeout", buildJsonObject {
                    put("type", "integer")
                    put(
                        "description",
                        buildString {
                            append("Command timeout in seconds. Defaults to 30, max $SHELL_TIMEOUT_MAX_SECONDS.")
                            if (background != null) append(" Ignored when running in the background.")
                        }
                    )
                })
                if (background != null) {
                    put("run_in_background", buildJsonObject {
                        put("type", "boolean")
                        put(
                            "description",
                            "Start the command in the background and return a task id immediately instead of waiting for it. " +
                                "You will be notified with its exit code and the last lines of its output when it finishes, so do not poll it. " +
                                "Use workspace_shell_output to check on it earlier and workspace_shell_kill to stop it. Defaults to false."
                        )
                    })
                }
            },
            required = listOf("command"),
        )
    },
    needsApproval = { needsApproval("workspace_shell") },
    execute = {
        val params = it.jsonObject
        val command = params.string("command") ?: error("command is required")
        val cwd = layout.relativeToWorkspace(params.string("cwd") ?: defaultCwd.orEmpty())
        val runInBackground = params.string("run_in_background")?.toBooleanStrictOrNull() ?: false
        val output = if (runInBackground && background != null) {
            background.manager.start(background.conversationId, workspaceId, command, cwd).toJson()
        } else {
            val timeoutMillis = params.string("timeout")?.toLongOrNull()
                ?.coerceIn(1L, SHELL_TIMEOUT_MAX_SECONDS)
                ?.times(1_000L)
                ?: WorkspaceManager.DEFAULT_COMMAND_TIMEOUT_MS
            val result = workspaceRepository.executeCommand(workspaceId, command, cwd, timeoutMillis)
            buildJsonObject {
                put("exitCode", result.exitCode)
                put("stdout", result.stdout)
                put("stderr", result.stderr)
                put("timedOut", result.timedOut)
                if (result.truncated) put("truncated", true)
            }
        }
        listOf(UIMessagePart.Text(output.toString()))
    },
)

private fun createShellOutputTool(background: BackgroundShell) = Tool(
    name = "workspace_shell_output",
    description = """
        Read the output of a background command started by workspace_shell with run_in_background.
        Returns the combined stdout and stderr produced since the previous read, the command status,
        and the exit code once it has finished. You are notified automatically when a background command
        finishes, so only use this when you need its output before then, such as checking that a server started.
    """.trimIndent().replace("\n", " "),
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("task_id", buildJsonObject {
                    put("type", "string")
                    put("description", "Task id returned by workspace_shell")
                })
                put("wait", buildJsonObject {
                    put("type", "integer")
                    put(
                        "description",
                        "Seconds to wait for the command to finish before returning. Defaults to 0 (return immediately), max $SHELL_TIMEOUT_MAX_SECONDS."
                    )
                })
            },
            required = listOf("task_id"),
        )
    },
    execute = {
        val params = it.jsonObject
        val taskId = params.string("task_id") ?: error("task_id is required")
        val waitMillis = (params.string("wait")?.toLongOrNull() ?: 0L)
            .coerceIn(0L, SHELL_TIMEOUT_MAX_SECONDS) * 1_000L
        val result = background.manager.readOutput(background.conversationId, taskId, waitMillis)
        listOf(
            UIMessagePart.Text(
                result.task.toJson {
                    put("output", result.output)
                    if (result.skippedBytes > 0) {
                        put("skippedBytes", result.skippedBytes)
                        put("note", "Earlier output was omitted. The full log is at ${result.task.logPath}.")
                    }
                }.toString()
            )
        )
    },
)

private fun createShellKillTool(background: BackgroundShell) = Tool(
    name = "workspace_shell_kill",
    description = "Stop a background command started by workspace_shell with run_in_background, together with every process it started.",
    parameters = {
        InputSchema.Obj(
            properties = buildJsonObject {
                put("task_id", buildJsonObject {
                    put("type", "string")
                    put("description", "Task id returned by workspace_shell")
                })
            },
            required = listOf("task_id"),
        )
    },
    execute = {
        val taskId = it.jsonObject.string("task_id") ?: error("task_id is required")
        val task = background.manager.kill(background.conversationId, taskId)
        listOf(UIMessagePart.Text(task.toJson().toString()))
    },
)

private fun BackgroundShellTask.toJson(extra: JsonObjectBuilder.() -> Unit = {}) = buildJsonObject {
    put("taskId", id)
    put("status", status.name.lowercase())
    exitCode?.let { put("exitCode", it) }
    put("logPath", logPath)
    extra()
}

private fun kotlinx.serialization.json.JsonObject.string(name: String): String? =
    this[name]?.jsonPrimitive?.contentOrNull

private suspend fun WorkspaceRepository.readTextInRootfs(
    workspaceId: String,
    path: String,
): String = readRootfsBuffer(workspaceId, path).toString(Charsets.UTF_8.name())

/**
 * 按环境内绝对路径读入内存。路径映射交给工作区后端, 本地工作区由它统一处理
 * /workspace、bind mount 与 Rootfs 内部路径。
 */
private suspend fun WorkspaceRepository.readRootfsBuffer(
    workspaceId: String,
    path: String,
): ByteArrayOutputStream {
    val size = absoluteFileSize(workspaceId, path)
    require(size <= MAX_READ_FILE_BYTES) {
        "File is too large to read: $path (${size / 1024 / 1024}MB, max ${MAX_READ_FILE_BYTES / 1024 / 1024}MB). Use shell commands like head, tail, or grep to read parts of it."
    }
    return ByteArrayOutputStream(size.toInt()).also { exportAbsoluteFile(workspaceId, path, it) }
}

private suspend fun WorkspaceRepository.readImageInRootfs(
    workspaceId: String,
    path: String,
): List<UIMessagePart> {
    val bytes = readRootfsBuffer(workspaceId, path).toByteArray()

    val filesManager = getKoin().get<FilesManager>()
    val uris = filesManager.createChatFilesByByteArrays(listOf(bytes))
    return listOf(
        UIMessagePart.Image(url = uris.first().toString()),
        UIMessagePart.Text(
            buildJsonObject {
                put("path", path)
                put("description", "Image file read successfully")
            }.toString()
        ),
    )
}

private fun kotlinx.serialization.json.JsonObject.absolutePath(name: String): String {
    val path = string(name)?.replace('\\', '/')?.trim() ?: error("$name is required")
    require(path.isNotBlank()) { "$name is required" }
    require(path.startsWith("/")) { "$name must be an absolute path inside Rootfs" }
    require(!path.contains('\u0000')) { "$name contains invalid character" }
    return path
}

// 免强制审批的可写安全区由工作区后端给出, 本地为工作区文件目录、临时目录和技能目录
private fun kotlinx.serialization.json.JsonElement.pathOutsideWritableRoots(
    layout: WorkspaceLayout,
    name: String,
): Boolean =
    runCatching {
        !layout.isWritable(jsonObject.absolutePath(name))
    }.getOrDefault(true)

private fun JsonObjectBuilder.putPathProperty(layout: WorkspaceLayout, required: Boolean) {
    put("path", buildJsonObject {
        put("type", "string")
        put(
            "description",
            if (required) {
                "Absolute path inside Rootfs. Use ${layout.workspaceDir} for the workspace files area."
            } else {
                "Optional absolute path inside Rootfs. Use ${layout.workspaceDir} for the workspace files area."
            }
        )
    })
}

private fun WorkspaceFileEntry.toJson() = buildJsonObject {
    put("path", path)
    put("name", name)
    put("isDirectory", isDirectory)
    put("sizeBytes", sizeBytes)
    put("updatedAt", updatedAt)
}
