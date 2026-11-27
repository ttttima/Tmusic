package com.ttttima.tmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ttttima.tmusic.ui.theme.TmusicColors
import com.ttttima.tmusic.ui.theme.TmusicType

private val FieldShape = RoundedCornerShape(8.dp)

/** Single-line text field: Surface fill, hairline border that brightens on focus. */
@Composable
fun TmusicTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String = placeholder,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(
        if (focused) TmusicColors.TextSecondary.copy(alpha = 0.5f) else TmusicColors.Border,
        tween(PressMillis), label = "fieldBorder",
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = TmusicType.Body.copy(color = TmusicColors.TextPrimary),
        cursorBrush = SolidColor(TmusicColors.TextPrimary),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .background(TmusicColors.GlassTile, FieldShape)
                    .border(1.dp, border, FieldShape)
                    .padding(start = 12.dp, end = if (trailing != null) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    TmusicIcon(leadingIcon, null, tint = TmusicColors.TextTertiary, size = 18.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.text.isEmpty()) {
                        Text(placeholder, style = TmusicType.Body, color = TmusicColors.TextTertiary, maxLines = 1)
                    }
                    inner()
                }
                if (trailing != null) trailing()
            }
        },
    )
}

/** Small labelled field used inside dialogs. */
@Composable
fun LabelledField(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
) {
    Column(modifier) {
        Eyebrow(label)
        Spacer(Modifier.height(6.dp))
        TmusicTextField(
            value, onValueChange, placeholder,
            label = label, imeAction = imeAction, onImeAction = onImeAction, focusRequester = focusRequester,
        )
    }
}

/** Centered dialog as a bordered card, with a tertiary Cancel and a primary confirm. */
@Composable
fun TmusicDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    message: String? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) {
        BlurBehindWindow()
        val blur = rememberWindowBlurSupported()
        TmusicCard(
            Modifier.fillMaxWidth(),
            fill = if (blur) TmusicColors.GlassSheet else TmusicColors.GlassSheetOpaque,
        ) {
            Text(title, style = TmusicType.SectionHeading, color = TmusicColors.TextPrimary)
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(message, style = TmusicType.Body, color = TmusicColors.TextSecondary)
            }
            Spacer(Modifier.height(16.dp))
            content()
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                TertiaryButton("Cancel", onClick = onDismiss)
                PrimaryButton(confirmLabel, onClick = onConfirm, enabled = confirmEnabled)
            }
        }
    }
}

/** One text field, e.g. a playlist name. The field is focused with the text selected. */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val valid = value.text.isNotBlank()
    TmusicDialog(
        title = title,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        confirmEnabled = valid,
        onConfirm = { if (valid) onConfirm(value.text.trim()) },
    ) {
        LabelledField(
            label, value, { value = it },
            focusRequester = focus,
            onImeAction = { if (valid) onConfirm(value.text.trim()) },
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    TmusicDialog(title = title, message = message, onDismiss = onDismiss, confirmLabel = confirmLabel, onConfirm = onConfirm)
}
