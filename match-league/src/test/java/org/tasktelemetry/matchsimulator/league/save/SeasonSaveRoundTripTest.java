package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SeasonSaveRoundTripTest {

    private static final long SEED = 20261207L;
    private static final int ROUNDS_AT_HALF_SEASON = 3;

    private final SeasonWriter writer = new SeasonWriter();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void anEmptySeasonIsReadBackWithTheSameLeagueAndNoResult() {
        League league = generatedLeagueWithUserTeam();
        Season season = new Season(league);

        Season resumed = roundTrip(season);

        assertThat(resumed.league()).isEqualTo(league);
        assertThat(resumed.closedRoundCount()).isZero();
        assertThat(resumed.closedResults()).isEmpty();
    }

    @Test
    void aSeasonInTheMiddleIsReadBackWithTheSameClosedResults() {
        League league = generatedLeagueWithUserTeam();
        Season season = seasonWithClosedRounds(league, ROUNDS_AT_HALF_SEASON);

        Season resumed = roundTrip(season);

        assertThat(resumed.league()).isEqualTo(league);
        assertThat(resumed.closedRoundCount()).isEqualTo(ROUNDS_AT_HALF_SEASON);
        assertThat(resumed.closedResults()).isEqualTo(season.closedResults());
        assertThat(resumed.nextRound()).isEqualTo(season.nextRound());
    }

    @Test
    void aSeasonThatIsOverIsReadBackOver() {
        League league = generatedLeagueWithUserTeam();
        int roundCount = league.groups().get(0).calendar().roundCount();
        Season season = seasonWithClosedRounds(league, roundCount);

        Season resumed = roundTrip(season);

        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.closedResults()).isEqualTo(season.closedResults());
    }

    @Test
    void aSeasonWithoutAUserTeamIsReadBackWithoutOne() {
        League league = LeagueFactory.standard().generated(SEED);
        Season season = seasonWithClosedRounds(league, 1);

        Season resumed = roundTrip(season);

        assertThat(resumed.league().userTeam()).isEmpty();
        assertThat(resumed.league()).isEqualTo(league);
    }

    @Test
    void theUserTeamIsReadBack() {
        League league = generatedLeagueWithUserTeam();
        Season season = new Season(league);

        Season resumed = roundTrip(season);

        assertThat(resumed.league().userTeam()).isEqualTo(league.userTeam());
        assertThat(resumed.userFixtureOfNextRound()).isEqualTo(season.userFixtureOfNextRound());
    }

    @Test
    void theSavedFileHasTheFormatVersionAndKeepsTierAndGroupOutOfTheSquadObject() throws IOException {
        Season season = new Season(generatedLeagueWithUserTeam());

        JsonNode saved = JsonMapper.builder().build().readTree(save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        JsonNode firstTeam = saved.get("groups").get(0).get("teams").get(0);
        assertThat(firstTeam.has("tier")).isTrue();
        JsonNode squad = firstTeam.get("squad");
        assertThat(squad.size()).isEqualTo(3);
        assertThat(squad.has("name") && squad.has("coach") && squad.has("players")).isTrue();
    }

    @Test
    void writingAndReadingLeaveTheStreamsOpen() throws IOException {
        Season season = new Season(generatedLeagueWithUserTeam());
        ClosingSpyOutput output = new ClosingSpyOutput();

        writer.write(season, output);
        ClosingSpyInput input = new ClosingSpyInput(output.toByteArray());
        reader.read(input);

        assertThat(output.closed).isFalse();
        assertThat(input.closed).isFalse();
    }

    static League generatedLeagueWithUserTeam() {
        League league = LeagueFactory.standard().generated(SEED);
        String userTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(userTeam);
    }

    static Season seasonWithClosedRounds(League league, int roundCount) {
        Season season = new Season(league);
        for (int round = 1; round <= roundCount; round++) {
            List<MatchResult> results = fabricatedResultsOf(league, round);
            season.closeRound(results);
        }
        return season;
    }

    static byte[] save(Season season) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new SeasonWriter().write(season, output);
        return output.toByteArray();
    }

    private Season roundTrip(Season season) {
        byte[] saved = save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private static List<MatchResult> fabricatedResultsOf(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            List<Fixture> fixtures = group.calendar().fixturesOf(round);
            for (int index = 0; index < fixtures.size(); index++) {
                Fixture fixture = fixtures.get(index);
                int homeGoals = (round + index) % 4;
                int awayGoals = (round * 3 + index) % 3;
                results.add(new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals));
            }
        }
        return results;
    }

    private static final class ClosingSpyOutput extends ByteArrayOutputStream {

        private boolean closed;

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static final class ClosingSpyInput extends ByteArrayInputStream {

        private boolean closed;

        private ClosingSpyInput(byte[] content) {
            super(content);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
