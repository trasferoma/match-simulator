package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class MoneyFormatter {

    private static final int THOUSANDS_PER_MILLION = 1_000;
    private static final int THOUSANDS_PER_TENTH_OF_MILLION = 100;
    private static final int HALF_TENTH_OF_MILLION = 50;
    private static final int TENTHS_PER_MILLION = 10;
    private static final String DECIMAL_SEPARATOR = ",";

    private final UserMessages messages;

    public MoneyFormatter(UserMessages leagueMessages) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
    }

    public String format(int thousands) {
        int magnitude = Math.abs(thousands);
        String magnitudeText = formatMagnitude(magnitude);
        if (thousands < 0) {
            return messages.text(LeagueText.MONEY_MINUS, magnitudeText);
        }
        return magnitudeText;
    }

    private String formatMagnitude(int thousands) {
        if (thousands < THOUSANDS_PER_MILLION) {
            return messages.text(LeagueText.MONEY_THOUSANDS, thousands);
        }
        return formatMillions(thousands);
    }

    private String formatMillions(int thousands) {
        int tenthsOfMillion = (thousands + HALF_TENTH_OF_MILLION) / THOUSANDS_PER_TENTH_OF_MILLION;
        int wholeMillions = tenthsOfMillion / TENTHS_PER_MILLION;
        int decimalTenth = tenthsOfMillion % TENTHS_PER_MILLION;
        String millionsText = wholeMillions + DECIMAL_SEPARATOR + decimalTenth;
        return messages.text(LeagueText.MONEY_MILLIONS, millionsText);
    }
}
