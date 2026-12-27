package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.league.records.RecordUnit;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class RecordValueFormatter {

    private static final int TENTHS_PER_UNIT = 10;
    private static final int ONE_CUP_ROUND = 1;

    private final UserMessages messages;
    private final MoneyFormatter moneyFormatter;
    private final HundredthsFormatter hundredthsFormatter = new HundredthsFormatter();

    public RecordValueFormatter(UserMessages leagueMessages) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public String format(RecordUnit unit, int value) {
        Objects.requireNonNull(unit, "record unit must not be null");
        return switch (unit) {
            case COUNT -> String.valueOf(value);
            case MATCH_TIME -> formatInstant(value);
            case POSSESSION_TENTHS_OF_PERCENT -> formatTenths(LeagueText.RECORD_POSSESSION_VALUE, value);
            case EXPECTED_GOALS_HUNDREDTHS -> hundredthsFormatter.format(value);
            case RATING_TENTHS -> formatTenths(LeagueText.RECORD_DECIMAL_VALUE, value);
            case MONEY_THOUSANDS -> moneyFormatter.formatPlayerAmount(value);
            case POSITION -> messages.text(LeagueText.LEADERS_POSITION, value);
            case CUP_ROUNDS -> formatCupRounds(value);
        };
    }

    private String formatInstant(int value) {
        MatchTime time = RecordUnit.instantOf(value);
        String minute = time.display();
        return messages.text(LeagueText.RECORD_INSTANT_VALUE, minute, time.second());
    }

    private String formatTenths(LeagueText template, int tenths) {
        int wholePart = tenths / TENTHS_PER_UNIT;
        int decimalPart = tenths % TENTHS_PER_UNIT;
        return messages.text(template, wholePart, decimalPart);
    }

    private String formatCupRounds(int rounds) {
        LeagueText template = rounds == ONE_CUP_ROUND
                ? LeagueText.RECORD_CUP_ROUNDS_ONE
                : LeagueText.RECORD_CUP_ROUNDS_MANY;
        return messages.text(template, rounds);
    }
}
