package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.analysis.BaseFigures;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.FieldSetup;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;
import org.tasktelemetry.matchsimulator.summary.analysis.FigureName;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchCause;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchVerdict;
import org.tasktelemetry.matchsimulator.summary.analysis.OpposingSector;
import org.tasktelemetry.matchsimulator.summary.analysis.SideAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.SideLineup;

public final class MatchAnalysisPresenter {

    private static final String NO_TEXT = "";
    private static final Object[] NO_ARGUMENTS = new Object[0];
    private static final String ONE_DECIMAL = "%.1f";
    private static final String TWO_DECIMALS = "%.2f";
    private static final int PERCENT = 100;
    private static final String NEGATIVE_ZERO = "^-(0[,.]0+)$";
    private static final Set<Long> MINUTES_READ_WITH_A_VOWEL = Set.of(1L, 8L, 11L);
    private static final long FIRST_MINUTE_OF_THE_EIGHTIES = 80L;
    private static final long LAST_MINUTE_OF_THE_EIGHTIES = 89L;
    private static final double WHOLE_COUNT_TOLERANCE = 0.05;
    private static final long FIRST_SPELLED_OUT_COUNT = 2L;
    private static final List<AnalysisText> SPELLED_OUT_COUNTS = List.of(AnalysisText.COUNT_TWO,
            AnalysisText.COUNT_THREE, AnalysisText.COUNT_FOUR, AnalysisText.COUNT_FIVE);

    private static final List<FigureName> SECTOR_NUMBERS_FIGURES = List.of(FigureName.MEN_BENEFICIARY,
            FigureName.MEN_OTHER, FigureName.DUELS_WON_BENEFICIARY, FigureName.DUELS_WON_OTHER,
            FigureName.POSSESSION_BENEFICIARY, FigureName.POSSESSION_OTHER);
    private static final List<FigureName> SECTOR_MARGIN_FIGURES = List.of(FigureName.MEN_BENEFICIARY,
            FigureName.MEN_OTHER, FigureName.DUELS_WON_BENEFICIARY, FigureName.DUELS_WON_OTHER,
            FigureName.POSSESSION_BENEFICIARY, FigureName.POSSESSION_OTHER, FigureName.MARGIN_NORMAL,
            FigureName.MARGIN_REAL);
    private static final List<FigureName> SECTOR_QUALITY_FIGURES = List.of(FigureName.QUALITY_BENEFICIARY,
            FigureName.QUALITY_OTHER, FigureName.DUELS_WON_BENEFICIARY, FigureName.DUELS_WON_OTHER,
            FigureName.POSSESSION_BENEFICIARY, FigureName.POSSESSION_OTHER);
    private static final List<FigureName> OPPONENT_STYLE_FIGURES = List.of(FigureName.STYLE_ADVANTAGE,
            FigureName.XG_BENEFICIARY, FigureName.XG_OTHER, FigureName.POSSESSION_BENEFICIARY);
    private static final List<FigureName> CHANCE_FIGURES = List.of(FigureName.XG_BENEFICIARY, FigureName.XG_OTHER,
            FigureName.GOALS_BENEFICIARY, FigureName.GOALS_OTHER);
    private static final List<FigureName> EVENT_EFFECT_FIGURES = List.of(FigureName.MINUTE,
            FigureName.GAP_PER_10_BEFORE, FigureName.GAP_PER_10_AFTER);
    private static final List<FigureName> LUCK_FIGURES = List.of(FigureName.GOALS_BENEFICIARY,
            FigureName.GOALS_OTHER, FigureName.XG_BENEFICIARY, FigureName.XG_OTHER);

    private final UserMessages messages;

