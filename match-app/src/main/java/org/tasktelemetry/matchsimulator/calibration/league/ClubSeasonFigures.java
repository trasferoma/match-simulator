package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Objects;

public record ClubSeasonFigures(long seed, int seasonNumber, String teamName, ClubGroup group,
        int openingBalanceThousands, int closingBalanceThousands, int seriesIncomeThousands,
        int payrollThousands, int contractCount, int expiringCount, ClubTurnover turnover) {

    public ClubSeasonFigures {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(turnover, "turnover must not be null");
    }

    public int gateIncomeThousands() {
        return closingBalanceThousands - openingBalanceThousands;
    }

    public int incomeThousands() {
        return seriesIncomeThousands + gateIncomeThousands();
    }

    public int netResultThousands() {
        return incomeThousands() - payrollThousands;
    }

    public boolean closesInRed() {
        return closingBalanceThousands < 0;
    }

    public int renewedCount() {
        return expiringCount - turnover.expiredLeavers();
    }
}
