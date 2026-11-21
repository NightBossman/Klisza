package pl.nightbosman.klisza.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object KliszaShapes {
    val tile = RoundedCornerShape(0.dp)
    val selectedTile = RoundedCornerShape(12.dp)
    val albumCover = RoundedCornerShape(16.dp)
    val collection = RoundedCornerShape(20.dp)
    val card = RoundedCornerShape(20.dp)
    val darkroom = RoundedCornerShape(28.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val dialog = RoundedCornerShape(28.dp)
    val snackbar = RoundedCornerShape(12.dp)
    val chip = RoundedCornerShape(8.dp)
    val button = CircleShape
    val pressedButton = RoundedCornerShape(12.dp)
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val buttonShapes = ButtonShapes(button, pressedButton)
    val material = Shapes(extraSmall = RoundedCornerShape(4.dp), small = chip,
        medium = selectedTile, large = card, extraLarge = dialog)
}

object KliszaSpacing {
    val unit = 4.dp
    val screen = 16.dp
    val section = 24.dp
    val mediaGrid = 2.dp
    val albumGrid = 12.dp
    val dayHeader = 40.dp
    val monthHeader = 48.dp
    val touchTarget = 48.dp
    val viewerScrimTop = 120.dp
    val viewerScrimBottom = 180.dp
    val badgeShadow = 1.dp
    const val badgeScrimFraction = .4f
}

object KliszaIconSizes {
    val action = 24.dp
    val viewerAudio = 32.dp
    val chip = 20.dp
    val badgeLarge = 16.dp
    val badgeMedium = 12.dp
    val badgeSmall = 8.dp
}
