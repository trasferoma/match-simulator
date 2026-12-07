package org.tasktelemetry.matchsimulator.android.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class RetroTileShapeTest {

    @Test
    fun theTileCornersAreSquare() {
        assertThat(MatchDimensions.standard.tileCornerRadius).isEqualTo(0.dp)
    }

    @Test
    fun tilesAndTitleBarsTakeTheirShapeFromTheTileCornerRadius() {
        assertThat(MatchTheme.tileShape).isEqualTo(RoundedCornerShape(0.dp))
    }

    @Test
    fun theCornerRadiusOfTheOtherSurfacesIsUnchanged() {
        assertThat(MatchDimensions.standard.cornerRadius).isEqualTo(10.dp)
    }
}
