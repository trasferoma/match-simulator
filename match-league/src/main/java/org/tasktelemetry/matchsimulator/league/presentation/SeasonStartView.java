package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record SeasonStartView(
        String title,
        String academyTitle,
        String academySummary,
        List<AcademyLine> academyLines,
        Optional<MoneyBlock> money,
        String expectationsTitle,
        String objectiveLine,
        String objectiveStatusLine,
        String cupObjectiveLine) {

    public SeasonStartView {
        Objects.requireNonNull(title, "season start view title must not be null");
        Objects.requireNonNull(academyTitle, "season start view academy title must not be null");
        Objects.requireNonNull(academySummary, "season start view academy summary must not be null");
        Objects.requireNonNull(academyLines, "season start view academy lines must not be null");
        Objects.requireNonNull(money, "season start view money must not be null");
        Objects.requireNonNull(expectationsTitle, "season start view expectations title must not be null");
        Objects.requireNonNull(objectiveLine, "season start view objective line must not be null");
        Objects.requireNonNull(objectiveStatusLine, "season start view objective status line must not be null");
        Objects.requireNonNull(cupObjectiveLine, "season start view cup objective line must not be null");
        academyLines = List.copyOf(academyLines);
    }

    public record AcademyLine(SeasonEvolutionView.ArrivedLine player, String contractText) {

        public AcademyLine {
            Objects.requireNonNull(player, "academy line player must not be null");
            Objects.requireNonNull(contractText, "academy line contract text must not be null");
        }
    }

    public record MoneyBlock(
            String title,
            String previousBalanceLine,
            List<MoneyLine> lines,
            String startingBalanceLine,
            String clubSizeLine) {

        private static final String NO_CLUB_SIZE_LINE = "";

        public MoneyBlock {
            Objects.requireNonNull(title, "money block title must not be null");
            Objects.requireNonNull(previousBalanceLine, "money block previous balance line must not be null");
            Objects.requireNonNull(lines, "money block lines must not be null");
            Objects.requireNonNull(startingBalanceLine, "money block starting balance line must not be null");
            Objects.requireNonNull(clubSizeLine, "money block club size line must not be null");
            lines = List.copyOf(lines);
        }

        public MoneyBlock(String title, String previousBalanceLine, List<MoneyLine> lines,
                String startingBalanceLine) {
            this(title, previousBalanceLine, lines, startingBalanceLine, NO_CLUB_SIZE_LINE);
        }

        public boolean hasClubSizeLine() {
            return !clubSizeLine.isEmpty();
        }
    }

    public record MoneyLine(String label, String amount, String balanceAfter, boolean highlighted) {

        public MoneyLine {
            Objects.requireNonNull(label, "money line label must not be null");
            Objects.requireNonNull(amount, "money line amount must not be null");
            Objects.requireNonNull(balanceAfter, "money line balance after must not be null");
        }
    }
}
