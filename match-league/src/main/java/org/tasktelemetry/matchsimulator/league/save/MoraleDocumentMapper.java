package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TeamMoraleEntry;

final class MoraleDocumentMapper {

    private static final String MORALE_FIELD = "morale";

    private final SaveFileErrors errors;
    private final MoraleProfile profile = MoraleProfile.defaults();

    MoraleDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    List<TeamMoraleEntry> toEntries(Season season) {
        LeagueMorale morale = season.morale();
        if (morale.teams().isEmpty()) {
            return null;
        }
        return teamNamesInLeagueOrder(season.league()).stream()
                .filter(teamName -> morale.teams().containsKey(teamName))
                .map(teamName -> toEntry(teamName, morale))
                .toList();
    }

    void restore(SeasonDocument document, Season season) {
        List<TeamMoraleEntry> entries = document.morale();
        if (document.formatVersion() < SeasonDocument.FIRST_VERSION_WITH_MORALE || entries == null) {
            return;
        }
        LeagueMorale morale = LeagueMorale.neutral();
        for (int index = 0; index < entries.size(); index++) {
            String field = MORALE_FIELD + "[" + index + "]";
            TeamMoraleEntry listed = entries.get(index);
            TeamMoraleEntry entry = requirePresent(listed, field);
            morale = withTeam(morale, entry, field, season.league());
        }
        record(season, morale);
    }

    private List<String> teamNamesInLeagueOrder(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::name)
                .toList();
    }

    private TeamMoraleEntry toEntry(String teamName, LeagueMorale morale) {
        TeamMorale teamMorale = morale.moraleOf(teamName);
        return new TeamMoraleEntry(teamName, teamMorale.valueTenths(), teamMorale.winningStreak(),
                teamMorale.losingStreak());
    }

    private LeagueMorale withTeam(LeagueMorale morale, TeamMoraleEntry entry, String field, League league) {
        String teamField = field + ".team";
        String listedTeam = requirePresent(entry.team(), teamField);
        LeagueTeam team = construct(teamField, () -> league.teamNamed(listedTeam));
        requireNotRecordedYet(morale, team.name(), teamField);
        String valueField = field + ".valueTenths";
        Integer valueTenths = requirePresent(entry.valueTenths(), valueField);
        requireWithinTheScale(valueTenths, valueField);
        String winningField = field + ".winningStreak";
        Integer winningStreak = requirePresent(entry.winningStreak(), winningField);
        String losingField = field + ".losingStreak";
        Integer losingStreak = requirePresent(entry.losingStreak(), losingField);
        TeamMorale teamMorale = construct(field, () -> new TeamMorale(valueTenths, winningStreak, losingStreak));
        return morale.with(team.name(), teamMorale);
    }

    private void requireNotRecordedYet(LeagueMorale morale, String teamName, String field) {
        if (morale.teams().containsKey(teamName)) {
            throw errors.inconsistent(field, "more than one morale for " + teamName);
        }
    }

    private void requireWithinTheScale(int valueTenths, String field) {
        boolean withinTheScale = valueTenths >= profile.minimumTenths() && valueTenths <= profile.maximumTenths();
        if (!withinTheScale) {
            String detail = "the value must be between " + profile.minimumTenths() + " and "
                    + profile.maximumTenths() + ", found " + valueTenths;
            throw errors.inconsistent(field, detail);
        }
    }

    private void record(Season season, LeagueMorale morale) {
        try {
            season.recordMorale(morale);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(MORALE_FIELD, exception);
        }
    }

    private <T> T construct(String location, Supplier<T> construction) {
        try {
            return construction.get();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}
