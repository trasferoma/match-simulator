package org.tasktelemetry.matchsimulator.calibration.agents;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

record EngineComparisonReport(List<Section> sections) {

    private static final String SECTION_HEAD = "%n== %s ==%n";
    private static final String ROW_LINE = "[%s] %s%n      soglia: %s | valore: %s | esito: %s%n";
    private static final String NO_THRESHOLD = "-";
    private static final Locale NUMBERS = Locale.ITALY;
    private static final double PERCENT = 100.0;

    enum Outcome {
        PASS("ok"),
        FAIL("FUORI"),
        INFO("orientamento"),
        NOT_MEASURABLE("non misurabile");

        private final String label;

        Outcome(String label) {
            this.label = label;
        }

        static Outcome of(boolean passed) {
            return passed ? PASS : FAIL;
        }
    }

    record Row(String criterion, String measure, String threshold, String value, Outcome outcome) {

        Row {
            Objects.requireNonNull(criterion, "criterion must not be null");
            Objects.requireNonNull(measure, "measure must not be null");
            Objects.requireNonNull(threshold, "threshold must not be null");
            Objects.requireNonNull(value, "value must not be null");
            Objects.requireNonNull(outcome, "outcome must not be null");
        }

        static Row info(String criterion, String measure, String value) {
            return new Row(criterion, measure, NO_THRESHOLD, value, Outcome.INFO);
        }

        private String render() {
            return String.format(NUMBERS, ROW_LINE, criterion, measure, threshold, value, outcome.label);
        }
    }

    record Section(String title, List<Row> rows) {

        Section {
            Objects.requireNonNull(title, "section title must not be null");
            rows = List.copyOf(rows);
        }

        String render() {
            String head = String.format(NUMBERS, SECTION_HEAD, title);
            String body = rows.stream()
                    .map(Row::render)
                    .collect(Collectors.joining());
            return head + body;
        }
    }

    EngineComparisonReport {
        sections = List.copyOf(sections);
    }

    String render() {
        return sections.stream()
                .map(Section::render)
                .collect(Collectors.joining());
    }

    static String number(double value, int decimals) {
        String format = "%." + decimals + "f";
        return String.format(NUMBERS, format, value);
    }

    static String signed(double value) {
        return String.format(NUMBERS, "%+.3f", value);
    }

    static String percent(double share) {
        String value = number(share * PERCENT, 1);
        return value + "%";
    }
}
