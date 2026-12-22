package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.management.DepartmentGrader;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class CoachPresenter {

    private final UserMessages messages;
    private final DepartmentTitles departmentTitles;
    private final DepartmentGrader grader;
    private final MoraleProfile moraleProfile;

    public CoachPresenter(UserMessages leagueMessages, DepartmentGrader grader, MoraleProfile moraleProfile) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.departmentTitles = new DepartmentTitles(leagueMessages);
        this.grader = Objects.requireNonNull(grader, "department grader must not be null");
        this.moraleProfile = Objects.requireNonNull(moraleProfile, "morale profile must not be null");
    }

    public CoachView viewOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeamName = userTeamNameOf(season);
        League league = season.league();
        Map<Role, Integer> grades = grader.gradesOf(league, userTeamName);
        List<CoachDepartmentView> departments = grades.entrySet().stream()
                .map(entry -> describeDepartment(entry.getKey(), entry.getValue()))
                .toList();
        String title = messages.text(LeagueText.COACH_TITLE);
        String moraleLine = describeMorale(season, userTeamName);
        return new CoachView(title, departments, moraleLine);
    }

    private String describeMorale(Season season, String userTeamName) {
        TeamMorale morale = season.morale().moraleOf(userTeamName);
        MoraleBand band = moraleProfile.bandOf(morale.valueTenths());
        return messages.text(band);
    }

    private CoachDepartmentView describeDepartment(Role role, int grade) {
        String title = departmentTitles.titleOf(role);
        return new CoachDepartmentView(title, grade, DepartmentGrader.HIGHEST_GRADE);
    }

    private String userTeamNameOf(Season season) {
        return season.league().userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
    }
}
