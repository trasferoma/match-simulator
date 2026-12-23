package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.Season;

public record SeasonEvolution(Season season, RosterEvolution userRosterEvolution, List<Transfer> userSales,
        AcademyIntakes academyIntakes, ClubSizeReview clubSizeReview) {

    private static final RosterEvolution NO_USER_ROSTER = null;
    private static final List<Transfer> NO_SALES = List.of();
    private static final AcademyIntakes NO_INTAKES = AcademyIntakes.none();
    private static final ClubSizeReview NO_CLUB_SIZE_REVIEW = ClubSizeReview.none();

    public SeasonEvolution {
        Objects.requireNonNull(season, "evolution season must not be null");
        Objects.requireNonNull(userSales, "evolution user sales must not be null");
        Objects.requireNonNull(academyIntakes, "evolution academy intakes must not be null");
        Objects.requireNonNull(clubSizeReview, "evolution club size review must not be null");
        userSales = List.copyOf(userSales);
    }

    public SeasonEvolution(Season season, RosterEvolution userRosterEvolution, List<Transfer> userSales,
            AcademyIntakes academyIntakes) {
        this(season, userRosterEvolution, userSales, academyIntakes, NO_CLUB_SIZE_REVIEW);
    }

    public SeasonEvolution(Season season, RosterEvolution userRosterEvolution, List<Transfer> userSales) {
        this(season, userRosterEvolution, userSales, NO_INTAKES);
    }

    public SeasonEvolution(Season season, RosterEvolution userRosterEvolution) {
        this(season, userRosterEvolution, NO_SALES);
    }

    public SeasonEvolution(Season season) {
        this(season, NO_USER_ROSTER);
    }

    public Optional<RosterEvolution> userRoster() {
        return Optional.ofNullable(userRosterEvolution);
    }
}
