package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class CauseSelector {

    private static final SectorIndicators DEFENCE = new SectorIndicators(Role.DEFENDER, IndicatorGap.MEN_DEFENCE,
            IndicatorGap.QUALITY_DEFENCE, IndicatorGap.DUELS_DEFENCE, IndicatorGap.POSSESSION_DEFENCE);
    private static final SectorIndicators MIDFIELD = new SectorIndicators(Role.MIDFIELDER,
            IndicatorGap.MEN_MIDFIELD, IndicatorGap.QUALITY_MIDFIELD, IndicatorGap.DUELS_MIDFIELD,
            IndicatorGap.POSSESSION_MIDFIELD);
    private static final SectorIndicators ATTACK = new SectorIndicators(Role.FORWARD, IndicatorGap.MEN_ATTACK,
            IndicatorGap.QUALITY_ATTACK, IndicatorGap.DUELS_ATTACK, IndicatorGap.POSSESSION_ATTACK);
    private static final List<SectorIndicators> SECTORS = List.of(DEFENCE, MIDFIELD, ATTACK);

    private static final OriginCause COUNTER_ATTACK_ORIGIN = new OriginCause(CauseKind.COUNTER_ATTACKS,
            IndicatorGap.XG_COUNTER_ATTACK, ChanceOrigin.COUNTER_ATTACK);
    private static final OriginCause SET_PIECE_ORIGIN = new OriginCause(CauseKind.SET_PIECES,
            IndicatorGap.XG_SET_PIECE, ChanceOrigin.SET_PIECE);
    private static final OriginCause HEADER_ORIGIN = new OriginCause(CauseKind.HEADERS_FROM_PLAY,
            IndicatorGap.XG_HEADER_FROM_PLAY, ChanceOrigin.HEADER_FROM_PLAY);
    private static final List<OriginCause> ORIGINS = List.of(COUNTER_ATTACK_ORIGIN, SET_PIECE_ORIGIN,
            HEADER_ORIGIN);
    private static final Set<CauseKind> TACTICAL_KINDS = EnumSet.of(CauseKind.SECTOR_NUMBERS,
            CauseKind.SECTOR_QUALITY, CauseKind.OPPONENT_STYLE, CauseKind.COUNTER_ATTACKS, CauseKind.SET_PIECES,
            CauseKind.HEADERS_FROM_PLAY);

    private final AnalysisConfig config;

    public CauseSelector(AnalysisConfig config) {
        Objects.requireNonNull(config, "analysis config must not be null");
        this.config = config;
    }

    public List<MatchCause> select(IndicatorGaps gaps, MatchIndicators indicators, MatchVerdict verdict) {
        Objects.requireNonNull(gaps, "gaps must not be null");
        Objects.requireNonNull(indicators, "indicators must not be null");
        Objects.requireNonNull(verdict, "verdict must not be null");
        MatchSide viewpoint = gaps.viewpoint();
        List<CauseCandidate> found = findCandidates(gaps, indicators, verdict);
        List<CauseCandidate> agreeing = keepAgreeingWithVerdict(found, verdict, viewpoint);
        List<CauseCandidate> distinct = dropOpponentStyleRepeatingSectorCause(agreeing);
        List<CauseCandidate> ranked = rankByWeight(distinct);
        List<CauseCandidate> kept = keepMostWeighty(ranked);
        return addAdvice(kept, viewpoint);
    }

    private List<CauseCandidate> findCandidates(IndicatorGaps gaps, MatchIndicators indicators,
            MatchVerdict verdict) {
        List<CauseCandidate> sectorCauses = findSectorCauses(gaps, indicators);
        List<CauseCandidate> opponentStyleCauses = findOpponentStyleCauses(gaps, indicators);
        List<CauseCandidate> originCauses = findOriginCauses(gaps, indicators);
        List<CauseCandidate> luckCauses = findLuckCauses(gaps, indicators, verdict);
        List<CauseCandidate> eventCauses = findEventCauses(gaps);
        return Stream.of(sectorCauses, opponentStyleCauses, originCauses, luckCauses, eventCauses)
                .flatMap(List::stream)
                .toList();
    }

    private List<CauseCandidate> findSectorCauses(IndicatorGaps gaps, MatchIndicators indicators) {
        return SECTORS.stream()
                .flatMap(sector -> findCausesOfSector(sector, gaps, indicators).stream())
                .toList();
    }

    private List<CauseCandidate> findCausesOfSector(SectorIndicators sector, IndicatorGaps gaps,
            MatchIndicators indicators) {
        Optional<CauseCandidate> numbers = findSectorCause(CauseKind.SECTOR_NUMBERS, sector.men(), sector, gaps,
                indicators);
        Optional<CauseCandidate> quality = findSectorCause(CauseKind.SECTOR_QUALITY, sector.quality(), sector,
                gaps, indicators);
        return Stream.of(numbers, quality)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<CauseCandidate> findSectorCause(CauseKind kind, IndicatorGap paperGap,
            SectorIndicators sector, IndicatorGaps gaps, MatchIndicators indicators) {
        Optional<Reading> onPaper = readGap(paperGap, gaps);
        Optional<Reading> confirmed = onPaper
                .filter(reading -> isConfirmedByObservedDominance(reading, sector, gaps));
        MatchSide viewpoint = gaps.viewpoint();
        return confirmed.map(reading -> buildSectorCause(kind, reading, sector, viewpoint, indicators));
    }

    private boolean isConfirmedByObservedDominance(Reading onPaper, SectorIndicators sector,
            IndicatorGaps gaps) {
        Optional<Reading> duels = readGap(sector.duels(), gaps);
        Optional<Reading> possession = readGap(sector.possession(), gaps);
        return Stream.of(duels, possession)
                .flatMap(Optional::stream)
                .anyMatch(observed -> isDominanceOnTheSameSide(observed, onPaper));
    }

    private boolean isDominanceOnTheSameSide(Reading observed, Reading onPaper) {
        boolean isSameSide = observed.favoured() == onPaper.favoured();
        boolean reachesConfirmationLevel = observed.severity().compareTo(config.sectorConfirmationLevel()) >= 0;
        return isSameSide && reachesConfirmationLevel;
    }

    private CauseCandidate buildSectorCause(CauseKind kind, Reading reading, SectorIndicators sector,
            MatchSide viewpoint, MatchIndicators indicators) {
        Sides sides = sidesOf(indicators, reading.favoured());
        Role beneficiarySector = sectorOfBeneficiary(sector, reading.favoured(), viewpoint);
        Role opposingSector = OpposingSector.of(beneficiarySector);
        List<Figure> figures = new ArrayList<>();
        addPaperAdvantage(figures, kind, beneficiarySector, opposingSector, sides);
        addObservedDominance(figures, beneficiarySector, opposingSector, sides);
        addMarginOfDefenceOverAttack(figures, kind, beneficiarySector, opposingSector, sides);
        Qualifiers qualifiers = Qualifiers.ofSector(beneficiarySector);
        return buildCandidate(kind, reading, figures, qualifiers);
    }

    private Role sectorOfBeneficiary(SectorIndicators sectorSeenByViewpoint, MatchSide beneficiary,
            MatchSide viewpoint) {
        Role sectorOfViewpoint = sectorSeenByViewpoint.role();
        if (beneficiary == viewpoint) {
            return sectorOfViewpoint;
        }
        return OpposingSector.of(sectorOfViewpoint);
    }

    private void addPaperAdvantage(List<Figure> figures, CauseKind kind, Role beneficiarySector,
            Role opposingSector, Sides sides) {
        if (kind == CauseKind.SECTOR_NUMBERS) {
            double beneficiaryMen = sides.beneficiary().averageMen().get(beneficiarySector);
            double otherMen = sides.other().averageMen().get(opposingSector);
            addPair(figures, FigureName.MEN_BENEFICIARY, beneficiaryMen, FigureName.MEN_OTHER, otherMen);
            return;
        }
        double beneficiaryQuality = sides.beneficiary().averageQuality().get(beneficiarySector);
        double otherQuality = sides.other().averageQuality().get(opposingSector);
        addPair(figures, FigureName.QUALITY_BENEFICIARY, beneficiaryQuality, FigureName.QUALITY_OTHER,
                otherQuality);
    }

    private void addObservedDominance(List<Figure> figures, Role beneficiarySector, Role opposingSector,
            Sides sides) {
        double beneficiaryDuels = sides.beneficiary().duelsWonShare().get(beneficiarySector);
        double otherDuels = sides.other().duelsWonShare().get(opposingSector);
        addPair(figures, FigureName.DUELS_WON_BENEFICIARY, beneficiaryDuels, FigureName.DUELS_WON_OTHER,
                otherDuels);
        double beneficiaryPossession = sides.beneficiary().possessionShare().get(beneficiarySector);
        double otherPossession = sides.other().possessionShare().get(opposingSector);
        addPair(figures, FigureName.POSSESSION_BENEFICIARY, beneficiaryPossession, FigureName.POSSESSION_OTHER,
                otherPossession);
    }

    private void addMarginOfDefenceOverAttack(List<Figure> figures, CauseKind kind, Role beneficiarySector,
            Role opposingSector, Sides sides) {
        boolean hasMargin = kind == CauseKind.SECTOR_NUMBERS && beneficiarySector != Role.MIDFIELDER;
        if (!hasMargin) {
            return;
        }
        double beneficiaryMen = sides.beneficiary().averageMen().get(beneficiarySector);
        double otherMen = sides.other().averageMen().get(opposingSector);
        boolean isBeneficiaryTheDefence = beneficiarySector == Role.DEFENDER;
        double defenceMen = isBeneficiaryTheDefence ? beneficiaryMen : otherMen;
        double attackMen = isBeneficiaryTheDefence ? otherMen : beneficiaryMen;
        double realMargin = defenceMen - attackMen;
        int referenceDefenders = config.referenceMen().get(Role.DEFENDER);
        int referenceForwards = config.referenceMen().get(Role.FORWARD);
        double normalMargin = referenceDefenders - referenceForwards;
        Figure normalMarginFigure = new Figure(FigureName.MARGIN_NORMAL, normalMargin);
        figures.add(normalMarginFigure);
        Figure realMarginFigure = new Figure(FigureName.MARGIN_REAL, realMargin);
        figures.add(realMarginFigure);
    }

    private List<CauseCandidate> findOpponentStyleCauses(IndicatorGaps gaps, MatchIndicators indicators) {
        double advantage = gaps.gap(IndicatorGap.STYLE_ADVANTAGE);
        boolean isWithinNoise = Math.abs(advantage) <= config.styleAdvantageNoiseMargin();
        if (isWithinNoise) {
            return List.of();
        }
        Optional<Reading> onTable = readGap(IndicatorGap.STYLE_ADVANTAGE, gaps);
        Optional<Reading> visible = onTable.filter(reading -> isVisibleInExpectedGoals(reading, gaps));
        Optional<Reading> notCounterAttack = visible
                .filter(reading -> !playsCounterAttack(reading.favoured(), indicators));
        return notCounterAttack
                .map(reading -> buildOpponentStyleCause(reading, advantage, indicators))
                .stream()
                .toList();
    }

    private boolean isVisibleInExpectedGoals(Reading onTable, IndicatorGaps gaps) {
        Optional<Reading> expectedGoals = readGap(IndicatorGap.XG_TOTAL, gaps);
        return expectedGoals.isPresent() && expectedGoals.get().favoured() == onTable.favoured();
    }

    private boolean playsCounterAttack(MatchSide side, MatchIndicators indicators) {
        SideIndicators sideIndicators = indicators.of(side);
        return sideIndicators.dominantStyle() == PlayStyle.COUNTER_ATTACK;
    }

    private CauseCandidate buildOpponentStyleCause(Reading reading, double advantage,
            MatchIndicators indicators) {
        Sides sides = sidesOf(indicators, reading.favoured());
        List<Figure> figures = new ArrayList<>();
        double advantageForBeneficiary = Math.abs(advantage);
        Figure styleAdvantage = new Figure(FigureName.STYLE_ADVANTAGE, advantageForBeneficiary);
        figures.add(styleAdvantage);
        addPair(figures, FigureName.XG_BENEFICIARY, sides.beneficiary().expectedGoals(), FigureName.XG_OTHER,
                sides.other().expectedGoals());
        double possession = sides.beneficiary().overallPossessionShare();
        Figure possessionFigure = new Figure(FigureName.POSSESSION_BENEFICIARY, possession);
        figures.add(possessionFigure);
        PlayStyle beneficiaryStyle = sides.beneficiary().dominantStyle();
        PlayStyle otherStyle = sides.other().dominantStyle();
        Qualifiers qualifiers = Qualifiers.ofStyles(beneficiaryStyle, otherStyle);
        return buildCandidate(CauseKind.OPPONENT_STYLE, reading, figures, qualifiers);
    }

    private List<CauseCandidate> findOriginCauses(IndicatorGaps gaps, MatchIndicators indicators) {
        return ORIGINS.stream()
                .flatMap(origin -> findOriginCause(origin, gaps, indicators).stream())
                .toList();
    }

    private Optional<CauseCandidate> findOriginCause(OriginCause origin, IndicatorGaps gaps,
            MatchIndicators indicators) {
        Optional<Reading> reading = readGap(origin.gap(), gaps);
        Optional<Reading> scored = reading
                .filter(found -> hasScoredEnoughFromOrigin(found.favoured(), origin, indicators));
        return scored.map(found -> buildOriginCause(origin, found, indicators));
    }

    private boolean hasScoredEnoughFromOrigin(MatchSide side, OriginCause origin, MatchIndicators indicators) {
        int goalsFromOrigin = indicators.of(side).goalsByOrigin().get(origin.origin());
        return goalsFromOrigin >= config.minimumGoalsForActionCause();
    }

    private CauseCandidate buildOriginCause(OriginCause origin, Reading reading, MatchIndicators indicators) {
        Sides sides = sidesOf(indicators, reading.favoured());
        double beneficiaryExpectedGoals = sides.beneficiary().expectedGoalsByOrigin().get(origin.origin());
        double otherExpectedGoals = sides.other().expectedGoalsByOrigin().get(origin.origin());
        double beneficiaryGoals = sides.beneficiary().goalsByOrigin().get(origin.origin());
        double otherGoals = sides.other().goalsByOrigin().get(origin.origin());
        List<Figure> figures = new ArrayList<>();
        addPair(figures, FigureName.XG_BENEFICIARY, beneficiaryExpectedGoals, FigureName.XG_OTHER,
                otherExpectedGoals);
        addPair(figures, FigureName.GOALS_BENEFICIARY, beneficiaryGoals, FigureName.GOALS_OTHER, otherGoals);
        Qualifiers qualifiers = Qualifiers.none();
        return buildCandidate(origin.kind(), reading, figures, qualifiers);
    }

    private List<CauseCandidate> findLuckCauses(IndicatorGaps gaps, MatchIndicators indicators,
            MatchVerdict verdict) {
        if (!isVerdictAgainstExpectedGoals(gaps, verdict)) {
            return List.of();
        }
        Optional<Reading> reading = readGap(IndicatorGap.LUCK, gaps);
        return reading
                .map(found -> buildLuckCause(found, indicators))
                .stream()
                .toList();
    }

    private boolean isVerdictAgainstExpectedGoals(IndicatorGaps gaps, MatchVerdict verdict) {
        double expectedGoalsBalance = gaps.gap(IndicatorGap.XG_TOTAL);
        return switch (verdict) {
            case WIN -> expectedGoalsBalance < 0.0;
            case LOSS -> expectedGoalsBalance > 0.0;
            case DRAW -> expectedGoalsBalance != 0.0;
        };
    }

    private CauseCandidate buildLuckCause(Reading reading, MatchIndicators indicators) {
        Sides sides = sidesOf(indicators, reading.favoured());
        List<Figure> figures = new ArrayList<>();
        addPair(figures, FigureName.GOALS_BENEFICIARY, sides.beneficiary().goals(), FigureName.GOALS_OTHER,
                sides.other().goals());
        addPair(figures, FigureName.XG_BENEFICIARY, sides.beneficiary().expectedGoals(), FigureName.XG_OTHER,
                sides.other().expectedGoals());
        Qualifiers qualifiers = Qualifiers.none();
        return buildCandidate(CauseKind.LUCK, reading, figures, qualifiers);
    }

    private List<CauseCandidate> findEventCauses(IndicatorGaps gaps) {
        MatchSide viewpoint = gaps.viewpoint();
        return gaps.effects().stream()
                .filter(effect -> isRelevantToViewpoint(effect, viewpoint))
                .flatMap(effect -> findEventCause(effect).stream())
                .toList();
    }

    private boolean isRelevantToViewpoint(EventEffect effect, MatchSide viewpoint) {
        boolean isOpponentStyleChange = effect.kind() == CauseKind.STYLE_CHANGE
                && effect.affectedSide() != viewpoint;
        return !isOpponentStyleChange;
    }

    private Optional<CauseCandidate> findEventCause(EventEffect effect) {
        IndicatorGap indicator = effectIndicatorOf(effect.kind());
        double change = effect.gapPer10After() - effect.gapPer10Before();
        Optional<Reading> reading = readValue(indicator, change, effect.affectedSide());
        return reading.map(found -> buildEventCause(effect, found));
    }

    private IndicatorGap effectIndicatorOf(CauseKind kind) {
        return switch (kind) {
            case DISMISSAL -> IndicatorGap.EFFECT_DISMISSAL;
            case INJURY -> IndicatorGap.EFFECT_INJURY;
            case STYLE_CHANGE -> IndicatorGap.EFFECT_STYLE_CHANGE;
            default -> throw new IllegalArgumentException("cause kind has no event effect indicator: " + kind);
        };
    }

    private CauseCandidate buildEventCause(EventEffect effect, Reading reading) {
        List<Figure> figures = new ArrayList<>();
        Figure minute = new Figure(FigureName.MINUTE, effect.minute());
        figures.add(minute);
        Figure gapBefore = new Figure(FigureName.GAP_PER_10_BEFORE, effect.gapPer10Before());
        figures.add(gapBefore);
        Figure gapAfter = new Figure(FigureName.GAP_PER_10_AFTER, effect.gapPer10After());
        figures.add(gapAfter);
        Qualifiers qualifiers = qualifiersOfEvent(effect);
        return buildCandidate(effect.kind(), reading, figures, qualifiers);
    }

    private Qualifiers qualifiersOfEvent(EventEffect effect) {
        if (effect.kind() == CauseKind.STYLE_CHANGE) {
            PlayStyle newStyle = effect.newStyle().orElseThrow();
            return Qualifiers.ofStyleChange(newStyle);
        }
        return Qualifiers.ofAffectedSide(effect.affectedSide());
    }

    private List<CauseCandidate> keepAgreeingWithVerdict(List<CauseCandidate> candidates, MatchVerdict verdict,
            MatchSide viewpoint) {
        return candidates.stream()
                .filter(candidate -> agreesWithVerdict(candidate, verdict, viewpoint))
                .toList();
    }

    private boolean agreesWithVerdict(CauseCandidate candidate, MatchVerdict verdict, MatchSide viewpoint) {
        boolean favoursViewpoint = candidate.beneficiary() == viewpoint;
        return switch (verdict) {
            case WIN -> favoursViewpoint;
            case LOSS -> !favoursViewpoint;
            case DRAW -> true;
        };
    }

    private List<CauseCandidate> dropOpponentStyleRepeatingSectorCause(List<CauseCandidate> candidates) {
        Set<MatchSide> sectorBeneficiaries = beneficiariesOfSectorCauses(candidates);
        return candidates.stream()
                .filter(candidate -> !repeatsSectorCause(candidate, sectorBeneficiaries))
                .toList();
    }

    private Set<MatchSide> beneficiariesOfSectorCauses(List<CauseCandidate> candidates) {
        Set<MatchSide> beneficiaries = EnumSet.noneOf(MatchSide.class);
        for (CauseCandidate candidate : candidates) {
            if (isSectorCause(candidate)) {
                beneficiaries.add(candidate.beneficiary());
            }
        }
        return beneficiaries;
    }

    private boolean isSectorCause(CauseCandidate candidate) {
        CauseKind kind = candidate.kind();
        return kind == CauseKind.SECTOR_NUMBERS || kind == CauseKind.SECTOR_QUALITY;
    }

    private boolean repeatsSectorCause(CauseCandidate candidate, Set<MatchSide> sectorBeneficiaries) {
        boolean isOpponentStyle = candidate.kind() == CauseKind.OPPONENT_STYLE;
        return isOpponentStyle && sectorBeneficiaries.contains(candidate.beneficiary());
    }

    private List<CauseCandidate> rankByWeight(List<CauseCandidate> candidates) {
        Comparator<CauseSeverity> mostSevereFirst = Comparator.reverseOrder();
        Comparator<Double> largestRatioFirst = Comparator.reverseOrder();
        Comparator<CauseCandidate> strongLuckFirst = Comparator.comparing(this::isNotStrongLuck);
        Comparator<CauseCandidate> bySeverity = Comparator.comparing(CauseCandidate::severity, mostSevereFirst);
        Comparator<CauseCandidate> byRatio = Comparator.comparing(CauseCandidate::ratio, largestRatioFirst);
        Comparator<CauseCandidate> byPriority = Comparator.comparingInt(this::priorityIndexOf);
        Comparator<CauseCandidate> byWeight = strongLuckFirst
                .thenComparing(bySeverity)
                .thenComparing(byRatio)
                .thenComparing(byPriority);
        return candidates.stream()
                .sorted(byWeight)
                .toList();
    }

    private boolean isNotStrongLuck(CauseCandidate candidate) {
        boolean isLuck = candidate.kind() == CauseKind.LUCK;
        boolean isStrong = candidate.severity().compareTo(CauseSeverity.STRONG) >= 0;
        return !(isLuck && isStrong);
    }

    private int priorityIndexOf(CauseCandidate candidate) {
        return config.priority().indexOf(candidate.kind());
    }

    private List<CauseCandidate> keepMostWeighty(List<CauseCandidate> ranked) {
        return ranked.stream()
                .limit(config.maxCauses())
                .toList();
    }

    private List<MatchCause> addAdvice(List<CauseCandidate> candidates, MatchSide viewpoint) {
        List<MatchCause> causes = candidates.stream()
                .map(CauseCandidate::cause)
                .toList();
        Optional<MatchCause> praisedCause = findFirstTacticalCauseInFavour(causes, viewpoint);
        return causes.stream()
                .map(cause -> adviseCause(cause, viewpoint, praisedCause))
                .toList();
    }

    private Optional<MatchCause> findFirstTacticalCauseInFavour(List<MatchCause> causes, MatchSide viewpoint) {
        return causes.stream()
                .filter(cause -> isTacticalCauseInFavour(cause, viewpoint))
                .findFirst();
    }

    private boolean isTacticalCauseInFavour(MatchCause cause, MatchSide viewpoint) {
        boolean favoursViewpoint = cause.beneficiary() == viewpoint;
        return favoursViewpoint && TACTICAL_KINDS.contains(cause.kind());
    }

    private MatchCause adviseCause(MatchCause cause, MatchSide viewpoint, Optional<MatchCause> praisedCause) {
        Advice advice = adviceFor(cause, viewpoint, praisedCause);
        return new MatchCause(cause.kind(), cause.beneficiary(), cause.severity(), cause.sector(), cause.style(),
                cause.otherStyle(), cause.figures(), advice.advice(), advice.advisedStyle(),
                cause.affectedSide());
    }

    private Advice adviceFor(MatchCause cause, MatchSide viewpoint, Optional<MatchCause> praisedCause) {
        if (isTacticalCauseInFavour(cause, viewpoint)) {
            return keepWhatWorksOnlyOnPraisedCause(cause, praisedCause);
        }
        boolean favoursViewpoint = cause.beneficiary() == viewpoint;
        return switch (cause.kind()) {
            case LUCK, DISMISSAL, INJURY, SET_PIECES, HEADERS_FROM_PLAY -> Advice.none();
            case STYLE_CHANGE -> styleChangeAdvice(cause, favoursViewpoint);
            case SECTOR_NUMBERS -> Advice.of(CoachAdvice.REINFORCE_SECTOR_NUMBERS);
            case SECTOR_QUALITY -> Advice.of(CoachAdvice.REINFORCE_SECTOR_QUALITY);
            case COUNTER_ATTACKS -> Advice.of(CoachAdvice.COVER_AGAINST_COUNTER_ATTACKS);
            case OPPONENT_STYLE -> changeStyleAdvice(cause);
        };
    }

    private Advice keepWhatWorksOnlyOnPraisedCause(MatchCause cause, Optional<MatchCause> praisedCause) {
        boolean isPraised = praisedCause.filter(praised -> praised == cause).isPresent();
        if (isPraised) {
            return Advice.of(CoachAdvice.KEEP_WHAT_WORKS);
        }
        return Advice.none();
    }

    private Advice styleChangeAdvice(MatchCause cause, boolean favoursViewpoint) {
        if (!favoursViewpoint) {
            return Advice.of(CoachAdvice.AVOID_STYLE_CHANGE);
        }
        if (isChangeToSituationalStyle(cause)) {
            return Advice.none();
        }
        return Advice.of(CoachAdvice.REPEAT_STYLE_CHANGE);
    }

    private boolean isChangeToSituationalStyle(MatchCause cause) {
        PlayStyle newStyle = cause.style().orElseThrow();
        return newStyle.isSituational();
    }

    private Advice changeStyleAdvice(MatchCause cause) {
        PlayStyle opponentStyle = cause.style().orElseThrow();
        PlayStyle bestStyle = findBestStyleAgainst(opponentStyle);
        return Advice.changeStyleTo(bestStyle);
    }

    private PlayStyle findBestStyleAgainst(PlayStyle opponentStyle) {
        StyleAdvantages advantages = config.styleAdvantages();
        Comparator<PlayStyle> byAdvantage = Comparator
                .comparingDouble(style -> advantages.of(style, opponentStyle));
        PlayStyle[] allStyles = PlayStyle.values();
        return Arrays.stream(allStyles)
                .filter(style -> !style.isSituational())
                .max(byAdvantage)
                .orElseThrow();
    }

    private Optional<Reading> readGap(IndicatorGap indicator, IndicatorGaps gaps) {
        double value = gaps.gap(indicator);
        return readValue(indicator, value, gaps.viewpoint());
    }

    private Optional<Reading> readValue(IndicatorGap indicator, double value, MatchSide positiveSide) {
        SeverityThresholds thresholds = config.thresholds().get(indicator);
        double magnitude = Math.abs(value);
        if (magnitude < thresholds.moderate()) {
            return Optional.empty();
        }
        CauseSeverity severity = severityReached(thresholds, magnitude);
        double levelThreshold = thresholdAt(thresholds, severity);
        MatchSide favoured = value > 0.0 ? positiveSide : positiveSide.opposite();
        Reading reading = new Reading(favoured, severity, magnitude / levelThreshold);
        return Optional.of(reading);
    }

    private static CauseSeverity severityReached(SeverityThresholds thresholds, double magnitude) {
        if (magnitude >= thresholds.extreme()) {
            return CauseSeverity.EXTREME;
        }
        if (magnitude >= thresholds.strong()) {
            return CauseSeverity.STRONG;
        }
        return CauseSeverity.MODERATE;
    }

    private static double thresholdAt(SeverityThresholds thresholds, CauseSeverity severity) {
        return switch (severity) {
            case MODERATE -> thresholds.moderate();
            case STRONG -> thresholds.strong();
            case EXTREME -> thresholds.extreme();
        };
    }

    private static Sides sidesOf(MatchIndicators indicators, MatchSide beneficiary) {
        SideIndicators beneficiaryIndicators = indicators.of(beneficiary);
        MatchSide otherSide = beneficiary.opposite();
        SideIndicators otherIndicators = indicators.of(otherSide);
        return new Sides(beneficiaryIndicators, otherIndicators);
    }

    private static void addPair(List<Figure> figures, FigureName beneficiaryName, double beneficiaryValue,
            FigureName otherName, double otherValue) {
        Figure beneficiaryFigure = new Figure(beneficiaryName, beneficiaryValue);
        figures.add(beneficiaryFigure);
        Figure otherFigure = new Figure(otherName, otherValue);
        figures.add(otherFigure);
    }

    private static CauseCandidate buildCandidate(CauseKind kind, Reading reading, List<Figure> figures,
            Qualifiers qualifiers) {
        Optional<CoachAdvice> noAdvice = Optional.empty();
        Optional<PlayStyle> noAdvisedStyle = Optional.empty();
        MatchCause cause = new MatchCause(kind, reading.favoured(), reading.severity(), qualifiers.sector(),
                qualifiers.style(), qualifiers.otherStyle(), figures, noAdvice, noAdvisedStyle,
                qualifiers.affectedSide());
        return new CauseCandidate(cause, reading.ratio());
    }

    private record SectorIndicators(Role role, IndicatorGap men, IndicatorGap quality, IndicatorGap duels,
            IndicatorGap possession) {
    }

    private record OriginCause(CauseKind kind, IndicatorGap gap, ChanceOrigin origin) {
    }

    private record Reading(MatchSide favoured, CauseSeverity severity, double ratio) {
    }

    private record Sides(SideIndicators beneficiary, SideIndicators other) {
    }

    private record CauseCandidate(MatchCause cause, double ratio) {

        CauseKind kind() {
            return cause.kind();
        }

        MatchSide beneficiary() {
            return cause.beneficiary();
        }

        CauseSeverity severity() {
            return cause.severity();
        }
    }

    private record Qualifiers(Optional<Role> sector, Optional<PlayStyle> style, Optional<PlayStyle> otherStyle,
            Optional<MatchSide> affectedSide) {

        static Qualifiers none() {
            Optional<Role> noSector = Optional.empty();
            Optional<PlayStyle> noStyle = Optional.empty();
            Optional<PlayStyle> noOtherStyle = Optional.empty();
            Optional<MatchSide> noAffectedSide = Optional.empty();
            return new Qualifiers(noSector, noStyle, noOtherStyle, noAffectedSide);
        }

        static Qualifiers ofSector(Role sector) {
            Qualifiers qualifiers = none();
            Optional<Role> sectorOfCause = Optional.of(sector);
            return new Qualifiers(sectorOfCause, qualifiers.style(), qualifiers.otherStyle(),
                    qualifiers.affectedSide());
        }

        static Qualifiers ofStyles(PlayStyle style, PlayStyle otherStyle) {
            Qualifiers qualifiers = none();
            Optional<PlayStyle> styleOfCause = Optional.of(style);
            Optional<PlayStyle> otherStyleOfCause = Optional.of(otherStyle);
            return new Qualifiers(qualifiers.sector(), styleOfCause, otherStyleOfCause,
                    qualifiers.affectedSide());
        }

        static Qualifiers ofAffectedSide(MatchSide affectedSide) {
            Qualifiers qualifiers = none();
            Optional<MatchSide> affected = Optional.of(affectedSide);
            return new Qualifiers(qualifiers.sector(), qualifiers.style(), qualifiers.otherStyle(), affected);
        }

        static Qualifiers ofStyleChange(PlayStyle newStyle) {
            Qualifiers qualifiers = none();
            Optional<PlayStyle> styleOfCause = Optional.of(newStyle);
            return new Qualifiers(qualifiers.sector(), styleOfCause, qualifiers.otherStyle(),
                    qualifiers.affectedSide());
        }
    }

    private record Advice(Optional<CoachAdvice> advice, Optional<PlayStyle> advisedStyle) {

        static Advice none() {
            Optional<CoachAdvice> noAdvice = Optional.empty();
            Optional<PlayStyle> noStyle = Optional.empty();
            return new Advice(noAdvice, noStyle);
        }

        static Advice of(CoachAdvice advice) {
            Optional<CoachAdvice> given = Optional.of(advice);
            Optional<PlayStyle> noStyle = Optional.empty();
            return new Advice(given, noStyle);
        }

        static Advice changeStyleTo(PlayStyle style) {
            Optional<CoachAdvice> given = Optional.of(CoachAdvice.CHANGE_STYLE);
            Optional<PlayStyle> advised = Optional.of(style);
            return new Advice(given, advised);
        }
    }
}
