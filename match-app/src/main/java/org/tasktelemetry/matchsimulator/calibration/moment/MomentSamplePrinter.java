package org.tasktelemetry.matchsimulator.calibration.moment;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReader;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReading;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.ReadingScope;
import org.tasktelemetry.matchsimulator.summary.report.MomentReadingPresenter;
import org.tasktelemetry.matchsimulator.summary.report.MomentReadingView;

final class MomentSamplePrinter {

    private static final String SEPARATOR = "=".repeat(78);
    private static final List<Integer> SECOND_HALF_PAUSE_MINUTES = List.of(60, 75);
    private static final String HEADER_FORMAT = "Partite da guardare: %d, seme base %d, %d stagioni, finestra di "
            + "%d minuti";
    private static final String SAMPLE_TITLE_FORMAT = "Partita %d di %d, scelta per: %s";
    private static final String IDENTITY_FORMAT = "%s - %s, seme della partita %d. Lettura dal punto di vista di "
            + "%s (%s).";
    private static final String SIGNAL_FORMAT = "  al minuto %d si accende «%s»";
    private static final String NO_SIGNAL = "  nessun segnale sul bottone";
    private static final String HALF_TIME_TITLE = "Alla panchina dell'intervallo:";
    private static final String PAUSE_TITLE_FORMAT = "Alla panchina aperta intorno al minuto %d:";
    private static final String SIGNALS_TITLE = "Segnali sul bottone:";
    private static final String SIDE_HOME = "casa";
    private static final String SIDE_AWAY = "ospite";
    private static final String INDENT = "  ";
    private static final String LEVER_INDENT = "    ";

    private final MomentBenchConfig config;
    private final AnalysisConfig analysis;
    private final MomentReadingConfig reading;
    private final SignalReplayer replayer;
    private final MomentReadingPresenter presenter;

    MomentSamplePrinter(MomentBenchConfig config, AnalysisConfig analysis, SignalReplayer replayer,
            MomentReadingPresenter presenter) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.analysis = Objects.requireNonNull(analysis, "analysis config must not be null");
        this.replayer = Objects.requireNonNull(replayer, "replayer must not be null");
        this.presenter = Objects.requireNonNull(presenter, "presenter must not be null");
        this.reading = config.readingConfig();
    }

    String render(List<MomentSample> samples) {
        Objects.requireNonNull(samples, "samples must not be null");
        StringBuilder text = new StringBuilder();
        appendHeader(text, samples);
        for (int index = 0; index < samples.size(); index++) {
            MomentSample sample = samples.get(index);
            int number = index + 1;
            int total = samples.size();
            appendSample(text, number, total, sample);
        }
        return text.toString();
    }

    private void appendHeader(StringBuilder text, List<MomentSample> samples) {
        int total = samples.size();
        long baseSeed = config.baseSeed();
        int seasons = config.seasons();
        int window = config.recentWindowMinutes();
        String header = String.format(Locale.ITALIAN, HEADER_FORMAT, total, baseSeed, seasons, window);
        appendLine(text, header);
    }

    private void appendSample(StringBuilder text, int number, int total, MomentSample sample) {
        PlayedMatchEvents match = sample.match();
        MatchSide viewpoint = sample.viewpoint();
        appendLine(text, "");
        appendLine(text, SEPARATOR);
        String title = String.format(Locale.ITALIAN, SAMPLE_TITLE_FORMAT, number, total, sample.reason());
        appendLine(text, title);
        String identity = describeIdentity(match, viewpoint);
        appendLine(text, identity);
        appendSignals(text, match, viewpoint);
        MomentReader reader = new MomentReader(match.home(), match.away(), analysis, reading);
        appendHalfTime(text, reader, match, viewpoint);
        for (int minute : SECOND_HALF_PAUSE_MINUTES) {
            appendSecondHalfPause(text, reader, match, viewpoint, minute);
        }
    }

    private String describeIdentity(PlayedMatchEvents match, MatchSide viewpoint) {
        boolean isHomeViewpoint = viewpoint == MatchSide.HOME;
        String viewpointName = match.names().nameOf(viewpoint);
        String viewpointSide = isHomeViewpoint ? SIDE_HOME : SIDE_AWAY;
        return String.format(Locale.ITALIAN, IDENTITY_FORMAT, match.names().home(), match.names().away(),
                match.seed(), viewpointName, viewpointSide);
    }

    private void appendSignals(StringBuilder text, PlayedMatchEvents match, MatchSide viewpoint) {
        List<BenchSignal> signals = replayer.replaySeenBy(match, viewpoint);
        appendLine(text, SIGNALS_TITLE);
        if (signals.isEmpty()) {
            appendLine(text, NO_SIGNAL);
        }
        for (BenchSignal signal : signals) {
            String label = presenter.labelOf(signal);
            String line = String.format(Locale.ITALIAN, SIGNAL_FORMAT, signal.raisedAtMinute(), label);
            appendLine(text, line);
        }
    }

    private void appendHalfTime(StringBuilder text, MomentReader reader, PlayedMatchEvents match,
            MatchSide viewpoint) {
        List<MatchEvent> events = match.events();
        MomentReading halfTime = reader.read(events, viewpoint, ReadingScope.FIRST_HALF);
        appendLine(text, HALF_TIME_TITLE);
        appendView(text, halfTime);
    }

    private void appendSecondHalfPause(StringBuilder text, MomentReader reader, PlayedMatchEvents match,
            MatchSide viewpoint, int minute) {
        List<MatchEvent> eventsUntilPause = match.eventsPlayedUntilMinute(minute);
        MomentReading recent = reader.read(eventsUntilPause, viewpoint, ReadingScope.RECENT);
        String title = String.format(Locale.ITALIAN, PAUSE_TITLE_FORMAT, minute);
        appendLine(text, title);
        appendView(text, recent);
    }

    private void appendView(StringBuilder text, MomentReading momentReading) {
        MomentReadingView view = presenter.readingOf(momentReading);
        appendIndented(text, INDENT, view.title());
        for (MomentReadingView.Line line : view.lines()) {
            appendIndented(text, INDENT, line.text());
            appendIfPresent(text, LEVER_INDENT, line.adviceText());
        }
        appendIfPresent(text, INDENT, view.emptyText());
        appendIfPresent(text, INDENT, view.baseLine());
    }

    private void appendIfPresent(StringBuilder text, String indent, String line) {
        if (!line.isEmpty()) {
            appendIndented(text, indent, line);
        }
    }

    private void appendIndented(StringBuilder text, String indent, String line) {
        text.append(indent).append(line).append('\n');
    }

    private void appendLine(StringBuilder text, String line) {
        text.append(line).append('\n');
    }
}
