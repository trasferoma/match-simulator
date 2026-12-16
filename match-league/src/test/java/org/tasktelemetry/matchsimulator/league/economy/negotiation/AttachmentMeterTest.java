package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class AttachmentMeterTest {

    private static final String USER_TEAM = "Reds";
    private static final StarScale SCALE = new StarScale(20, 80);
    private static final int CLOSED_ROUNDS = 10;
    private static final int MINUTES_PER_ROUND = 90;
    private static final int NEUTRAL_GROWTH = 50;

    private static final PlayerId ROSSI = PlayerId.of(2);
    private static final PlayerId VERDI = PlayerId.of(3);
    private static final PlayerId NERI = PlayerId.of(1);

    private static final Map<String, PlayerId> IDS_BY_NAME = Map.of("Rossi", ROSSI, "Verdi", VERDI, "Neri", NERI);

    private final AttachmentMeter meter = AttachmentMeter.of(NegotiationProfile.defaults().attachment(),
            PlayerValuer.of(EconomyProfile.defaults().value(), SCALE));

    @Test
    void aPlayerWhoPlayedEveryMinuteOfEveryRoundHasFullPlayedPercent() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, CLOSED_ROUNDS * MINUTES_PER_ROUND);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI));

        assertThat(playedPercentOf(book, ROSSI)).isEqualTo(100);
    }

    @Test
    void thePlayedPercentIsTheShareOfTheMinutesOfTheClosedRounds() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, 360);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI));

        assertThat(playedPercentOf(book, ROSSI)).isEqualTo(40);
    }

    @Test
    void withTheSameMinutesAnInjuredPlayerHasAHigherPlayedPercent() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, 360);
        MissedRoundsLedger twoRoundsMissed = missedOf(ROSSI, 2);

        AttachmentBook healthy = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI));
        AttachmentBook injured = measure(ratings, twoRoundsMissed, roster, expiring(ROSSI));

        assertThat(playedPercentOf(healthy, ROSSI)).isEqualTo(40);
        assertThat(playedPercentOf(injured, ROSSI)).isEqualTo(50);
    }

    @Test
    void thePlayedPercentIsLimitedTo100() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, CLOSED_ROUNDS * MINUTES_PER_ROUND * 3);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI));

        assertThat(playedPercentOf(book, ROSSI)).isEqualTo(100);
    }

    @Test
    void thePlayedPercentIsRoundedWithTheHalfGoingUp() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, 9);

        AttachmentBook book = meter.measure(ratings, MissedRoundsLedger.EMPTY, 4, teamOf(roster),
                expiring(ROSSI));

        assertThat(playedPercentOf(book, ROSSI)).isEqualTo(3);
    }

    @Test
    void aPlayerWithNoMinutesHasNoEntry() {
        List<Player> roster = List.of(playerOf("Rossi", 50), playerOf("Verdi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, 450);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI, VERDI));

        assertThat(book.entries().keySet()).containsExactly(ROSSI);
    }

    @Test
    void aNewPlayerWithoutAnyRatingHasNoEntry() {
        List<Player> roster = List.of(playerOf("Rossi", 50));

        AttachmentBook book = measure(RatingLedger.EMPTY, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI));

        assertThat(book.entries()).isEmpty();
    }

    @Test
    void withNoAvailableRoundsThereIsNoEntry() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(ROSSI, 450);
        MissedRoundsLedger allRoundsMissed = missedOf(ROSSI, CLOSED_ROUNDS);

        AttachmentBook allMissed = measure(ratings, allRoundsMissed, roster, expiring(ROSSI));
        AttachmentBook noRoundsClosed = meter.measure(ratings, MissedRoundsLedger.EMPTY, 0, teamOf(roster),
                expiring(ROSSI));

        assertThat(allMissed.entries()).isEmpty();
        assertThat(noRoundsClosed.entries()).isEmpty();
    }

    @Test
    void onlyThePlayersWithAnExpiringContractHaveAnEntry() {
        List<Player> roster = List.of(playerOf("Rossi", 50), playerOf("Verdi", 50), playerOf("Neri", 50));
        RatingLedger ratings = ratingsOf(ROSSI, 450, VERDI, 450, NERI, 450);
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        contracts.put(ROSSI, new PlayerContract(500, 1));
        contracts.put(VERDI, new PlayerContract(500, 2));
        ContractBook nextContracts = ContractBook.of(contracts);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, nextContracts);

        assertThat(book.entries().keySet()).containsExactly(ROSSI);
    }

    @Test
    void onlyThePlayersOfTheUserTeamHaveAnEntry() {
        PlayerId bluesRossi = PlayerId.of(50);
        List<Player> roster = List.of(playerOf("Rossi", 50));
        RatingLedger ratings = ratingsOf(bluesRossi, 450);
        ContractBook nextContracts = expiring(bluesRossi, ROSSI);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, nextContracts);

        assertThat(book.entries()).isEmpty();
    }

    @Test
    void theLevelGapIsTheLevelOfThePlayerMinusTheMeanOfTheNewRoster() {
        List<Player> roster = List.of(playerOf("Rossi", 50), playerOf("Verdi", 38), playerOf("Neri", 62));
        RatingLedger ratings = ratingsOf(ROSSI, 450, VERDI, 450, NERI, 450);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI, VERDI, NERI));

        assertThat(levelGapOf(book, ROSSI)).isZero();
        assertThat(levelGapOf(book, VERDI)).isEqualTo(-20);
        assertThat(levelGapOf(book, NERI)).isEqualTo(20);
    }

    @Test
    void theMeanOfTheRosterIncludesThePlayersWithoutAnEntry() {
        List<Player> roster = List.of(playerOf("Rossi", 62), playerOf("Verdi", 38));
        RatingLedger ratings = ratingsOf(ROSSI, 450);

        AttachmentBook book = measure(ratings, MissedRoundsLedger.EMPTY, roster, expiring(ROSSI));

        assertThat(levelGapOf(book, ROSSI)).isEqualTo(20);
    }

    @Test
    void theSameInputGivesTheSameMeasure() {
        List<Player> roster = List.of(playerOf("Rossi", 50), playerOf("Verdi", 38));
        RatingLedger ratings = ratingsOf(ROSSI, 333, VERDI, 777);
        ContractBook contracts = expiring(ROSSI, VERDI);

        AttachmentBook first = measure(ratings, MissedRoundsLedger.EMPTY, roster, contracts);
        AttachmentBook second = measure(ratings, MissedRoundsLedger.EMPTY, roster, contracts);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void theNullInputsAreRefused() {
        List<Player> roster = List.of(playerOf("Rossi", 50));
        ContractBook contracts = expiring(ROSSI);
        AttachmentProfile profile = NegotiationProfile.defaults().attachment();
        PlayerValuer valuer = PlayerValuer.of(EconomyProfile.defaults().value(), SCALE);

        assertThatNullPointerException().isThrownBy(() -> AttachmentMeter.of(null, valuer));
        assertThatNullPointerException().isThrownBy(() -> AttachmentMeter.of(profile, null));
        LeagueTeam team = teamOf(roster);
        assertThatNullPointerException().isThrownBy(() -> meter.measure(null, MissedRoundsLedger.EMPTY,
                CLOSED_ROUNDS, team, contracts));
        assertThatNullPointerException().isThrownBy(() -> meter.measure(RatingLedger.EMPTY, null, CLOSED_ROUNDS,
                team, contracts));
        assertThatNullPointerException().isThrownBy(() -> meter.measure(RatingLedger.EMPTY,
                MissedRoundsLedger.EMPTY, CLOSED_ROUNDS, null, contracts));
        assertThatNullPointerException().isThrownBy(() -> meter.measure(RatingLedger.EMPTY,
                MissedRoundsLedger.EMPTY, CLOSED_ROUNDS, team, null));
    }

    private AttachmentBook measure(RatingLedger ratings, MissedRoundsLedger missed, List<Player> roster,
            ContractBook nextContracts) {
        return meter.measure(ratings, missed, CLOSED_ROUNDS, teamOf(roster), nextContracts);
    }

    private static int playedPercentOf(AttachmentBook book, PlayerId key) {
        return book.attachmentOf(key).orElseThrow().playedPercent();
    }

    private static int levelGapOf(AttachmentBook book, PlayerId key) {
        return book.attachmentOf(key).orElseThrow().levelGapPercent();
    }

    private static ContractBook expiring(PlayerId... keys) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        for (PlayerId key : keys) {
            contracts.put(key, new PlayerContract(500, 1));
        }
        return ContractBook.of(contracts);
    }

    private static RatingLedger ratingsOf(Object... keysAndMinutes) {
        Map<PlayerId, SeasonPerformance> entries = new LinkedHashMap<>();
        for (int index = 0; index < keysAndMinutes.length; index += 2) {
            PlayerId key = (PlayerId) keysAndMinutes[index];
            int minutes = (Integer) keysAndMinutes[index + 1];
            long ratingMinutes = (long) PlayerRating.MIN_RATING_TENTHS * minutes;
            entries.put(key, new SeasonPerformance(1, minutes, ratingMinutes));
        }
        return RatingLedger.of(entries);
    }

    private static MissedRoundsLedger missedOf(PlayerId key, int rounds) {
        Map<PlayerId, Integer> entries = new LinkedHashMap<>();
        entries.put(key, rounds);
        return MissedRoundsLedger.of(entries);
    }

    private static LeagueTeam teamOf(List<Player> roster) {
        CoachProfile coach = new CoachProfile(USER_TEAM + " coach", new CoachAttributes(50));
        Squad squad = new Squad(USER_TEAM, coach, roster);
        List<PlayerId> ids = roster.stream()
                .map(player -> IDS_BY_NAME.get(player.name()))
                .toList();
        return new LeagueTeam(squad, TeamTier.MEDIUM, ids);
    }

    private static Player playerOf(String name, int level) {
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        DevelopmentTraits traits = new DevelopmentTraits(NEUTRAL_GROWTH, NEUTRAL_GROWTH);
        return new Player(name, Role.GOALKEEPER, 26, attributes, traits);
    }
}
