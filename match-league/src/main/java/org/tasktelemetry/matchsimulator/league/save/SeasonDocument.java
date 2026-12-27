package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.databind.JsonNode;

@JsonInclude(JsonInclude.Include.NON_NULL)
record SeasonDocument(
        @JsonProperty("formatVersion") Integer formatVersion,
        @JsonProperty("seed") Long seed,
        @JsonProperty("userTeam") String userTeam,
        @JsonProperty("groups") List<GroupEntry> groups,
        @JsonProperty("closedRounds") List<ClosedRoundEntry> closedRounds,
        @JsonProperty("absences") List<AbsenceEntry> absences,
        @JsonProperty("userLineup") LineupEntry userLineup,
        @JsonProperty("cup") CupEntry cup,
        @JsonProperty("seasonNumber") Integer seasonNumber,
        @JsonProperty("ratings") List<RatingEntry> ratings,
        @JsonProperty("managementApproval") ManagementApprovalEntry managementApproval,
        @JsonProperty("history") List<SeasonRecordEntry> history,
        @JsonProperty("tallies") List<TallyEntry> tallies,
        @JsonProperty("economy") EconomyEntry economy,
        @JsonProperty("negotiation") NegotiationEntry negotiation,
        @JsonProperty("nextPlayerId") Integer nextPlayerId,
        @JsonProperty("market") MarketEntry market,
        @JsonProperty("morale") List<TeamMoraleEntry> morale,
        @JsonProperty("training") TrainingEntry training,
        @JsonProperty("trackedTeams") List<String> trackedTeams,
        @JsonProperty("expectedPositions") List<ExpectedPositionEntry> expectedPositions,
        @JsonProperty("careerProgress") CareerProgressEntry careerProgress) {

    static final int FORMAT_VERSION = 18;
    static final int OLDEST_READABLE_VERSION = 1;
    static final int FIRST_VERSION_WITH_AVAILABILITY = 2;
    static final int FIRST_VERSION_WITH_CUP = 3;
    static final int FIRST_VERSION_WITH_RATINGS = 4;
    static final int FIRST_VERSION_WITH_MANAGEMENT = 5;
    static final int FIRST_VERSION_WITH_HISTORY = 6;
    static final int FIRST_VERSION_WITH_TALLIES = 7;
    static final int FIRST_VERSION_WITH_ECONOMY = 8;
    static final int FIRST_VERSION_WITH_NEGOTIATION = 9;
    static final int FIRST_VERSION_WITH_PLAYER_IDS = 10;
    static final int FIRST_VERSION_WITH_MARKET = 11;
    static final int FIRST_VERSION_WITH_HISTORY_PLAYER_IDS = 11;
    static final int FIRST_VERSION_WITH_MORALE = 12;
    static final int FIRST_VERSION_WITH_TRAINING = 13;
    static final int FIRST_VERSION_WITH_TRACKED_TEAMS = 14;
    static final int FIRST_VERSION_WITH_CLUB_SIZE_TRACK = 15;
    static final int FIRST_VERSION_WITH_CAREER_PROGRESS = 16;
    static final int FIRST_VERSION_WITH_HONOURS = 17;
    static final int FIRST_VERSION_WITH_CUP_RESULTS = 18;
    static final int FIRST_SEASON_NUMBER = 1;

    @JsonCreator
    SeasonDocument {
    }

    record GroupEntry(
            @JsonProperty("division") String division,
            @JsonProperty("index") Integer index,
            @JsonProperty("teams") List<TeamEntry> teams,
            @JsonProperty("calendar") List<List<FixtureEntry>> calendar) {

        @JsonCreator
        GroupEntry {
        }
    }

    record TeamEntry(
            @JsonProperty("tier") TeamTier tier,
            @JsonProperty("squad") JsonNode squad,
            @JsonProperty("playerIds") List<Integer> playerIds) {

        @JsonCreator
        TeamEntry {
        }
    }

    record FixtureEntry(
            @JsonProperty("home") String home,
            @JsonProperty("away") String away) {

        @JsonCreator
        FixtureEntry {
        }
    }

    record ClosedRoundEntry(
            @JsonProperty("round") Integer round,
            @JsonProperty("results") List<ResultEntry> results) {

        @JsonCreator
        ClosedRoundEntry {
        }
    }

    record ResultEntry(
            @JsonProperty("home") String home,
            @JsonProperty("away") String away,
            @JsonProperty("homeGoals") Integer homeGoals,
            @JsonProperty("awayGoals") Integer awayGoals) {

        @JsonCreator
        ResultEntry {
        }
    }

    record AbsenceEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("cause") String cause,
            @JsonProperty("returnRound") Integer returnRound) {

        @JsonCreator
        AbsenceEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record LineupEntry(
            @JsonProperty("formation") String formation,
            @JsonProperty("letters") List<LetterEntry> letters,
            @JsonProperty("style") String style) {

        @JsonCreator
        LineupEntry {
        }
    }

    record LetterEntry(
            @JsonProperty("player") String player,
            @JsonProperty("letter") String letter) {

        @JsonCreator
        LetterEntry {
        }
    }

    record CupEntry(
            @JsonProperty("turnsAfterRound") List<Integer> turnsAfterRound,
            @JsonProperty("closedTurns") List<CupTurnEntry> closedTurns) {

        @JsonCreator
        CupEntry {
        }
    }

    record CupTurnEntry(
            @JsonProperty("turn") Integer turn,
            @JsonProperty("ties") List<CupTieEntry> ties,
            @JsonProperty("byes") List<String> byes) {

        @JsonCreator
        CupTurnEntry {
        }
    }

    record CupTieEntry(
            @JsonProperty("home") String home,
            @JsonProperty("away") String away,
            @JsonProperty("homeGoals") Integer homeGoals,
            @JsonProperty("awayGoals") Integer awayGoals,
            @JsonProperty("homeShootoutGoals") Integer homeShootoutGoals,
            @JsonProperty("awayShootoutGoals") Integer awayShootoutGoals,
            @JsonProperty("winner") String winner,
            @JsonProperty("decision") String decision) {

        @JsonCreator
        CupTieEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RatingEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("matches") Integer matches,
            @JsonProperty("minutes") Integer minutes,
            @JsonProperty("ratingMinutesSum") Long ratingMinutesSum,
            @JsonProperty("playerId") Integer playerId) {

        @JsonCreator
        RatingEntry {
        }
    }

    record ManagementApprovalEntry(
            @JsonProperty("valueTenths") Integer valueTenths,
            @JsonProperty("winningStreak") Integer winningStreak,
            @JsonProperty("losingStreak") Integer losingStreak,
            @JsonProperty("lastClosingAppliedTenths") Integer lastClosingAppliedTenths,
            @JsonProperty("lastClosingChanges") List<ApprovalChangeEntry> lastClosingChanges,
            @JsonProperty("recentChanges") List<ApprovalChangeEntry> recentChanges) {

        @JsonCreator
        ManagementApprovalEntry {
        }
    }

    record ApprovalChangeEntry(
            @JsonProperty("reason") String reason,
            @JsonProperty("deltaTenths") Integer deltaTenths,
            @JsonProperty("arguments") List<String> arguments) {

        @JsonCreator
        ApprovalChangeEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record SeasonRecordEntry(
            @JsonProperty("seasonNumber") Integer seasonNumber,
            @JsonProperty("ratings") List<RatingEntry> ratings,
            @JsonProperty("outcome") UserOutcomeEntry outcome,
            @JsonProperty("podiums") List<GroupPodiumEntry> podiums,
            @JsonProperty("honours") HonoursEntry honours) {

        @JsonCreator
        SeasonRecordEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record HonoursEntry(
            @JsonProperty("tables") List<GroupTableEntry> tables,
            @JsonProperty("cupWinner") String cupWinner,
            @JsonProperty("cupResults") List<TeamCupEntry> cupResults) {

        @JsonCreator
        HonoursEntry {
        }
    }

    record TeamCupEntry(
            @JsonProperty("team") String team,
            @JsonProperty("cupKind") String cupKind,
            @JsonProperty("cupTurn") Integer cupTurn,
            @JsonProperty("cupSurvivorsAtStart") Integer cupSurvivorsAtStart) {

        @JsonCreator
        TeamCupEntry {
        }
    }

    record GroupTableEntry(
            @JsonProperty("division") String division,
            @JsonProperty("index") Integer index,
            @JsonProperty("teams") List<String> teams) {

        @JsonCreator
        GroupTableEntry {
        }
    }

    record UserOutcomeEntry(
            @JsonProperty("division") String division,
            @JsonProperty("finalPosition") Integer finalPosition,
            @JsonProperty("cupKind") String cupKind,
            @JsonProperty("cupTurn") Integer cupTurn,
            @JsonProperty("cupSurvivorsAtStart") Integer cupSurvivorsAtStart) {

        @JsonCreator
        UserOutcomeEntry {
        }
    }

    record TallyEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("matches") Integer matches,
            @JsonProperty("minutes") Integer minutes,
            @JsonProperty("goals") Integer goals,
            @JsonProperty("goalkeeperMinutes") Integer goalkeeperMinutes,
            @JsonProperty("goalsConceded") Integer goalsConceded) {

        @JsonCreator
        TallyEntry {
        }
    }

    record GroupPodiumEntry(
            @JsonProperty("division") String division,
            @JsonProperty("index") Integer index,
            @JsonProperty("scorers") List<ScorerEntry> scorers,
            @JsonProperty("goalkeepers") List<GoalkeeperEntry> goalkeepers) {

        @JsonCreator
        GroupPodiumEntry {
        }
    }

    record ScorerEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("position") Integer position,
            @JsonProperty("goals") Integer goals,
            @JsonProperty("minutes") Integer minutes,
            @JsonProperty("matches") Integer matches,
            @JsonProperty("playerId") Integer playerId) {

        @JsonCreator
        ScorerEntry {
        }
    }

    record GoalkeeperEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("position") Integer position,
            @JsonProperty("goalsConceded") Integer goalsConceded,
            @JsonProperty("goalkeeperMinutes") Integer goalkeeperMinutes,
            @JsonProperty("matches") Integer matches,
            @JsonProperty("playerId") Integer playerId) {

        @JsonCreator
        GoalkeeperEntry {
        }
    }

    record EconomyEntry(
            @JsonProperty("contracts") List<ContractEntry> contracts,
            @JsonProperty("accounts") List<AccountEntry> accounts) {

        @JsonCreator
        EconomyEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ContractEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("salaryThousands") Integer salaryThousands,
            @JsonProperty("yearsLeft") Integer yearsLeft,
            @JsonProperty("renewalSalaryThousands") Integer renewalSalaryThousands,
            @JsonProperty("renewalYears") Integer renewalYears) {

        @JsonCreator
        ContractEntry {
        }
    }

    record AccountEntry(
            @JsonProperty("team") String team,
            @JsonProperty("size") String size,
            @JsonProperty("balanceThousands") Integer balanceThousands,
            @JsonProperty("movements") List<MovementEntry> movements,
            @JsonProperty("seasonsFarBelowExpectations") Integer seasonsFarBelowExpectations,
            @JsonProperty("seasonsLargeInLowestSeries") Integer seasonsLargeInLowestSeries) {

        @JsonCreator
        AccountEntry {
        }
    }

    record ExpectedPositionEntry(
            @JsonProperty("team") String team,
            @JsonProperty("position") Integer position) {

        @JsonCreator
        ExpectedPositionEntry {
        }
    }

    record MovementEntry(
            @JsonProperty("cause") String cause,
            @JsonProperty("amountThousands") Integer amountThousands,
            @JsonProperty("balanceAfterThousands") Integer balanceAfterThousands,
            @JsonProperty("closedRounds") Integer closedRounds,
            @JsonProperty("arguments") List<String> arguments) {

        @JsonCreator
        MovementEntry {
        }
    }

    record NegotiationEntry(
            @JsonProperty("talks") List<TalksEntry> talks,
            @JsonProperty("attachments") List<AttachmentEntry> attachments,
            @JsonProperty("missedRounds") List<MissedRoundsEntry> missedRounds) {

        @JsonCreator
        NegotiationEntry {
        }
    }

    record TalksEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("phase") String phase,
            @JsonProperty("preferredYears") Integer preferredYears,
            @JsonProperty("motives") List<MotiveEntry> motives,
            @JsonProperty("terms") List<TermEntry> terms,
            @JsonProperty("remainingGapPermille") Integer remainingGapPermille,
            @JsonProperty("patience") Integer patience,
            @JsonProperty("startPatience") Integer startPatience,
            @JsonProperty("breaks") Integer breaks,
            @JsonProperty("reopenAfterRounds") Integer reopenAfterRounds,
            @JsonProperty("lastYears") Integer lastYears) {

        @JsonCreator
        TalksEntry {
        }
    }

    record MotiveEntry(
            @JsonProperty("reason") String reason,
            @JsonProperty("percent") Integer percent) {

        @JsonCreator
        MotiveEntry {
        }
    }

    record TermEntry(
            @JsonProperty("years") Integer years,
            @JsonProperty("minimumThousands") Integer minimumThousands,
            @JsonProperty("openingRequestThousands") Integer openingRequestThousands) {

        @JsonCreator
        TermEntry {
        }
    }

    record AttachmentEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("playedPercent") Integer playedPercent,
            @JsonProperty("levelGapPercent") Integer levelGapPercent) {

        @JsonCreator
        AttachmentEntry {
        }
    }

    record MissedRoundsEntry(
            @JsonProperty("team") String team,
            @JsonProperty("player") String player,
            @JsonProperty("rounds") Integer rounds) {

        @JsonCreator
        MissedRoundsEntry {
        }
    }

    record TeamMoraleEntry(
            @JsonProperty("team") String team,
            @JsonProperty("valueTenths") Integer valueTenths,
            @JsonProperty("winningStreak") Integer winningStreak,
            @JsonProperty("losingStreak") Integer losingStreak) {

        @JsonCreator
        TeamMoraleEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record TrainingEntry(
            @JsonProperty("pendingChoice") String pendingChoice,
            @JsonProperty("matchesUntilAvailable") Integer matchesUntilAvailable) {

        @JsonCreator
        TrainingEntry {
        }
    }

    record MarketEntry(
            @JsonProperty("freeAgents") List<FreeAgentEntry> freeAgents,
            @JsonProperty("listings") List<ListingEntry> listings,
            @JsonProperty("lastTransfers") List<TransferEntry> lastTransfers) {

        @JsonCreator
        MarketEntry {
        }
    }

    record FreeAgentEntry(
            @JsonProperty("playerId") Integer playerId,
            @JsonProperty("player") MarketPlayerEntry player,
            @JsonProperty("referenceSalaryThousands") Integer referenceSalaryThousands,
            @JsonProperty("unsoldSeasons") Integer unsoldSeasons) {

        @JsonCreator
        FreeAgentEntry {
        }
    }

    record MarketPlayerEntry(
            @JsonProperty("name") String name,
            @JsonProperty("role") String role,
            @JsonProperty("age") Integer age,
            @JsonProperty("growth") Integer growth,
            @JsonProperty("resilience") Integer resilience,
            @JsonProperty("attributes") MarketAttributesEntry attributes) {

        @JsonCreator
        MarketPlayerEntry {
        }
    }

    record MarketAttributesEntry(
            @JsonProperty("passing") Integer passing,
            @JsonProperty("dribbling") Integer dribbling,
            @JsonProperty("shooting") Integer shooting,
            @JsonProperty("tackling") Integer tackling,
            @JsonProperty("positioning") Integer positioning,
            @JsonProperty("pace") Integer pace,
            @JsonProperty("aerial") Integer aerial,
            @JsonProperty("goalkeeping") Integer goalkeeping,
            @JsonProperty("stamina") Integer stamina) {

        @JsonCreator
        MarketAttributesEntry {
        }
    }

    record ListingEntry(
            @JsonProperty("playerId") Integer playerId,
            @JsonProperty("team") String team,
            @JsonProperty("percent") Integer percent,
            @JsonProperty("listedRounds") Integer listedRounds) {

        @JsonCreator
        ListingEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record TransferEntry(
            @JsonProperty("playerId") Integer playerId,
            @JsonProperty("player") String player,
            @JsonProperty("sellerTeam") String sellerTeam,
            @JsonProperty("buyerTeam") String buyerTeam,
            @JsonProperty("priceThousands") Integer priceThousands,
            @JsonProperty("reason") String reason) {

        @JsonCreator
        TransferEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record CareerProgressEntry(
            @JsonProperty("careerId") Long careerId,
            @JsonProperty("contourTrackedFromStart") Boolean contourTrackedFromStart,
            @JsonProperty("backfill") String backfill,
            @JsonProperty("matchesPlayed") Integer matchesPlayed,
            @JsonProperty("streaks") List<StreakEntry> streaks,
            @JsonProperty("seasonCounters") SeasonCountersEntry seasonCounters,
            @JsonProperty("consecutiveSeasons") ConsecutiveSeasonsEntry consecutiveSeasons,
            @JsonProperty("totals") List<CareerTotalEntry> totals,
            @JsonProperty("countedTransfers") List<CountedTransferEntry> countedTransfers,
            @JsonProperty("countedMovements") List<MovementEntry> countedMovements,
            @JsonProperty("inheritedBalance") Integer inheritedBalance) {

        @JsonCreator
        CareerProgressEntry {
        }
    }

    record StreakEntry(
            @JsonProperty("kind") String kind,
            @JsonProperty("length") Integer length,
            @JsonProperty("firstMatch") Integer firstMatch) {

        @JsonCreator
        StreakEntry {
        }
    }

    record SeasonCountersEntry(
            @JsonProperty("cleanSheets") Integer cleanSheets,
            @JsonProperty("failedToScore") Integer failedToScore,
            @JsonProperty("yellowCards") Integer yellowCards,
            @JsonProperty("redCards") Integer redCards,
            @JsonProperty("injuries") Integer injuries) {

        @JsonCreator
        SeasonCountersEntry {
        }
    }

    record ConsecutiveSeasonsEntry(
            @JsonProperty("leagueTitles") Integer leagueTitles,
            @JsonProperty("cups") Integer cups,
            @JsonProperty("promotions") Integer promotions,
            @JsonProperty("relegations") Integer relegations) {

        @JsonCreator
        ConsecutiveSeasonsEntry {
        }
    }

    record CareerTotalEntry(
            @JsonProperty("kind") String kind,
            @JsonProperty("division") String division,
            @JsonProperty("value") Integer value) {

        @JsonCreator
        CareerTotalEntry {
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record CountedTransferEntry(
            @JsonProperty("closedRounds") Integer closedRounds,
            @JsonProperty("playerId") Integer playerId,
            @JsonProperty("sellerTeam") String sellerTeam,
            @JsonProperty("buyerTeam") String buyerTeam,
            @JsonProperty("priceThousands") Integer priceThousands) {

        @JsonCreator
        CountedTransferEntry {
        }
    }
}
