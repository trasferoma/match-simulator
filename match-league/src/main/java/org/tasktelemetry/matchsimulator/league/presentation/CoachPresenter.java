package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.management.DepartmentGrader;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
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
        List<TrainingButtonView> trainingButtons = describeTrainingButtons(season);
        return new CoachView(title, departments, moraleLine, trainingButtons);
    }

    private List<TrainingButtonView> describeTrainingButtons(Season season) {
        TrainingStatus status = trainingStatusToDescribe(season);
        boolean enabled = season.canChooseTraining();
        return Arrays.stream(TrainingChoice.values())
                .map(choice -> describeTrainingButton(choice, status, enabled))
                .toList();
    }

    private TrainingStatus trainingStatusToDescribe(Season season) {
        if (season.isOver()) {
            return TrainingStatus.free();
        }
        return season.training();
    }

    private TrainingButtonView describeTrainingButton(TrainingChoice choice, TrainingStatus status, boolean enabled) {
        String label = describeLabel(choice);
        String note = describeTrainingNote(choice, status);
        String confirmation = describeConfirmation(choice);
        return new TrainingButtonView(choice, label, note, confirmation, enabled);
    }

    private String describeTrainingNote(TrainingChoice choice, TrainingStatus status) {
        if (status.isFree()) {
            LeagueText idleNote = idleNoteOf(choice);
            return messages.text(idleNote);
        }
        boolean isTheActiveChoice = status.pendingChoice().filter(pending -> pending == choice).isPresent();
        if (isTheActiveChoice) {
            LeagueText activeNote = activeNoteOf(choice);
            return messages.text(activeNote);
        }
        return describeAvailability(status.matchesUntilAvailable());
    }

    private String describeLabel(TrainingChoice choice) {
        LeagueText labelText = labelOf(choice);
        return messages.text(labelText);
    }

    private String describeConfirmation(TrainingChoice choice) {
        LeagueText confirmationText = confirmationOf(choice);
        return messages.text(confirmationText);
    }

    private String describeAvailability(int matches) {
        LeagueText text = matches == 1 ? LeagueText.TRAINING_AVAILABLE_ONE_MATCH
                : LeagueText.TRAINING_AVAILABLE_MANY_MATCHES;
        return messages.text(text, matches);
    }

    private LeagueText labelOf(TrainingChoice choice) {
        return switch (choice) {
            case REST -> LeagueText.TRAINING_REST_LABEL;
            case EXTRA_TRAINING -> LeagueText.TRAINING_EXTRA_LABEL;
        };
    }

    private LeagueText idleNoteOf(TrainingChoice choice) {
        return switch (choice) {
            case REST -> LeagueText.TRAINING_REST_NOTE;
            case EXTRA_TRAINING -> LeagueText.TRAINING_EXTRA_NOTE;
        };
    }

    private LeagueText activeNoteOf(TrainingChoice choice) {
        return switch (choice) {
            case REST -> LeagueText.TRAINING_REST_ACTIVE;
            case EXTRA_TRAINING -> LeagueText.TRAINING_EXTRA_ACTIVE;
        };
    }

    private LeagueText confirmationOf(TrainingChoice choice) {
        return switch (choice) {
            case REST -> LeagueText.TRAINING_REST_CONFIRMATION;
            case EXTRA_TRAINING -> LeagueText.TRAINING_EXTRA_CONFIRMATION;
        };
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
