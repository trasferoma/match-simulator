package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.LineSlide;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Offset;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Posture;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.SectorHeights;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.SpecialPoints;

class ChoreographyConfigTest {

    private final ChoreographyConfig defaults = ChoreographyConfig.defaults();

    @Test
    void theDefaultsPutThePossessingTeamWiderAndHigherThanTheOneWithoutTheBall() {
        Posture withBall = defaults.withBall();
        Posture withoutBall = defaults.withoutBall();

        assertThat(withBall.width()).isGreaterThan(withoutBall.width());
        assertThat(withBall.midfieldGap()).isGreaterThan(withoutBall.midfieldGap());
        assertThat(withBall.forwardGap()).isGreaterThan(withoutBall.forwardGap());
        assertThat(withBall.defenceDrop()).isLessThan(withoutBall.defenceDrop());
    }

    @Test
    void theKickOffHeightsGrowFromTheGoalkeeperToTheForwards() {
        SectorHeights heights = defaults.kickOffHeights();

        assertThat(heights.heightOf(Role.GOALKEEPER)).isLessThan(heights.heightOf(Role.DEFENDER));
        assertThat(heights.heightOf(Role.DEFENDER)).isLessThan(heights.heightOf(Role.MIDFIELDER));
        assertThat(heights.heightOf(Role.MIDFIELDER)).isLessThan(heights.heightOf(Role.FORWARD));
        assertThat(heights.forwards()).isLessThan(0.5);
    }

    @Test
    void theDefaultSpecialPointsSitOnTheEndOfThePitchWhereTheyShould() {
        SpecialPoints points = defaults.specialPoints();

        assertThat(points.goalMouth().y()).isEqualTo(1.0);
        assertThat(points.wideOfGoal().y()).isEqualTo(1.0);
        assertThat(points.cornerFlag()).isEqualTo(new PitchPoint(1.0, 1.0));
        assertThat(Math.abs(points.goalMouth().x() - 0.5)).isLessThan(0.0538);
        assertThat(Math.abs(points.wideOfGoal().x() - 0.5)).isGreaterThan(0.0538);
    }

    @Test
    void theDefaultSetPieceDistancesAreTheOnesOfTheLawsOfTheGame() {
        SetPieceStaging staging = defaults.setPieceStaging();

        assertThat(staging.goalKick().ballMetres()).isEqualTo(5.5);
        assertThat(staging.wall().distanceMetres()).isEqualTo(9.15);
        assertThat(staging.penalty().spotMetres()).isEqualTo(11.0);
        assertThat(staging.wall().size()).isBetween(3, 4);
    }

