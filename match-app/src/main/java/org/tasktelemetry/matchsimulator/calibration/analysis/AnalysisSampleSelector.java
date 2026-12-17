package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchVerdict;

final class AnalysisSampleSelector {

    private final int sampleCount;

    AnalysisSampleSelector(AnalysisBenchConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        this.sampleCount = config.sampleCount();
    }

    List<AnalysisSample> select(List<AnalysedMatch> matches) {
        List<SampleCandidate> candidates = candidatesOf(matches);
        List<AnalysisSample> chosen = new ArrayList<>();
        for (SampleCategory category : categories()) {
            if (chosen.size() < sampleCount) {
                chooseFor(category, candidates, chosen);
            }
        }
        return chosen;
    }

    private List<SampleCandidate> candidatesOf(List<AnalysedMatch> matches) {
        List<SampleCandidate> candidates = new ArrayList<>();
        for (AnalysedMatch match : matches) {
            SampleCandidate homeView = new SampleCandidate(match, MatchSide.HOME);
            SampleCandidate awayView = new SampleCandidate(match, MatchSide.AWAY);
            candidates.add(homeView);
            candidates.add(awayView);
        }
        return candidates;
    }

    private void chooseFor(SampleCategory category, List<SampleCandidate> candidates, List<AnalysisSample> chosen) {
        Comparator<SampleCandidate> byRank = Comparator.comparingInt(category.rank());
        Optional<SampleCandidate> best = candidates.stream()
                .filter(category.accepts())
                .filter(candidate -> !isAlreadyChosen(candidate, chosen))
                .max(byRank);
        best.ifPresent(candidate -> addSample(category, candidate, chosen));
    }

    private void addSample(SampleCategory category, SampleCandidate candidate, List<AnalysisSample> chosen) {
        AnalysisSample sample = new AnalysisSample(category.reason(), candidate);
        chosen.add(sample);
    }

    private boolean isAlreadyChosen(SampleCandidate candidate, List<AnalysisSample> chosen) {
        return chosen.stream()
                .anyMatch(sample -> sample.candidate().equals(candidate));
    }

    private List<SampleCategory> categories() {
        List<SampleCategory> categories = new ArrayList<>();
        addCauseCategory(categories, "fortuna: xG e risultato in divergenza", CauseKind.LUCK);
        addCauseCategory(categories, "espulsione", CauseKind.DISMISSAL);
        addCauseCategory(categories, "infortunio", CauseKind.INJURY);
        addCauseCategory(categories, "contropiedi", CauseKind.COUNTER_ATTACKS);
        addCauseCategory(categories, "palle inattive", CauseKind.SET_PIECES);
        addCauseCategory(categories, "colpi di testa su azione", CauseKind.HEADERS_FROM_PLAY);
        addCauseCategory(categories, "dominio in un reparto: uomini", CauseKind.SECTOR_NUMBERS);
        addCauseCategory(categories, "dominio in un reparto: qualità", CauseKind.SECTOR_QUALITY);
        addCauseCategory(categories, "stile dell'avversario", CauseKind.OPPONENT_STYLE);
        addCauseCategory(categories, "cambio di stile", CauseKind.STYLE_CHANGE);
        addVerdictCategory(categories, "partita vinta con più cause", MatchVerdict.WIN);
        addVerdictCategory(categories, "partita persa con più cause", MatchVerdict.LOSS);
        addVerdictCategory(categories, "partita pareggiata con più cause", MatchVerdict.DRAW);
        addNoCausesCategory(categories);
        addVerdictWithCauseCategory(categories, "vinta con la fortuna", MatchVerdict.WIN, CauseKind.LUCK);
        addVerdictWithCauseCategory(categories, "persa con la sfortuna", MatchVerdict.LOSS, CauseKind.LUCK);
        return categories;
    }

    private void addCauseCategory(List<SampleCategory> categories, String reason, CauseKind kind) {
        SampleCategory category = new SampleCategory(reason, candidate -> candidate.hasCause(kind),
                candidate -> candidate.strongestSeverityOf(kind));
        categories.add(category);
    }

    private void addVerdictCategory(List<SampleCategory> categories, String reason, MatchVerdict verdict) {
        SampleCategory category = new SampleCategory(reason, candidate -> candidate.verdict() == verdict,
                candidate -> candidate.causes().size());
        categories.add(category);
    }

    private void addVerdictWithCauseCategory(List<SampleCategory> categories, String reason, MatchVerdict verdict,
            CauseKind kind) {
        SampleCategory category = new SampleCategory(reason,
                candidate -> candidate.verdict() == verdict && candidate.hasCause(kind),
                candidate -> candidate.strongestSeverityOf(kind));
        categories.add(category);
    }

    private void addNoCausesCategory(List<SampleCategory> categories) {
        SampleCategory category = new SampleCategory("nessuna causa", candidate -> candidate.causes().isEmpty(),
                candidate -> 0);
        categories.add(category);
    }
}
