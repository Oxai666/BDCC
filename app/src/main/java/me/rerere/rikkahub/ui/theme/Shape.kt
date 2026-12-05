package me.rerere.rikkahub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * FLIT 形状 token。
 *
 * 设置行 12dp、卡片 16/24/28dp、输入框和按钮用胶囊形。
 */
object AppShapes {
    val CardLarge = RoundedCornerShape(28.dp)
    val CardMedium = RoundedCornerShape(24.dp)
    val CardSmall = RoundedCornerShape(16.dp)
    val SettingItem = RoundedCornerShape(12.dp)

    val ButtonPill = RoundedCornerShape(50)
    val ButtonRounded = RoundedCornerShape(20.dp)
    val ButtonSquared = RoundedCornerShape(12.dp)

    val InputField = RoundedCornerShape(16.dp)
    val SearchField = RoundedCornerShape(50)

    val Chip = RoundedCornerShape(12.dp)
    val Tag = RoundedCornerShape(50)

    val Dialog = RoundedCornerShape(28.dp)
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    val Avatar = RoundedCornerShape(50)
    val IconButton = RoundedCornerShape(50)
    val Indicator = RoundedCornerShape(8.dp)

    val ListItem = RoundedCornerShape(16.dp)
    val ListItemFirst = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    val ListItemLast = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)

    val MessageOutgoing = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 20.dp,
        bottomEnd = 6.dp,
    )
    val MessageIncoming = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 6.dp,
        bottomEnd = 20.dp,
    )
}

val RikkaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
