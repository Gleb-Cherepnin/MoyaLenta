package app.moyalenta.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/** Нажатие с понятной подписью действия для TalkBack. */
fun Modifier.clickableRow(label: String, onClick: () -> Unit): Modifier =
    clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
