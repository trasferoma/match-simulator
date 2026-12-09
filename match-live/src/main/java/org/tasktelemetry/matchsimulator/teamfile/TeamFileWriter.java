package org.tasktelemetry.matchsimulator.teamfile;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.AttributesEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.CoachAttributesEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.CoachEntry;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileDocument.PlayerEntry;

import tools.jackson.databind.json.JsonMapper;

public final class TeamFileWriter {

    private final TeamFileTerms terms;
    private final JsonMapper mapper = JsonMapper.builder().build();

    TeamFileWriter(TeamFileTerms terms) {
        this.terms = terms;
    }

    public static TeamFileWriter italian() {
        TeamFileTerms terms = new TeamFileTerms();
        return new TeamFileWriter(terms);
    }

    public String toText(Squad squad) {
        Objects.requireNonNull(squad, "squad must not be null");
        TeamFileDocument document = toDocument(squad);
        return serialize(document);
    }

    private String serialize(TeamFileDocument document) {
        return mapper.writeValueAsString(document);
    }

    private TeamFileDocument toDocument(Squad squad) {
        CoachEntry coach = toCoachEntry(squad.coach());
        List<PlayerEntry> players = toPlayerEntries(squad.players());
        return new TeamFileDocument(squad.name(), coach, players);
    }

    private CoachEntry toCoachEntry(CoachProfile coach) {
        int tacticalReading = coach.attributes().tacticalReading();
        CoachAttributesEntry attributes = new CoachAttributesEntry(tacticalReading);
        return new CoachEntry(coach.name(), attributes);
    }

    private List<PlayerEntry> toPlayerEntries(List<Player> players) {
        return players.stream()
                .map(this::toPlayerEntry)
                .toList();
    }

    private PlayerEntry toPlayerEntry(Player player) {
        String role = terms.termOf(player.role());
        AttributesEntry attributes = toAttributesEntry(player.attributes());
        DevelopmentTraits traits = player.traits();
        return new PlayerEntry(player.name(), role, player.age(), traits.growth(), traits.resilience(), attributes);
    }

    private AttributesEntry toAttributesEntry(PlayerAttributes attributes) {
        return new AttributesEntry(attributes.passing(), attributes.dribbling(), attributes.shooting(),
                attributes.tackling(), attributes.positioning(), attributes.pace(), attributes.aerial(),
                attributes.goalkeeping(), attributes.stamina());
    }
}