    public MatchAnalysisPresenter(UserMessages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public static MatchAnalysisPresenter italian() {
        UserMessages italian = UserMessages.italian();
        return new MatchAnalysisPresenter(italian);
    }

    public MatchAnalysisView analysisOf(MatchAnalysis analysis, MatchSide viewpoint, String homeName,
            String awayName) {
        Objects.requireNonNull(analysis, "analysis must not be null");
        Objects.requireNonNull(viewpoint, "viewpoint must not be null");
        Objects.requireNonNull(homeName, "home name must not be null");
        Objects.requireNonNull(awayName, "away name must not be null");
        SideAnalysis sideAnalysis = analysis.of(viewpoint);
        String title = describeAnalysisTitle();
        String resultLine = describeResult(analysis.fieldScore(), homeName, awayName);
        List<String> lineupLines = describeLineups(analysis, homeName, awayName);
        String verdictLine = describeVerdict(sideAnalysis);
        String shootoutNote = describeShootoutNote(analysis);
        List<MatchAnalysisView.Cause> causes = describeCauses(sideAnalysis, viewpoint);
        String emptyText = describeEmptyText(causes);
        List<String> baseLines = describeBaseLines(analysis.baseFigures(), causes, homeName, awayName);
        return new MatchAnalysisView(title, resultLine, lineupLines, verdictLine, shootoutNote, causes, emptyText,
                baseLines);
    }

    private String describeAnalysisTitle() {
        return messages.text(AnalysisText.TITLE);
    }

    private String describeResult(Score score, String homeName, String awayName) {
        return messages.text(AnalysisText.RESULT_LINE, homeName, score.home(), score.away(), awayName);
    }

    private List<String> describeLineups(MatchAnalysis analysis, String homeName, String awayName) {
        SideLineup homeLineup = analysis.lineupOf(MatchSide.HOME);
        SideLineup awayLineup = analysis.lineupOf(MatchSide.AWAY);
        String homeLine = describeLineup(homeName, homeLineup);
        String awayLine = describeLineup(awayName, awayLineup);
        return List.of(homeLine, awayLine);
    }

    private String describeLineup(String teamName, SideLineup lineup) {
        FieldSetup start = lineup.start();
        String startFormation = start.deployment().label();
        String startStyle = messages.text(start.style());
        if (!lineup.hasChanged()) {
            return messages.text(AnalysisText.LINEUP_LINE, teamName, startFormation, startStyle);
        }
        FieldSetup end = lineup.end();
        String endFormation = end.deployment().label();
        String endStyle = messages.text(end.style());
        return messages.text(AnalysisText.LINEUP_LINE_CHANGED, teamName, startFormation, startStyle, endFormation,
                endStyle);
    }

    private String describeVerdict(SideAnalysis sideAnalysis) {
        AnalysisText verdictText = AnalysisText.verdictOf(sideAnalysis.verdict());
        return messages.text(verdictText);
    }

    private String describeShootoutNote(MatchAnalysis analysis) {
        if (!analysis.decidedByShootout()) {
            return NO_TEXT;
        }
        return messages.text(AnalysisText.SHOOTOUT_NOTE);
    }

    private List<MatchAnalysisView.Cause> describeCauses(SideAnalysis sideAnalysis, MatchSide viewpoint) {
        MatchVerdict verdict = sideAnalysis.verdict();
        return sideAnalysis.causes().stream()
                .map(cause -> describeCause(cause, viewpoint, verdict))
                .toList();
    }

    private String describeEmptyText(List<MatchAnalysisView.Cause> causes) {
        if (!causes.isEmpty()) {
            return NO_TEXT;
        }
        return messages.text(AnalysisText.EMPTY_TEXT);
    }

    private List<String> describeBaseLines(BaseFigures baseFigures, List<MatchAnalysisView.Cause> causes,
            String homeName, String awayName) {
        if (!causes.isEmpty()) {
            return List.of();
        }
        String shots = describeBaseShots(baseFigures, homeName, awayName);
        String expectedGoals = describeBaseExpectedGoals(baseFigures, homeName, awayName);
        String possession = describeBasePossession(baseFigures, homeName, awayName);
        return List.of(shots, expectedGoals, possession);
    }

    private String describeBaseShots(BaseFigures baseFigures, String homeName, String awayName) {
        return messages.text(AnalysisText.BASE_SHOTS, homeName, baseFigures.homeShots(), awayName,
                baseFigures.awayShots());
    }

    private String describeBaseExpectedGoals(BaseFigures baseFigures, String homeName, String awayName) {
        String homeExpectedGoals = formatDecimal(baseFigures.homeExpectedGoals(), TWO_DECIMALS);
        String awayExpectedGoals = formatDecimal(baseFigures.awayExpectedGoals(), TWO_DECIMALS);
        return messages.text(AnalysisText.BASE_EXPECTED_GOALS, homeName, homeExpectedGoals, awayName,
                awayExpectedGoals);
    }

    private String describeBasePossession(BaseFigures baseFigures, String homeName, String awayName) {
        double homeShare = baseFigures.homePossessionShare();
        long homePercent = Math.round(homeShare * PERCENT);
        long awayPercent = PERCENT - homePercent;
        return messages.text(AnalysisText.BASE_POSSESSION, homeName, homePercent, awayName, awayPercent);
    }

    private MatchAnalysisView.Cause describeCause(MatchCause cause, MatchSide viewpoint, MatchVerdict verdict) {
        String title = describeTitle(cause, viewpoint);
        String figureLine = describeFigures(cause, viewpoint, verdict);
        String adviceText = describeAdvice(cause);
        List<String> figureLines = List.of(figureLine);
        return new MatchAnalysisView.Cause(title, figureLines, adviceText);
    }

    private String describeTitle(MatchCause cause, MatchSide viewpoint) {
        AnalysisText titleText = AnalysisText.titleOf(cause, viewpoint);
        Object[] arguments = titleArguments(cause, viewpoint);
        return messages.text(titleText, arguments);
    }

    private Object[] titleArguments(MatchCause cause, MatchSide viewpoint) {
        return switch (cause.kind()) {
            case SECTOR_NUMBERS -> sectorNumbersTitleArguments(cause, viewpoint);
            case SECTOR_QUALITY -> sectorArguments(cause);
            case OPPONENT_STYLE -> opponentStyleTitleArguments(cause);
            case DISMISSAL, INJURY -> minuteArguments(cause);
            case STYLE_CHANGE -> styleChangeTitleArguments(cause);
            case COUNTER_ATTACKS, SET_PIECES, HEADERS_FROM_PLAY, LUCK -> NO_ARGUMENTS;
        };
    }

    private Object[] sectorArguments(MatchCause cause) {
        Role sector = requiredOf(cause.sector(), cause, "sector");
        String sectorText = messages.text(sector);
        return new Object[] { sectorText };
    }

    private Object[] sectorNumbersTitleArguments(MatchCause cause, MatchSide viewpoint) {
        Role beneficiarySector = requiredOf(cause.sector(), cause, "sector");
        boolean isViewpointTheBeneficiary = cause.beneficiary() == viewpoint;
        Role sectorOfTheViewpoint = isViewpointTheBeneficiary ? beneficiarySector
                : OpposingSector.of(beneficiarySector);
        String sectorText = messages.text(sectorOfTheViewpoint);
        return new Object[] { sectorText };
    }

    private Object[] opponentStyleTitleArguments(MatchCause cause) {
        PlayStyle beneficiaryStyle = requiredOf(cause.style(), cause, "style");
        PlayStyle otherStyle = requiredOf(cause.otherStyle(), cause, "other style");
        String beneficiaryStyleText = messages.text(beneficiaryStyle);
        String otherStyleText = messages.text(otherStyle);
        return new Object[] { beneficiaryStyleText, otherStyleText };
    }

    private Object[] minuteArguments(MatchCause cause) {
        String minute = formatFigure(cause, FigureName.MINUTE);
        return new Object[] { minute };
    }

    private Object[] styleChangeTitleArguments(MatchCause cause) {
        PlayStyle newStyle = requiredOf(cause.style(), cause, "style");
        String newStyleText = messages.text(newStyle);
        String minute = formatFigure(cause, FigureName.MINUTE);
        return new Object[] { newStyleText, minute };
    }

    private AnalysisText chooseFiguresText(MatchCause cause, MatchSide viewpoint, MatchVerdict verdict) {
        boolean isLuckInADraw = cause.kind() == CauseKind.LUCK && verdict == MatchVerdict.DRAW;
        if (isLuckInADraw) {
            return AnalysisText.luckInADrawFiguresOf(cause, viewpoint);
        }
        return AnalysisText.figuresOf(cause, viewpoint);
    }

    private String describeFigures(MatchCause cause, MatchSide viewpoint, MatchVerdict verdict) {
        AnalysisText figuresText = chooseFiguresText(cause, viewpoint, verdict);
        List<FigureName> names = figureNamesOf(cause);
        List<String> figureValues = names.stream()
                .map(name -> formatFigure(cause, name))
                .toList();
        List<String> sectorMatchup = describeSectorMatchup(cause);
        Object[] arguments = Stream.concat(figureValues.stream(), sectorMatchup.stream()).toArray();
        return messages.text(figuresText, arguments);
    }

    private List<String> describeSectorMatchup(MatchCause cause) {
        boolean isSectorCause = cause.kind() == CauseKind.SECTOR_NUMBERS || cause.kind() == CauseKind.SECTOR_QUALITY;
        if (!isSectorCause) {
            return List.of();
        }
        Role beneficiarySector = requiredOf(cause.sector(), cause, "sector");
        Role opposingSector = OpposingSector.of(beneficiarySector);
        AnalysisText beneficiaryPlayersText = AnalysisText.playersOf(beneficiarySector);
        AnalysisText opposingPlayersText = AnalysisText.playersOf(opposingSector);
        String beneficiaryPlayers = messages.text(beneficiaryPlayersText);
        String opposingPlayers = messages.text(opposingPlayersText);
        String zone = messages.text(beneficiarySector);
        return List.of(beneficiaryPlayers, opposingPlayers, zone);
    }

    private List<FigureName> figureNamesOf(MatchCause cause) {
        return switch (cause.kind()) {
            case SECTOR_NUMBERS -> AnalysisText.tellsMargin(cause) ? SECTOR_MARGIN_FIGURES : SECTOR_NUMBERS_FIGURES;
            case SECTOR_QUALITY -> SECTOR_QUALITY_FIGURES;
            case OPPONENT_STYLE -> OPPONENT_STYLE_FIGURES;
            case COUNTER_ATTACKS, SET_PIECES, HEADERS_FROM_PLAY -> CHANCE_FIGURES;
            case DISMISSAL, INJURY, STYLE_CHANGE -> EVENT_EFFECT_FIGURES;
            case LUCK -> LUCK_FIGURES;
        };
    }

    private String formatFigure(MatchCause cause, FigureName name) {
        double value = valueOf(cause, name);
        return switch (name) {
            case MEN_BENEFICIARY, MEN_OTHER, QUALITY_BENEFICIARY, QUALITY_OTHER -> formatDecimal(value, ONE_DECIMAL);
            case DUELS_WON_BENEFICIARY, DUELS_WON_OTHER, POSSESSION_BENEFICIARY, POSSESSION_OTHER ->
                    formatWhole(value * PERCENT);
            case XG_BENEFICIARY, XG_OTHER, GAP_PER_10_BEFORE, GAP_PER_10_AFTER, STYLE_ADVANTAGE ->
                    formatDecimal(value, TWO_DECIMALS);
            case GOALS_BENEFICIARY, GOALS_OTHER -> formatWhole(value);
            case MARGIN_NORMAL -> describeNormalMargin(cause, value);
            case MARGIN_REAL -> describeRealMargin(value);
            case MINUTE -> describeAtMinute(value);
        };
    }

    private double valueOf(MatchCause cause, FigureName name) {
        return cause.figures().stream()
                .filter(figure -> figure.name() == name)
                .findFirst()
                .map(Figure::value)
                .orElseThrow(() -> new IllegalStateException(
                        "cause " + cause.kind() + " has no figure " + name));
    }

    private String formatDecimal(double value, String pattern) {
        String text = String.format(Locale.ITALIAN, pattern, value);
        return text.replaceFirst(NEGATIVE_ZERO, "$1");
    }

    private String describeAtMinute(double minute) {
        long wholeMinute = Math.round(minute);
        AnalysisText preposition = isReadWithAVowel(wholeMinute) ? AnalysisText.AT_MINUTE_BEFORE_VOWEL
                : AnalysisText.AT_MINUTE;
        return messages.text(preposition, wholeMinute);
    }

    private boolean isReadWithAVowel(long minute) {
        boolean isInTheEighties = minute >= FIRST_MINUTE_OF_THE_EIGHTIES && minute <= LAST_MINUTE_OF_THE_EIGHTIES;
        return isInTheEighties || MINUTES_READ_WITH_A_VOWEL.contains(minute);
    }

    private String describeNormalMargin(MatchCause cause, double normalMargin) {
        long men = Math.round(normalMargin);
        if (men == 0) {
            return messages.text(AnalysisText.MEN_NONE);
        }
        if (men == 1) {
            return messages.text(AnalysisText.MEN_ONE);
        }
        double realMargin = valueOf(cause, FigureName.MARGIN_REAL);
        String count = isWholeCount(realMargin) ? spellOut(men) : String.valueOf(men);
        return messages.text(AnalysisText.MEN_MANY, count);
    }

    private String describeRealMargin(double realMargin) {
        boolean isWhole = isWholeCount(realMargin);
        long rounded = Math.round(realMargin);
        long magnitude = Math.abs(rounded);
        boolean isMore = realMargin > 0;
        if (isWhole && magnitude == 0) {
            return messages.text(AnalysisText.MARGIN_NONE);
        }
        if (isWhole && magnitude == 1) {
            AnalysisText unit = isMore ? AnalysisText.MARGIN_MORE_ONE : AnalysisText.MARGIN_LESS_ONE;
            return messages.text(unit);
        }
        double decimalMagnitude = Math.abs(realMargin);
        String count = isWhole ? spellOut(magnitude) : formatDecimal(decimalMagnitude, ONE_DECIMAL);
        AnalysisText many = isMore ? AnalysisText.MARGIN_MORE_MANY : AnalysisText.MARGIN_LESS_MANY;
        return messages.text(many, count);
    }

    private boolean isWholeCount(double value) {
        long rounded = Math.round(value);
        return Math.abs(value - rounded) < WHOLE_COUNT_TOLERANCE;
    }

    private String spellOut(long count) {
        boolean isSpelledOut = count >= FIRST_SPELLED_OUT_COUNT
                && count < FIRST_SPELLED_OUT_COUNT + SPELLED_OUT_COUNTS.size();
        if (!isSpelledOut) {
            return String.valueOf(count);
        }
        AnalysisText spelledOut = SPELLED_OUT_COUNTS.get((int) (count - FIRST_SPELLED_OUT_COUNT));
        return messages.text(spelledOut);
    }

    private String formatWhole(double value) {
        long rounded = Math.round(value);
        return String.valueOf(rounded);
    }

    private String describeAdvice(MatchCause cause) {
        return cause.advice()
                .map(advice -> describeAdvice(advice, cause))
                .orElse(NO_TEXT);
    }

    private String describeAdvice(CoachAdvice advice, MatchCause cause) {
        AnalysisText adviceText = AnalysisText.adviceOf(advice);
        Object[] arguments = adviceArguments(advice, cause);
        return messages.text(adviceText, arguments);
    }

    private Object[] adviceArguments(CoachAdvice advice, MatchCause cause) {
        return switch (advice) {
            case REINFORCE_SECTOR_NUMBERS, REINFORCE_SECTOR_QUALITY -> advisedSectorArguments(cause);
            case CHANGE_STYLE -> advisedStyleArguments(cause);
            case COVER_AGAINST_COUNTER_ATTACKS, REPEAT_STYLE_CHANGE, AVOID_STYLE_CHANGE, KEEP_WHAT_WORKS ->
                    NO_ARGUMENTS;
        };
    }

    private Object[] advisedSectorArguments(MatchCause cause) {
        Role beneficiarySector = requiredOf(cause.sector(), cause, "sector");
        Role sectorToReinforce = OpposingSector.of(beneficiarySector);
        String sectorText = messages.text(sectorToReinforce);
        return new Object[] { sectorText };
    }

    private Object[] advisedStyleArguments(MatchCause cause) {
        PlayStyle advisedStyle = requiredOf(cause.advisedStyle(), cause, "advised style");
        String advisedStyleText = messages.text(advisedStyle);
        return new Object[] { advisedStyleText };
    }

    private <T> T requiredOf(Optional<T> value, MatchCause cause, String description) {
        return value.orElseThrow(() -> new IllegalStateException(
                "cause " + cause.kind() + " has no " + description));
    }
}
