package pl.nightbosman.klisza.photos

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import pl.nightbosman.klisza.core.designsystem.LocalKliszaAnimationsEnabled
import pl.nightbosman.klisza.core.designsystem.icons.Heart
import pl.nightbosman.klisza.core.designsystem.icons.HeartFilled
import pl.nightbosman.klisza.core.designsystem.icons.KliszaIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FavoriteIcon(favorite: Boolean, description: String?, modifier: Modifier, tint: Color,
    resetKey: Any? = Unit) {
    val animations = LocalKliszaAnimationsEnabled.current
    val motion = MaterialTheme.motionScheme
    val scale = remember { Animatable(1f) }
    var lastResetKey by remember { mutableStateOf(resetKey) }
    var wasFavorite by remember { mutableStateOf(favorite) }
    LaunchedEffect(resetKey, favorite, animations) {
        if (lastResetKey != resetKey) {
            lastResetKey = resetKey
            wasFavorite = favorite
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        val pulse = favorite && !wasFavorite && animations
        wasFavorite = favorite
        scale.snapTo(1f)
        if (pulse) {
            scale.animateTo(1.2f, motion.fastSpatialSpec())
            scale.animateTo(1f, motion.fastSpatialSpec())
        }
    }
    Icon(if (favorite) KliszaIcons.HeartFilled else KliszaIcons.Heart, description,
        modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }, tint = tint)
}
