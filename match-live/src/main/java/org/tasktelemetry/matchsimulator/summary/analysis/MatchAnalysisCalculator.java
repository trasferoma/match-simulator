package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

public final class MatchAnalysisCalculator {

    private final MatchIndicatorsCalculator indicatorsCalculator;
    private final IndicatorGapsCalculator gapsCalculator;
    private final CauseSelector causeSelector;
    private final SideLineupReader lineupReader;

    public MatchAnalysisCalculator(AnalysisConfig config) {
        Objects.requireNonNull(config, "analysis config must not be null");
        this.indicatorsCalculator = new MatchIndicatorsCalculator(config);
        StyleAdvantages styleAdvantages = config.styleAdvantages();
        Map<Role, Integer> referenceMen = config.referenceMen();
        this.gapsCalculator = new IndicatorGapsCalculator(styleAdvantages, referenceMen);
        this.causeSelector = new CauseSelector(config);
        this.lineupReader = new SideLineupReader();
    }

    public static MatchAnalysisCalculator standard() {
        AnalysisConfig defaults = AnalysisConfig.defaults();
        return new MatchAnalysisCalculator(defaults);
    }

    public MatchAnalysis analyze(MatchSummary summary, List<MatchEvent> events, Team home, Team away) {
        MatchIndicators indicators = indicatorsCalculator.calculate(events, home, away);
        Score fieldScore = summary.fieldScore();
        SideAnalysis homeAnalysis = analyzeSide(MatchSide.HOME, fieldScore, indicators);
        SideAnalysis awayAnalysis = analyzeSide(MatchSide.AWAY, fieldScore, indicators);
        boolean decidedByShootout = isDecidedByShootout(summary);
        BaseFigures baseFigures = readBaseFigures(summary);
        SideLineup homeLineup = lineupReader.read(MatchSide.HOME, home, events);
        SideLineup awayLineup = lineupReader.read(MatchSide.AWAY, away, events);
        return new MatchAnalysis(fieldScore, decidedByShootout, homeAnalysis, awayAnalysis, baseFigures, homeLineup,
                awayLineup);
    }

    private SideAnalysis analyzeSide(MatchSide viewpoint, Score fieldScore, MatchIndicators indicators) {
        MatchVerdict verdict = verdictSeenBy(viewpoint, fieldScore);
        IndicatorGaps gaps = gapsCalculator.gapsSeenBy(indicators, viewpoint);
        List<MatchCause> causes = causeSelector.select(gaps, indicators, verdict);
        return new SideAnalysis(verdict, causes);
    }

    private MatchVerdict verdictSeenBy(MatchSide viewpoint, Score fieldScore) {
        int lead = fieldScore.leadOf(viewpoint);
        if (lead > 0) {
            return MatchVerdict.WIN;
        }
        if (lead < 0) {
            return MatchVerdict.LOSS;
        }
        return MatchVerdict.DRAW;
    }

    private boolean isDecidedByShootout(MatchSummary summary) {
        return summary.shootoutScore().isPresent();
    }

    private BaseFigures readBaseFigures(MatchSummary summary) {
        TeamStatistics homeStatistics = summary.home();
        TeamStatistics awayStatistics = summary.away();
        double homePossessionShare = summary.possessionShareOf(MatchSide.HOME);
        return new BaseFigures(homeStatistics.shots(), awayStatistics.shots(), homeStatistics.expectedGoals(),
                awayStatistics.expectedGoals(), homePossessionShare);
    }
}
