package org.tasktelemetry.matchsimulator.calibration.league;

import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketSizeProfile;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotProfile;

public enum FreeAgentQualityBranch {
    BEFORE("prima: mercato iniziale 40, lotto di inizio stagione 15, nessun lotto, uscite 45") {
        @Override
        public MarketProfile profile() {
            return profileOfToday();
        }
    },
    AFTER("dopo: valori di partenza dei lotti") {
        @Override
        public MarketProfile profile() {
            return MarketProfile.defaults();
        }
    };

    private static final int TODAY_OPENING_PER_SERIES = 40;
    private static final int TODAY_SEASON_START_PER_SERIES = 15;
    private static final int TODAY_EXITS_PER_SEASON = 45;
    private static final int TODAY_ROUNDS_BETWEEN_LOTS = 6;
    private static final int NO_LOT_PLAYERS = 0;

    private final String label;

    FreeAgentQualityBranch(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public abstract MarketProfile profile();

    private static MarketProfile profileOfToday() {
        MarketProfile defaults = MarketProfile.defaults();
        MarketSizeProfile size = defaults.size();
        MarketSizeProfile todaySize = new MarketSizeProfile(TODAY_OPENING_PER_SERIES,
                TODAY_SEASON_START_PER_SERIES, size.talentPercent(), size.talentMinimumGrowth(),
                TODAY_EXITS_PER_SEASON, size.unsoldSeasonsBeforeExit(), size.minimumAge(), size.maximumAge());
        MarketLotProfile noLots = new MarketLotProfile(TODAY_ROUNDS_BETWEEN_LOTS, NO_LOT_PLAYERS);
        return new MarketProfile(defaults.price(), todaySize, defaults.computer(), defaults.roster(), noLots);
    }
}
