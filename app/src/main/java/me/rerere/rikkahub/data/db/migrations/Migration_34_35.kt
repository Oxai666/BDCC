package me.rerere.rikkahub.data.db.migrations

import android.util.Log
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val TAG = "Migration_34_35"

/**
 * 新建 `agent_runs` 统一运行台账表。
 *
 * 这一版原本写成 `AutoMigration(from = 34, to = 35)`。AutoMigration 需要把
 * `35.json` 作为产物落盘才算完；而本仓库 `app/schemas/` 里从来没有 35.json
 * （34 之后就直接跳到了 35，schema 没导出）。当 version 还是 35 时这不疼 ——
 * 当前版本不需要读自己的 schema。等 version 升到 36，Room 要规划 35 → 36 这条
 * 路径，就必须先拿到 35 的 schema 来校验收敛结果，于是编译期直接报
 * 「Schema '35.json' required for migration was not found」。
 *
 * 改成手写迁移后不再依赖 schema 文件：建表语句直接照 [AgentRun] 实体抄，
 * 索引名与实体上声明的保持一致，Room 的手写迁移不参与 schema diff。
 */
val Migration_34_35 = object : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        Log.i(TAG, "migrate: start migrate from 34 to 35 (agent_runs)")
        db.beginTransaction()
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `agent_runs` (" +
                    "`id` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`domain_id` TEXT NOT NULL, " +
                    "`parent_run_id` TEXT, " +
                    "`status` TEXT NOT NULL, " +
                    "`created_at_ms` INTEGER NOT NULL, " +
                    "`updated_at_ms` INTEGER NOT NULL, " +
                    "`started_at_ms` INTEGER, " +
                    "`finished_at_ms` INTEGER, " +
                    "`last_error` TEXT, " +
                    "`metadata_json` TEXT, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_runs_status` ON `agent_runs` (`status`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_runs_kind_dom` ON `agent_runs` (`kind`, `domain_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_runs_parent` ON `agent_runs` (`parent_run_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_runs_updated_at` ON `agent_runs` (`updated_at_ms`)"
            )
            db.setTransactionSuccessful()
            Log.i(TAG, "migrate: migrate from 34 to 35 success")
        } finally {
            db.endTransaction()
        }
    }
}
