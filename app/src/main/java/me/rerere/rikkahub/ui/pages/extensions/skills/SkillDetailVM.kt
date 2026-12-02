package me.rerere.rikkahub.ui.pages.extensions.skills

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.skills.SkillFrontmatterParser
import me.rerere.rikkahub.data.skills.SkillManager
import me.rerere.rikkahub.data.skills.SkillMetadata
import me.rerere.rikkahub.data.skills.SkillPaths

data class SkillFile(
    val relativePath: String,
    val size: Long,
) {
    val name: String get() = relativePath.substringAfterLast('/')
}

sealed class SkillFileNode {
    data class FileNode(val skillFile: SkillFile) : SkillFileNode()
    data class DirNode(
        val name: String,
        val relativePath: String,
        val children: List<SkillFileNode>,
    ) : SkillFileNode()
}

class SkillDetailVM(
    private val context: Application,
    private val skillManager: SkillManager,
) : ViewModel() {

    private val _tree = MutableStateFlow<List<SkillFileNode>>(emptyList())
    val tree = _tree.asStateFlow()

    private val _readOnly = MutableStateFlow(false)
    val readOnly = _readOnly.asStateFlow()

    /** 技能元信息（名称/中文名/分类/描述），详情页头部卡片用 */
    private val _meta = MutableStateFlow<SkillMetadata?>(null)
    val meta = _meta.asStateFlow()

    private var skillName = ""
    private var skill: SkillMetadata? = null

    fun init(name: String) {
        if (skillName == name) return
        skillName = name
        loadFiles()
    }

    fun loadFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val skill = skillManager.findSkill(skillName) ?: return@launch
            this@SkillDetailVM.skill = skill
            _meta.value = skill
            // 内置技能也允许改名称/分类与附属文件，只有「删除整个技能」仍然拦截
            _readOnly.value = false
            val files = skill.skillDir.walkTopDown()
                .filter { it.isFile }
                .map { SkillFile(it.relativeTo(skill.skillDir).invariantSeparatorsPath, it.length()) }
                .toList()
            _tree.value = buildTree(files, prefix = "")
        }
    }

    private fun buildTree(files: List<SkillFile>, prefix: String): List<SkillFileNode> {
        val (direct, nested) = files.partition { !it.relativePath.removePrefix(prefix).contains('/') }
        val dirs = nested
            .groupBy { it.relativePath.removePrefix(prefix).substringBefore('/') }
            .toSortedMap()
            .map { (dirName, children) ->
                val dirPath = prefix + dirName
                SkillFileNode.DirNode(dirName, dirPath, buildTree(children, "$dirPath/"))
            }
        val fileNodes = direct
            .sortedWith(compareBy({ it.relativePath != "SKILL.md" }, { it.name }))
            .map { SkillFileNode.FileNode(it) }
        return dirs + fileNodes
    }

    fun readFile(skillFile: SkillFile): String {
        val skillDir = skill?.skillDir ?: return ""
        return SkillPaths.resolveSkillFile(skillDir, skillFile.relativePath)
            ?.takeIf { it.exists() }
            ?.readText()
            .orEmpty()
    }

    // Returns null on success, error message on failure
    fun saveFile(relativePath: String, content: String, onResult: (String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_readOnly.value) {
                withContext(
                    Dispatchers.Main
                ) { onResult(context.getString(R.string.skill_detail_page_builtin_readonly)) }
                return@launch
            }
            if (relativePath == "SKILL.md") {
                val name = SkillFrontmatterParser.parse(content)["name"]
                if (name != skillName) {
                    withContext(
                        Dispatchers.Main
                    ) { onResult(context.getString(R.string.skill_detail_page_name_change_error, skillName)) }
                    return@launch
                }
            }
            val success = skillManager.saveSkillFile(skillName, relativePath, content)
            loadFiles()
            withContext(
                Dispatchers.Main
            ) { onResult(if (success) null else context.getString(R.string.skill_detail_page_save_failed)) }
        }
    }

    fun deleteFile(skillFile: SkillFile, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val success = !_readOnly.value && skillManager.deleteSkillFile(skillName, skillFile.relativePath)
            if (success) loadFiles()
            withContext(Dispatchers.Main) { onResult(success) }
        }
    }

    /** 改中文名与分类：写回 SKILL.md 的 frontmatter，正文不动。 */
    fun updateMeta(title: String, category: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = skill ?: return@launch
            val content = runCatching { current.skillFile.readText() }.getOrNull()
            val ok = content != null && runCatching {
                skillManager.saveSkillFile(
                    current.name,
                    "SKILL.md",
                    withSkillMeta(content, title, category),
                )
            }.getOrDefault(false)
            if (ok) loadFiles()
            withContext(Dispatchers.Main) { onDone(ok) }
        }
    }
}
