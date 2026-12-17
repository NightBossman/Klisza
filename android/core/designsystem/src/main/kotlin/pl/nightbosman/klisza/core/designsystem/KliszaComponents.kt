package pl.nightbosman.klisza.core.designsystem

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pl.nightbosman.klisza.core.model.PolishFormats

@Composable
fun polishStringResource(@StringRes id: Int, vararg formatArgs: Any): String {
    val value = if (formatArgs.isEmpty()) stringResource(id) else stringResource(id, *formatArgs)
    return remember(value) { PolishFormats.text(value) }
}

@Composable
fun polishPluralStringResource(@PluralsRes id: Int, count: Int, vararg formatArgs: Any): String {
    val value = if (formatArgs.isEmpty()) pluralStringResource(id, count)
    else pluralStringResource(id, count, *formatArgs)
    return remember(value) { PolishFormats.text(value) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KliszaButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(), content: @Composable RowScope.() -> Unit) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = KliszaSpacing.touchTarget), enabled = enabled,
        shapes = KliszaShapes.buttonShapes, colors = colors, content = content)
}

/** The confirming action of a dialog that deletes or disconnects something, filled red (DS-EKRANY-7). */
@Composable
fun KliszaDestructiveButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) = KliszaButton(onClick, modifier, enabled, ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError), content)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KliszaTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = KliszaSpacing.touchTarget), enabled = enabled,
        shapes = KliszaShapes.buttonShapes, colors = ButtonDefaults.textButtonColors(), elevation = null, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KliszaLoadingIndicator(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (LocalKliszaAnimationsEnabled.current) LoadingIndicator(Modifier.size(48.dp))
        else Box(Modifier.width(48.dp).height(4.dp).progressSemantics()
            .background(MaterialTheme.colorScheme.primary, KliszaShapes.button))
    }
}