    @Test
    void aWallWithoutPlayersAndALineBeyondThePitchAreRefusedNamingTheirParameters() {
        SetPieceStaging staging = defaults.setPieceStaging();
        SetPieceStaging.Penalty tooFar = new SetPieceStaging.Penalty(11.0, 200.0, 22.0, 0.7, 0.01);

        assertThatThrownBy(() -> new SetPieceStaging.FreeKickWall(9.15, 0, 1.4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wall.size");
        assertThatThrownBy(() -> new SetPieceStaging(staging.pitchLengthMetres(), staging.pitchWidthMetres(),
                staging.goalKick(), staging.takerBehindBall(), staging.cornerCentralBand(), staging.wall(), tooFar))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("penalty.defendersLineMetres");
    }

    @Test
    void aLineSlideFollowsTheBallAndStaysBetweenItsLimits() {
        LineSlide slide = defaults.defenceSlide();

        assertThat(slide.heightAt(0.0, 0.0)).isEqualTo(slide.lowest());
        assertThat(slide.heightAt(1.0, 0.0)).isEqualTo(slide.highest());
        assertThat(slide.heightAt(0.5, 0.0)).isGreaterThan(slide.heightAt(0.3, 0.0));
        assertThat(slide.heightAt(0.5, 0.06)).isLessThan(slide.heightAt(0.5, 0.0));
    }

    @Test
    void theSectorHeightsReplaceTheForwardsOnly() {
        SectorHeights heights = new SectorHeights(0.03, 0.14, 0.29, 0.44);

        SectorHeights lowered = heights.withForwards(0.3);

        assertThat(lowered).isEqualTo(new SectorHeights(0.03, 0.14, 0.29, 0.3));
    }

    @Test
    void aWidthMustBeAboveZeroAndAtMostOne() {
        assertThatThrownBy(() -> new Posture(0.0, 0.0, 0.2, 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("posture.width");
        assertThatThrownBy(() -> new Posture(1.1, 0.0, 0.2, 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("posture.width");
        assertThatThrownBy(() -> new Posture(Double.NaN, 0.0, 0.2, 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("posture.width");
    }

    @Test
    void aPostureNamesTheParameterOutOfRange() {
        assertThatThrownBy(() -> new Posture(1.0, -0.1, 0.2, 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("posture.defenceDrop")
                .hasMessageContaining("-0.1");
        assertThatThrownBy(() -> new Posture(1.0, 0.0, 1.5, 0.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("posture.midfieldGap");
        assertThatThrownBy(() -> new Posture(1.0, 0.0, 0.2, Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("posture.forwardGap");
    }

    @Test
    void sectorHeightsOutsideThePitchAreRefused() {
        assertThatThrownBy(() -> new SectorHeights(0.03, 0.14, 0.29, 1.2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sectorHeights.forwards");
        assertThatThrownBy(() -> new SectorHeights(-0.1, 0.14, 0.29, 0.4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sectorHeights.goalkeeper");
    }

    @Test
    void aLineSlideWithTheLowestAboveTheHighestIsRefused() {
        assertThatThrownBy(() -> new LineSlide(0.08, 0.5, 0.6, 0.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lineSlide.lowest");
        assertThatThrownBy(() -> new LineSlide(0.08, 2.0, 0.1, 0.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lineSlide.slope");
    }

    @Test
    void anOffsetOutsideThePitchIsRefused() {
        assertThatThrownBy(() -> new Offset(-0.01, 0.02))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("offset.lateral");
        assertThatThrownBy(() -> new Offset(0.01, 1.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("offset.ahead");
    }

    @Test
    void aMissingSpecialPointNamesItsParameter() {
        PitchPoint point = new PitchPoint(0.5, 0.5);

        assertThatThrownBy(() -> new SpecialPoints(point, point, null, point, point))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("specialPoints.cornerFlag");
    }

    @Test
    void aMissingComponentNamesItsParameter() {
        assertThatThrownBy(() -> configWith(null, defaults.defenceSlide()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("goalkeeperSlide");
        assertThatThrownBy(() -> configWith(defaults.goalkeeperSlide(), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("defenceSlide");
    }

    @Test
    void theKickOffWidthMustBeAboveZeroAndAtMostOne() {
        assertThatThrownBy(() -> configWithKickOffWidth(0.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("kickOffWidth");
        assertThatThrownBy(() -> configWithKickOffWidth(1.01))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("kickOffWidth");
    }

    @Test
    void theLateralShiftMustBeWithinTheUnitInterval() {
        assertThatThrownBy(() -> configWithMargins(-0.1, 0.04, 0.02, 0.97, 0.025))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lateralShift");
        assertThatThrownBy(() -> configWithMargins(Double.NaN, 0.04, 0.02, 0.97, 0.025))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lateralShift");
    }

    @Test
    void theSideMarginMustLeaveRoomOnThePitch() {
        assertThatThrownBy(() -> configWithMargins(0.18, 0.6, 0.02, 0.97, 0.025))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sideMargin");
        assertThatThrownBy(() -> configWithMargins(0.18, -0.01, 0.02, 0.97, 0.025))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sideMargin");
    }

    @Test
    void theLowestLineHeightMustNotBeAboveTheHighest() {
        assertThatThrownBy(() -> configWithMargins(0.18, 0.04, 0.8, 0.5, 0.025))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minLineHeight")
                .hasMessageContaining("maxLineHeight");
        assertThatThrownBy(() -> configWithMargins(0.18, 0.04, 0.02, 1.3, 0.025))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxLineHeight");
    }

    @Test
    void theDistanceFromTheLastLineMustFitBehindTheHighestDefenceLine() {
        assertThatThrownBy(() -> configWithMargins(0.18, 0.04, 0.02, 0.97, 0.6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("forwardsDistanceFromLastLine");
        assertThatThrownBy(() -> configWithMargins(0.18, 0.04, 0.02, 0.97, -0.01))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("forwardsDistanceFromLastLine");
    }

    @Test
    void theLinesMustKeepTheForwardsOnThePitch() {
        Posture tooTall = new Posture(1.0, 0.0, 0.3, 0.3);

        assertThatThrownBy(() -> configWithPostures(tooTall, defaults.withoutBall()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("withBall");
        assertThatThrownBy(() -> configWithPostures(defaults.withBall(), tooTall))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("withoutBall");
    }

    private ChoreographyConfig configWith(LineSlide goalkeeperSlide, LineSlide defenceSlide) {
        return new ChoreographyConfig(defaults.withBall(), defaults.withoutBall(), defaults.kickOffHeights(),
                defaults.kickOffWidth(), goalkeeperSlide, defenceSlide, defaults.lateralShift(),
                defaults.sideMargin(), defaults.minLineHeight(), defaults.maxLineHeight(),
                defaults.forwardsDistanceFromLastLine(), defaults.opponentBesideBall(), defaults.ballBesideShooter(),
                defaults.specialPoints(), defaults.setPieceStaging());
    }

    private ChoreographyConfig configWithKickOffWidth(double kickOffWidth) {
        return new ChoreographyConfig(defaults.withBall(), defaults.withoutBall(), defaults.kickOffHeights(),
                kickOffWidth, defaults.goalkeeperSlide(), defaults.defenceSlide(), defaults.lateralShift(),
                defaults.sideMargin(), defaults.minLineHeight(), defaults.maxLineHeight(),
                defaults.forwardsDistanceFromLastLine(), defaults.opponentBesideBall(), defaults.ballBesideShooter(),
                defaults.specialPoints(), defaults.setPieceStaging());
    }

    private ChoreographyConfig configWithPostures(Posture withBall, Posture withoutBall) {
        return new ChoreographyConfig(withBall, withoutBall, defaults.kickOffHeights(), defaults.kickOffWidth(),
                defaults.goalkeeperSlide(), defaults.defenceSlide(), defaults.lateralShift(), defaults.sideMargin(),
                defaults.minLineHeight(), defaults.maxLineHeight(), defaults.forwardsDistanceFromLastLine(),
                defaults.opponentBesideBall(), defaults.ballBesideShooter(), defaults.specialPoints(),
                defaults.setPieceStaging());
    }

    private ChoreographyConfig configWithMargins(double lateralShift, double sideMargin, double minLineHeight,
            double maxLineHeight, double forwardsDistanceFromLastLine) {
        return new ChoreographyConfig(defaults.withBall(), defaults.withoutBall(), defaults.kickOffHeights(),
                defaults.kickOffWidth(), defaults.goalkeeperSlide(), defaults.defenceSlide(), lateralShift,
                sideMargin, minLineHeight, maxLineHeight, forwardsDistanceFromLastLine,
                defaults.opponentBesideBall(), defaults.ballBesideShooter(), defaults.specialPoints(),
                defaults.setPieceStaging());
    }
}
