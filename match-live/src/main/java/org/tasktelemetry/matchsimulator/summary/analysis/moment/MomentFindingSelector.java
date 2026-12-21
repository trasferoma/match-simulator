package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;
import org.tasktelemetry.matchsimulator.summary.analysis.FigureName;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGap;
import org.tasktelemetry.matchsimulator.summary.analysis.IndicatorGaps;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchIndicators;
import org.tasktelemetry.matchsimulator.summary.analysis.OpposingSector;
import org.tasktelemetry.matchsimulator.summary.analysis.SideIndicators;

public final class MomentFindingSelector {

    private static final SectorSource MIDFIELD_SOURCE = new SectorSource(Role.MIDFIELDER,
            IndicatorGap.DUELS_MIDFIELD, IndicatorGap.POSSESSION_MIDFIELD);
    private static final SectorSource ATTACK_SOURCE = new SectorSource(Role.FORWARD, IndicatorGap.DUELS_ATTACK,
            IndicatorGap.POSSESSION_ATTACK);
    private static final SectorSource DEFENCE_SOURCE = new SectorSource(Role.DEFENDER,
            IndicatorGap.DUELS_DEFENCE, IndicatorGap.POSSESSION_DEFENCE);

    private final MomentReadingConfig config;

    public MomentFindingSelector(MomentReadingConfig config) {
        Objects.requireNonNull(config, "moment reading config must not be null");
        this.config = config;
    }

    public List<MomentFinding> select(IndicatorGaps gaps, MatchIndicators indicators, ReadingScope scope) {
        Objects.requireNonNull(gaps, "gaps must not be null");
        Objects.requireNonNull(indicators, "indicators must not be null");
        Objects.requireNonNull(scope, "scope must not be null");
        List<MomentFinding> found = findAboveNotice(gaps, indicators, scope);
        return rank(found, gaps.viewpoint(), scope);
    }

    private List<MomentFinding> findAboveNotice(IndicatorGaps gaps, MatchIndicators indicators,
            ReadingScope scope) {
        return Arrays.stream(MomentKind.values())
                .flatMap(kind -> findOfKind(kind, gaps, indicators, scope).stream())
                .toList();
    }

    private Optional<MomentFinding> findOfKind(MomentKind kind, IndicatorGaps gaps, MatchIndicators indicators,
            ReadingScope scope) {
        double signedValue = signedValueOf(kind, gaps);
        double magnitude = Math.abs(signedValue);
        MomentThresholds thresholds = thresholdsOf(kind, scope);
        if (magnitude < thresholds.notice()) {
            return Optional.empty();
        }
        MomentLevel level = levelReached(thresholds, magnitude);
        MatchSide viewpoint = gaps.viewpoint();
        MatchSide beneficiary = signedValue > 0.0 ? viewpoint : viewpoint.opposite();
        List<Figure> figures = figuresOf(kind, beneficiary, viewpoint, indicators);
        MomentFinding finding = buildFinding(kind, beneficiary, viewpoint, level, magnitude, figures);
        return Optional.of(finding);
    }

    private double signedValueOf(MomentKind kind, IndicatorGaps gaps) {
        if (kind == MomentKind.CHANCES) {
            return gaps.gap(IndicatorGap.XG_TOTAL);
        }
        SectorSource source = sectorSourceOf(kind);
        double duelsGap = gaps.gap(source.duels());
        double possessionGap = gaps.gap(source.possession());
        return dominanceSeenOnBoth(duelsGap, possessionGap);
    }

    private double dominanceSeenOnBoth(double duelsGap, double possessionGap) {
        boolean isViewpointDominating = duelsGap > 0.0 && possessionGap > 0.0;
        boolean isOpponentDominating = duelsGap < 0.0 && possessionGap < 0.0;
        if (isViewpointDominating) {
            return Math.min(duelsGap, possessionGap);
        }
        if (isOpponentDominating) {
            return Math.max(duelsGap, possessionGap);
        }
        return 0.0;
    }

    private MomentThresholds thresholdsOf(MomentKind kind, ReadingScope scope) {
        KindThresholds kindThresholds = config.thresholds().get(kind);
        return switch (scope) {
            case FIRST_HALF -> kindThresholds.firstHalf();
            case RECENT -> kindThresholds.recent();
        };
    }

    private MomentLevel levelReached(MomentThresholds thresholds, double magnitude) {
        if (magnitude >= thresholds.critical()) {
            return MomentLevel.CRITICAL;
        }
        return MomentLevel.NOTICE;
    }

