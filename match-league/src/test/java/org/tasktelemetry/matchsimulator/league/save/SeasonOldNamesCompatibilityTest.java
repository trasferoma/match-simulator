package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SeasonOldNamesCompatibilityTest {

    private static final long SEED = 20261207L;
    private static final long CALENDAR_SEED = 5L;
    private static final int CLOSED_ROUNDS = 2;
    private static final List<String> OLD_TEAM_NAMES = List.of(
            "Atletico Valdoria", "Valdoria United", "Real Valdoria", "Racing Brenvalle", "Real Brenvalle",
            "Sporting Rivoli");

    private final SeasonReader reader = new SeasonReader();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void aLeagueWithNamesOfTheOldFormatIsSavedAndReadBackEqual() {
        League league = leagueWithOldNames();
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(league, CLOSED_ROUNDS);

        Season resumed = reader.read(new ByteArrayInputStream(SeasonSaveRoundTripTest.save(season)));

        assertThat(resumed.league()).isEqualTo(league);
        assertThat(resumed.closedResults()).isEqualTo(season.closedResults());
        assertThat(resumed.league().groups().get(0).teamNames()).containsExactlyElementsOf(OLD_TEAM_NAMES);
    }

    @Test
    void aSaveWithOldNamesReadAndWrittenAgainIsTheSameFile() {
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(leagueWithOldNames(), CLOSED_ROUNDS);
        byte[] saved = SeasonSaveRoundTripTest.save(season);

        Season resumed = reader.read(new ByteArrayInputStream(saved));
        byte[] rewritten = SeasonSaveRoundTripTest.save(resumed);

        assertThat(json.readTree(rewritten)).isEqualTo(json.readTree(saved));
    }

    @Test
    void theFormatVersionIsTheCurrentOne() {
        Season season = new Season(leagueWithOldNames());

        JsonNode root = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(root.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
    }

    private League leagueWithOldNames() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 68);
        TierBand weak = new TierBand(TeamTier.WEAK, 1, 55, 59);
        DivisionProfile division = new DivisionProfile("X", 1, List.of(strong, medium, weak), 0);
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, AgeProfile.defaults());
        League generated = LeagueFactory.standard().create(profile, SEED);
        LeagueGroup group = generated.groups().get(0);
        List<LeagueTeam> renamed = renamedTeams(group.teams());
        SeasonCalendar calendar = new CalendarBuilder().build(OLD_TEAM_NAMES, CALENDAR_SEED);
        LeagueGroup oldGroup = new LeagueGroup(group.division(), group.index(), renamed, calendar);
        return new League(SEED, List.of(oldGroup), OLD_TEAM_NAMES.get(0));
    }

    private List<LeagueTeam> renamedTeams(List<LeagueTeam> teams) {
        List<LeagueTeam> renamed = new ArrayList<>();
        for (int index = 0; index < teams.size(); index++) {
            LeagueTeam team = teams.get(index);
            Squad squad = team.squad();
            Squad renamedSquad = new Squad(OLD_TEAM_NAMES.get(index), squad.coach(), squad.players());
            renamed.add(new LeagueTeam(renamedSquad, team.tier()));
        }
        return renamed;
    }
}
