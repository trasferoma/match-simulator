package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonEconomySaveTest {

    private static final long GENERATED_SEED = 31L;
    private static final int ROUNDS_CLOSED = 2;
    private static final int OLD_VERSION = 7;
    private static final int OLDEST_VERSION_WITH_A_USER_TEAM = 1;
    private static final String ECONOMY_FIELD = "economy";
    private static final String NOT_IN_THE_ROSTER = "Nessuno Qui";
    private static final int RENEWAL_SALARY = 640;
    private static final int RENEWAL_YEARS = 2;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();
    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void theEconomyOfASeasonStartedWithItIsReadBackEqual() {
        Season season = economySeason();

        Season resumed = roundTrip(season);

        assertThat(resumed.economy().isOpen()).isTrue();
        assertThat(resumed.economy()).isEqualTo(season.economy());
    }

    @Test
    void anAgreedRenewalAndTheRegistryOfTheUserAreReadBackEqual() {
        Season season = economySeason();
        season.recordEconomy(economyWithARenewalAndARevenue(season));

        Season resumed = roundTrip(season);

        assertThat(resumed.economy()).isEqualTo(season.economy());
        PlayerId renewed = firstPlayerOfTheUser(season);
        PlayerContract contract = resumed.economy().contracts().contractOf(renewed).orElseThrow();
        assertThat(contract.renewal()).contains(new AgreedRenewal(RENEWAL_SALARY, RENEWAL_YEARS));
        ClubAccount account = resumed.economy().account(season.league().userTeamName());
        assertThat(account.movements()).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.OPENING_BUDGET, MovementCause.SALARIES, MovementCause.MATCH_REVENUE);
    }

    @Test
    void theEconomyOfASeasonPlayedAndPassedToTheNextOneIsReadBackEqualAndPlayedToTheEnd() {
        Season finished = economySeason();
        simulator.simulateSeason(finished);
        Season next = NextSeasonStarter.standard().startNextSeason(finished);

        Season resumed = roundTrip(next);

        assertThat(next.economy().isOpen()).isTrue();
        assertThat(resumed.economy()).isEqualTo(next.economy());
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
    }

    @Test
    void theSavedFileCarriesTheContractsAndTheAccountsWithTheRenewalOnlyWhenThereIsOne() {
        Season season = economySeason();
        season.recordEconomy(economyWithARenewalAndARevenue(season));

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        JsonNode contracts = saved.get(ECONOMY_FIELD).get("contracts");
        assertThat(contracts.size()).isEqualTo(season.economy().contracts().entries().size());
        assertThat(renewedContractsIn(contracts)).hasSize(1);
        assertThat(contracts.get(0).has("renewalSalaryThousands")).isEqualTo(contracts.get(0).has("renewalYears"));
        JsonNode accounts = saved.get(ECONOMY_FIELD).get("accounts");
        assertThat(accounts.size()).isEqualTo(season.economy().accounts().size());
        assertThat(userAccountIn(saved).get("movements").size()).isEqualTo(3);
    }

    @Test
    void aSeasonWithoutTheEconomyWritesNoEconomyFieldAndIsReadBackWithoutOne() {
        Season season = new Season(smallGeneratedLeagueWithUserTeam());

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        assertThat(saved.has(ECONOMY_FIELD)).isFalse();
        assertThat(resumed.economy().isOpen()).isFalse();
        assertThat(resumed.economy()).isEqualTo(LeagueEconomy.none());
    }

    @Test
    void aVersionEightFileWithoutTheEconomyIsNotOpenedWithOne() {
        ObjectNode save = saveOf(new Season(smallGeneratedLeagueWithUserTeam()));

        Season resumed = read(save);

        assertThat(resumed.economy().isOpen()).isFalse();
    }

    @Test
    void aVersionSevenFileWithAUserTeamIsOpenedWithTheEconomyGeneratedFromItsSeed() {
        League league = smallGeneratedLeagueWithUserTeam();
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(league, ROUNDS_CLOSED);
        ObjectNode save = oldVersionSaveOf(season, OLD_VERSION);

        Season resumed = read(save);

        FirstSeasonEconomyBuilder builder = FirstSeasonStarter.standardEconomyBuilder();
        LeagueEconomy generated = builder.build(league, league.seed(), resumed.seasonNumber());
        assertThat(resumed.economy().isOpen()).isTrue();
        assertThat(resumed.economy().contracts()).isEqualTo(generated.contracts());
        assertThat(resumed.economy().accounts().keySet()).isEqualTo(generated.accounts().keySet());
    }

    @Test
    void theOpeningOfAnOldFileWritesTheOpeningAdjustmentAsTheOnlyEntryOfTheRegistryOfTheUser() {
        League league = smallGeneratedLeagueWithUserTeam();
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(league, ROUNDS_CLOSED);

        Season resumed = read(oldVersionSaveOf(season, OLD_VERSION));

        ClubAccount account = resumed.economy().account(league.userTeamName());
        assertThat(account.movements()).hasSize(1);
        FinancialMovement adjustment = account.movements().get(0);
        assertThat(adjustment.cause()).isEqualTo(MovementCause.OPENING_ADJUSTMENT);
        assertThat(adjustment.closedRounds()).isEqualTo(ROUNDS_CLOSED);
        assertThat(adjustment.balanceAfterThousands()).isEqualTo(account.balanceThousands());
        assertThat(otherAccountsOf(resumed)).allSatisfy(other -> assertThat(other.movements()).isEmpty());
    }

    @Test
    void theSameOldFileIsOpenedTwiceWithTheSameEconomy() {
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(smallGeneratedLeagueWithUserTeam(),
                ROUNDS_CLOSED);
        ObjectNode save = oldVersionSaveOf(season, OLD_VERSION);

        Season first = read(save);
        Season second = read(save);

        assertThat(first.economy()).isEqualTo(second.economy());
    }

    @Test
    void anOldFileOpenedWithTheEconomyIsRewrittenAsTheCurrentVersionWithTheEconomyAndPlayedToTheEnd() {
        Season season = new Season(smallGeneratedLeagueWithUserTeam());
        Season resumed = read(oldVersionSaveOf(season, OLD_VERSION));

        JsonNode rewritten = json.readTree(SeasonSaveRoundTripTest.save(resumed));

        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.has(ECONOMY_FIELD)).isTrue();
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
    }

    @Test
    void theOldestFileWithAUserTeamIsOpenedWithTheEconomyToo() {
        Season season = new Season(smallGeneratedLeagueWithUserTeam());
        ObjectNode save = oldVersionSaveOf(season, OLDEST_VERSION_WITH_A_USER_TEAM);

        Season resumed = read(save);

        assertThat(resumed.economy().isOpen()).isTrue();
    }

    @Test
    void anOldFileWithoutAUserTeamIsOpenedWithoutTheEconomy() {
        Season season = new Season(smallGeneratedLeague());
        ObjectNode save = oldVersionSaveOf(season, OLD_VERSION);

        Season resumed = read(save);

        assertThat(resumed.league().userTeam()).isEmpty();
        assertThat(resumed.economy().isOpen()).isFalse();
    }

    @Test
    void anEconomyFieldInAnOldFileIsIgnoredAndTheEconomyIsGenerated() {
        Season season = economySeason();
        ObjectNode save = oldVersionSaveOf(season, OLD_VERSION);
        save.putObject(ECONOMY_FIELD).put("garbage", 1);

        Season resumed = read(save);

        assertThat(resumed.economy().account(season.league().userTeamName()).movements()).hasSize(1);
    }

    @Test
    void aSeasonWithoutAUserTeamWithTheEconomyIsReadBackEqual() {
        League league = smallGeneratedLeague();
        Season season = FirstSeasonStarter.standardWithoutMarket().start(league);

        Season resumed = roundTrip(season);

        assertThat(resumed.economy().isOpen()).isTrue();
        assertThat(resumed.economy()).isEqualTo(season.economy());
    }

    @Test
    void theContractOfAPlayerOutsideTheRosterIsRefusedNamingTheEconomy() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 0).put("player", NOT_IN_THE_ROSTER));

        assertInconsistentAt(exception, ECONOMY_FIELD);
        assertThat(exception.getMessage()).contains(NOT_IN_THE_ROSTER);
    }

    @Test
    void theContractOfAnUnknownTeamIsRefusedNamingTheEconomy() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 0).put("team", "Squadra Fantasma"));

        assertInconsistentAt(exception, ECONOMY_FIELD);
        assertThat(exception.getMessage()).contains("Squadra Fantasma");
    }

    @Test
    void aRosterPlayerWithoutContractIsRefusedNamingTheEconomy() {
        InvalidSaveFileException exception = refusedAfter(save -> contracts(save).remove(0));

        assertInconsistentAt(exception, ECONOMY_FIELD);
    }

    @Test
    void twoContractsOfTheSamePlayerAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> contracts(save).add(contract(save, 0).deepCopy()));

        assertInconsistentAt(exception, "economy.contracts");
    }

    @Test
    void yearsLeftOfZeroAreRefusedNamingTheContract() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 1).put("yearsLeft", 0));

        assertInconsistentAt(exception, "economy.contracts[1]");
    }

    @Test
    void yearsLeftOfFourAreRefusedNamingTheContract() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 1).put("yearsLeft", 4));

        assertInconsistentAt(exception, "economy.contracts[1]");
    }

    @Test
    void aSalaryThatIsNotPositiveIsRefusedNamingTheContract() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 2).put("salaryThousands", 0));

        assertInconsistentAt(exception, "economy.contracts[2]");
    }

    @Test
    void aRenewalOnAContractThatIsNotExpiringIsRefusedNamingTheContract() {
        InvalidSaveFileException exception = refusedAfter(save -> withRenewal(contract(save, 0), 2, RENEWAL_YEARS));

        assertInconsistentAt(exception, "economy.contracts[0]");
    }

    @Test
    void aRenewalWithYearsOutOfRangeIsRefusedNamingTheContract() {
        InvalidSaveFileException exception = refusedAfter(save -> withRenewal(contract(save, 0), 1, 4));

        assertInconsistentAt(exception, "economy.contracts[0]");
    }

    @Test
    void aRenewalWithoutItsYearsIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 0).put("yearsLeft", 1)
                .put("renewalSalaryThousands", RENEWAL_SALARY).remove("renewalYears"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("economy.contracts[0].renewalYears");
    }

    @Test
    void aRenewalWithoutItsSalaryIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> contract(save, 0).put("yearsLeft", 1)
                .put("renewalYears", RENEWAL_YEARS).remove("renewalSalaryThousands"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("economy.contracts[0].renewalSalaryThousands");
    }

    @Test
    void anUnknownCauseOfAMovementIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(
                save -> movement(userAccount(save), 0).put("cause", "NOT_A_CAUSE"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("movements[0].cause");
    }

    @Test
    void anUnknownSizeOfAClubIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> account(save, 0).put("size", "HUGE"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("economy.accounts[0].size");
    }

    @Test
    void aMissingAccountOfATeamOfTheLeagueIsRefusedNamingTheEconomy() {
        InvalidSaveFileException exception = refusedAfter(save -> accounts(save).remove(0));

        assertInconsistentAt(exception, ECONOMY_FIELD);
    }

    @Test
    void twoAccountsOfTheSameTeamAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> accounts(save).add(account(save, 0).deepCopy()));

        assertInconsistentAt(exception, "economy.accounts");
    }

    @Test
    void aBrokenChainOfBalancesIsRefusedNamingTheAccount() {
        InvalidSaveFileException exception = refusedAfter(save -> movement(userAccount(save), 1).put(
                "balanceAfterThousands", 1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("economy.accounts[");
    }

    @Test
    void aBalanceDifferentFromTheLastBalanceAfterIsRefusedNamingTheAccount() {
        InvalidSaveFileException exception = refusedAfter(save -> addToTheBalance(userAccount(save), 1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("economy.accounts[");
    }

    @Test
    void anEconomyWithoutTheContractsListIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> economy(save).remove("contracts"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("economy.contracts");
    }

    @Test
    void anAccountWithoutItsMovementsIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> account(save, 0).remove("movements"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("economy.accounts[0].movements");
    }

    @Test
    void theWholeFileWithTheEconomyIsHandedToTheStreamInASingleWrite() {
        Season season = economySeason();
        RecordingOutput output = new RecordingOutput();

        new SeasonWriter().write(season, output);

        assertThat(output.writes).isEqualTo(1);
    }

    @Test
    void aFailureWhilePreparingTheDocumentWithTheEconomyEmitsNoByteAtAll() {
        Season season = economySeason();
        SeasonDocumentMapper failing = new SeasonDocumentMapper(TeamFileWriter.italian(), TeamFileReader.italian(),
                SaveFileErrors.italian()) {
            @Override
            SeasonDocument toDocument(Season ignored) {
                throw new IllegalStateException("economy serialization failure");
            }
        };
        RecordingOutput output = new RecordingOutput();

        assertThatThrownBy(() -> new SeasonWriter(failing).write(season, output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("economy serialization failure");

        assertThat(output.writes).isZero();
    }

    private void assertInconsistentAt(InvalidSaveFileException exception, String location) {
        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(location);
    }

    private Season economySeason() {
        League league = smallGeneratedLeagueWithUserTeam();
        return FirstSeasonStarter.standardWithoutMarket().start(league);
    }

    private LeagueEconomy economyWithARenewalAndARevenue(Season season) {
        LeagueEconomy economy = season.economy();
        PlayerId renewed = firstPlayerOfTheUser(season);
        PlayerContract expiring = new PlayerContract(RENEWAL_SALARY - 100, 1);
        AgreedRenewal renewal = new AgreedRenewal(RENEWAL_SALARY, RENEWAL_YEARS);
        ContractBook contracts = economy.contracts().with(renewed, expiring).withRenewal(renewed, renewal);
        String userTeam = season.league().userTeamName();
        ClubAccount account = economy.account(userTeam);
        int revenue = 120;
        int balanceAfter = account.balanceThousands() + revenue;
        List<String> arguments = List.of("Rivale", "140");
        FinancialMovement movement = new FinancialMovement(MovementCause.MATCH_REVENUE, revenue, balanceAfter, 1,
                arguments);
        ClubAccount credited = account.withMovement(movement, 30);
        return economy.withContracts(contracts).withAccount(userTeam, credited);
    }

    private PlayerId firstPlayerOfTheUser(Season season) {
        String userTeam = season.league().userTeamName();
        Player first = season.league().teamNamed(userTeam).squad().players().get(0);
        return season.league().idOf(userTeam, first.name());
    }

    private List<ClubAccount> otherAccountsOf(Season season) {
        String userTeam = season.league().userTeamName();
        List<ClubAccount> others = new ArrayList<>();
        for (Map.Entry<String, ClubAccount> held : season.economy().accounts().entrySet()) {
            if (!held.getKey().equals(userTeam)) {
                others.add(held.getValue());
            }
        }
        return others;
    }

    private List<JsonNode> renewedContractsIn(JsonNode contracts) {
        List<JsonNode> renewed = new ArrayList<>();
        for (JsonNode contract : contracts) {
            if (contract.has("renewalYears")) {
                renewed.add(contract);
            }
        }
        return renewed;
    }

    private JsonNode userAccountIn(JsonNode save) {
        String userTeam = save.get("userTeam").asString();
        for (JsonNode account : save.get(ECONOMY_FIELD).get("accounts")) {
            if (account.get("team").asString().equals(userTeam)) {
                return account;
            }
        }
        throw new AssertionError("the user account is not in the file");
    }

    private ObjectNode userAccount(ObjectNode save) {
        return (ObjectNode) userAccountIn(save);
    }

    private ObjectNode economy(ObjectNode save) {
        return (ObjectNode) save.get(ECONOMY_FIELD);
    }

    private ArrayNode contracts(ObjectNode save) {
        return (ArrayNode) economy(save).get("contracts");
    }

    private ObjectNode contract(ObjectNode save, int index) {
        return (ObjectNode) contracts(save).get(index);
    }

    private ArrayNode accounts(ObjectNode save) {
        return (ArrayNode) economy(save).get("accounts");
    }

    private ObjectNode account(ObjectNode save, int index) {
        return (ObjectNode) accounts(save).get(index);
    }

    private ObjectNode movement(ObjectNode account, int index) {
        return (ObjectNode) account.get("movements").get(index);
    }

    private void withRenewal(ObjectNode contract, int yearsLeft, int renewalYears) {
        contract.put("yearsLeft", yearsLeft);
        contract.put("renewalSalaryThousands", RENEWAL_SALARY);
        contract.put("renewalYears", renewalYears);
    }

    private void addToTheBalance(ObjectNode account, int amount) {
        int balance = account.get("balanceThousands").intValue();
        account.put("balanceThousands", balance + amount);
    }

    private League smallGeneratedLeague() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        List<TierBand> bands = List.of(medium, weak);
        DivisionProfile upper = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile leagueProfile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(leagueProfile, GENERATED_SEED);
    }

    private League smallGeneratedLeagueWithUserTeam() {
        League league = smallGeneratedLeague();
        String userTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(userTeam);
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return reader.read(new ByteArrayInputStream(content));
    }

    private ObjectNode saveOf(Season season) {
        return (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
    }

    private ObjectNode oldVersionSaveOf(Season season, int version) {
        ObjectNode save = saveOf(season);
        save.put("formatVersion", version);
        save.remove(ECONOMY_FIELD);
        save.remove("negotiation");
        return save;
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = saveOf(economySeasonWithTheRegistry());
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private Season economySeasonWithTheRegistry() {
        Season season = economySeason();
        season.recordEconomy(economyWithARenewalAndARevenue(season));
        return season;
    }

    private static final class RecordingOutput extends OutputStream {

        private int writes;

        @Override
        public void write(int value) {
            writes++;
        }

        @Override
        public void write(byte[] bytes, int offset, int length) {
            writes++;
        }
    }
}