    private List<Figure> figuresOf(MomentKind kind, MatchSide beneficiary, MatchSide viewpoint,
            MatchIndicators indicators) {
        MatchSide otherSide = beneficiary.opposite();
        SideIndicators beneficiaryIndicators = indicators.of(beneficiary);
        SideIndicators otherIndicators = indicators.of(otherSide);
        List<Figure> figures = new ArrayList<>();
        if (kind == MomentKind.CHANCES) {
            addPair(figures, FigureName.XG_BENEFICIARY, beneficiaryIndicators.expectedGoals(),
                    FigureName.XG_OTHER, otherIndicators.expectedGoals());
            return figures;
        }
        SectorSource source = sectorSourceOf(kind);
        Role viewpointSector = source.viewpointSector();
        Role opposingSector = OpposingSector.of(viewpointSector);
        boolean isBeneficiaryTheViewpoint = beneficiary == viewpoint;
        Role beneficiarySector = isBeneficiaryTheViewpoint ? viewpointSector : opposingSector;
        Role otherSector = isBeneficiaryTheViewpoint ? opposingSector : viewpointSector;
        addSectorFigures(figures, beneficiaryIndicators, beneficiarySector, otherIndicators, otherSector);
        return figures;
    }

    private void addSectorFigures(List<Figure> figures, SideIndicators beneficiary, Role beneficiarySector,
            SideIndicators other, Role otherSector) {
        double beneficiaryDuels = beneficiary.duelsWonShare().get(beneficiarySector);
        double otherDuels = other.duelsWonShare().get(otherSector);
        addPair(figures, FigureName.DUELS_WON_BENEFICIARY, beneficiaryDuels, FigureName.DUELS_WON_OTHER,
                otherDuels);
        double beneficiaryPossession = beneficiary.possessionShare().get(beneficiarySector);
        double otherPossession = other.possessionShare().get(otherSector);
        addPair(figures, FigureName.POSSESSION_BENEFICIARY, beneficiaryPossession, FigureName.POSSESSION_OTHER,
                otherPossession);
        double beneficiaryMen = beneficiary.averageMen().get(beneficiarySector);
        double otherMen = other.averageMen().get(otherSector);
        addPair(figures, FigureName.MEN_BENEFICIARY, beneficiaryMen, FigureName.MEN_OTHER, otherMen);
    }

    private void addPair(List<Figure> figures, FigureName beneficiaryName, double beneficiaryValue,
            FigureName otherName, double otherValue) {
        Figure beneficiaryFigure = new Figure(beneficiaryName, beneficiaryValue);
        figures.add(beneficiaryFigure);
        Figure otherFigure = new Figure(otherName, otherValue);
        figures.add(otherFigure);
    }

    private MomentFinding buildFinding(MomentKind kind, MatchSide beneficiary, MatchSide viewpoint,
            MomentLevel level, double magnitude, List<Figure> figures) {
        Optional<MomentLever> lever = leverAgainst(kind, beneficiary, viewpoint);
        Optional<CoachAdvice> advice = lever.map(MomentLever::advice);
        Optional<Role> adviceSector = lever.flatMap(MomentLever::sector);
        Optional<PlayStyle> advisedStyle = lever.flatMap(MomentLever::style);
        return new MomentFinding(kind, beneficiary, level, magnitude, figures, advice, adviceSector, advisedStyle);
    }

    private Optional<MomentLever> leverAgainst(MomentKind kind, MatchSide beneficiary, MatchSide viewpoint) {
        if (beneficiary == viewpoint) {
            return Optional.empty();
        }
        MomentLever lever = config.levers().get(kind);
        return Optional.ofNullable(lever);
    }

    private List<MomentFinding> rank(List<MomentFinding> found, MatchSide viewpoint, ReadingScope scope) {
        Comparator<MomentFinding> againstViewpointFirst = Comparator
                .comparing(finding -> finding.beneficiary() == viewpoint);
        Comparator<MomentLevel> criticalFirst = Comparator.reverseOrder();
        Comparator<MomentFinding> byLevel = Comparator.comparing(MomentFinding::level, criticalFirst);
        Comparator<MomentFinding> smallestRatioFirst = Comparator
                .comparingDouble(finding -> ratioToReachedThreshold(finding, scope));
        Comparator<MomentFinding> largestRatioFirst = smallestRatioFirst.reversed();
        Comparator<MomentFinding> byPriority = Comparator.comparingInt(this::priorityIndexOf);
        Comparator<MomentFinding> byImportance = againstViewpointFirst
                .thenComparing(byLevel)
                .thenComparing(largestRatioFirst)
                .thenComparing(byPriority);
        return found.stream()
                .sorted(byImportance)
                .toList();
    }

    private double ratioToReachedThreshold(MomentFinding finding, ReadingScope scope) {
        MomentThresholds thresholds = thresholdsOf(finding.kind(), scope);
        double reachedThreshold = switch (finding.level()) {
            case NOTICE -> thresholds.notice();
            case CRITICAL -> thresholds.critical();
        };
        return finding.value() / reachedThreshold;
    }

    private int priorityIndexOf(MomentFinding finding) {
        return config.priority().indexOf(finding.kind());
    }

    private static SectorSource sectorSourceOf(MomentKind kind) {
        return switch (kind) {
            case MIDFIELD -> MIDFIELD_SOURCE;
            case ATTACK -> ATTACK_SOURCE;
            case DEFENCE -> DEFENCE_SOURCE;
            case CHANCES -> throw new IllegalArgumentException("moment kind has no sector: " + kind);
        };
    }

    private record SectorSource(Role viewpointSector, IndicatorGap duels, IndicatorGap possession) {
    }
}
