package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.cup.UserCupMatch;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatchFinder;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.league.transition.SeasonReview;
import org.tasktelemetry.matchsimulator.league.transition.SeasonReviewer;
import org.tasktelemetry.matchsimulator.league.transition.TeamMovement;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonProgressPresenter {

    private final UserMessages messages;
    private final UserCupMatchFinder cupMatches;
    private final SeasonReviewer reviewer;

    public SeasonProgressPresenter(
            UserMessages leagueMessages, UserCupMatchFinder cupMatches, SeasonReviewer reviewer) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.cupMatches = Objects.requireNonNull(cupMatches, "cup match finder must not be null");
        this.reviewer = Objects.requireNonNull(reviewer, "season reviewer must not be null");
    }

    public static SeasonProgressPresenter standard(UserMessages leagueMessages) {
        UserCupMatchFinder cupMatches = UserCupMatchFinder.standard();
        SeasonReviewer reviewer = SeasonReviewer.standard();
        return new SeasonProgressPresenter(leagueMessages, cupMatches, reviewer);
    }

    public Optional<UserCupMatch> waitingCupMatchOf(Season season) {
        return cupMatches.waitingMatchOf(season);
    }

    public String cupRoundHeadingOf(UserCupMatch cupMatch) {
        String roundName = describeRound(cupMatch.survivorsAtStart());
        return messages.text(LeagueText.CUP_ROUND_HEADING, roundName);
    }

    public String cupMatchLineOf(UserCupMatch cupMatch, String userTeamName) {
        Fixture tie = cupMatch.tie();
        boolean userPlaysAtHome = tie.home().equals(userTeamName);
        if (userPlaysAtHome) {
            return messages.text(LeagueText.NEXT_CUP_MATCH_HOME, tie.away());
        }
        return messages.text(LeagueText.NEXT_CUP_MATCH_AWAY, tie.home());
    }

    public String cupStatusLineOf(Season season, String userTeamName) {
        Cup cup = season.cup();
        if (!cup.isScheduled()) {
            return messages.text(CupResultKind.NOT_IN_CUP);
        }
        OptionalInt turnOfDefeat = cup.eliminationTurnOf(userTeamName);
        if (turnOfDefeat.isPresent()) {
            int survivorsAtStart = cup.closedTurns().get(turnOfDefeat.getAsInt() - 1).survivorsAtStart();
            return describeElimination(survivorsAtStart);
        }
        if (cup.isComplete()) {
            return messages.text(CupResultKind.WINNER);
        }
        return messages.text(LeagueText.CUP_IN_PROGRESS);
    }

    public SeasonReview reviewOf(Season finished) {
        return reviewer.review(finished);
    }

    public String cupResultLineOf(SeasonReview review) {
        CupSummary cup = review.cup();
        return cupResultLineOf(cup);
    }

    public String cupResultLineOf(CupSummary cup) {
        CupResultKind kind = cup.kind();
        if (kind != CupResultKind.ELIMINATED) {
            return messages.text(kind);
        }
        return describeElimination(cup.survivorsAtStart());
    }

    public String userMovementLineOf(SeasonReview review) {
        String destination = describeDivision(review.destinationDivision());
        return messages.text(review.userMovement(), review.userTeamName(), destination);
    }

    public List<MovementLineView> movementLinesOf(SeasonReview review) {
        List<TeamMovement> movements = review.movements().movements();
        return movements.stream()
                .filter(movement -> movement.kind() != MovementKind.STAYED)
                .map(this::describeMovement)
                .toList();
    }

    private MovementLineView describeMovement(TeamMovement movement) {
        String destination = describeDivision(movement.toDivision());
        String text = messages.text(movement.kind(), movement.teamName(), destination);
        return new MovementLineView(movement.teamName(), text);
    }

    private String describeDivision(String division) {
        return messages.text(LeagueText.DIVISION_TITLE, division);
    }

    private String describeRound(int survivors) {
        CupRoundName roundName = CupRoundName.forSurvivors(survivors);
        return messages.text(roundName, survivors);
    }

    private String describeElimination(int survivorsAtStart) {
        CupRoundName roundName = CupRoundName.forSurvivors(survivorsAtStart);
        CupEliminationPlace place = roundName.eliminationPlace();
        String placeText = messages.text(place, survivorsAtStart);
        return messages.text(CupResultKind.ELIMINATED, placeText);
    }
}
