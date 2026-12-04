package me.rerere.rikkahub.data.db.migrations

import android.util.Log
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val TAG = "Migration_35_36"

/**
 * 会话表新增两个会话级覆盖字段：
 *
 *  - `workspace_id_override`：这条会话用哪个工作区。子代理派发时由 profile 绑定或
 *    设置页默认值写入，装配工具表时优先于父助手的 workspaceId。
 *  - `tool_scope_override`：这条会话的工具白名单（JSON 数组，只减不增）。
 *
 * 这两个字段此前只存在于内存模型里，SubAgentEngine 算出来写进 Conversation 就丢了 ——
 * 重启 App 或会话从数据库重新加载后，子代理会退回「继承父助手工作区 + 父助手全量工具」，
 * 表现为 profile 里绑的工作区不生效、白名单不生效。
 *
 * 旧数据一律填空串，表示没有任何覆盖，行为与升级前一致；`[]` 与空串在读取侧都按
 * 「不裁剪」处理，所以不需要回填。
 */
val Migration_35_36 = object : Migration(35, 36) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Log.i(TAG, "migrate: start migrate from 35 to 36 (conversation overrides)")
        db.beginTransaction()
        try {
            db.execSQL(
                "ALTER TABLE `ConversationEntity` ADD COLUMN `workspace_id_override` TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                "ALTER TABLE `ConversationEntity` ADD COLUMN `tool_scope_override` TEXT NOT NULL DEFAULT '[]'"
            )
            db.setTransactionSuccessful()
            Log.i(TAG, "migrate: migrate from 35 to 36 success")
        } finally {
            db.endTransaction()
        }
    }
}
