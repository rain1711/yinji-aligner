package org.alignertracker.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.alignertracker.app.R

/** Original editable VectorDrawables tinted cleanly in sky-blue (IN) or warm-coral (OUT). */
@Composable
internal fun AlignerStatusIllustration(wearing: Boolean, compact: Boolean = false) {
    val tint = if (wearing) YinjiTheme.colors.wearing else YinjiTheme.colors.removed
    Image(
        painterResource(
            if (wearing) R.drawable.aligner_status_in else R.drawable.aligner_status_out
        ),
        contentDescription = stringResource(if (wearing) R.string.state_in else R.string.state_out),
        modifier =
            if (compact) Modifier.size(width = 50.dp, height = 38.dp)
            else Modifier.size(width = 160.dp, height = 120.dp),
        colorFilter = ColorFilter.tint(tint),
    )
}
