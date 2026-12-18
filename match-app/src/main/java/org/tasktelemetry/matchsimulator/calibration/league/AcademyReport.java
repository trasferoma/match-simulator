package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.academy.AcademyProfile;

public record AcademyReport(AcademyProfile profile, ManagementBenchConfig config, int threads,
        List<AcademyTeamSeason> seasons) {

    private static final String THREADS = "thread usati: %d%n";
    private static final String PROFILE = "vivaio in uso: candidati %d; ammessi al massimo %d; età %d-%d;"
            + " contratto %d anni; scarto di livello %d; dispersione %d; tolleranza %d; talenti %d%% con bonus %d%n";
    private static final String SETUP = "stagioni per catena: %d; semi: %s; stagioni-squadra simulate: %d%n";
    private static final String FREQUENCY = "%s: stagioni-squadra %d; con almeno un ingresso %.1f%% (%s)%n";
    private static final String DISTRIBUTION_LINE = "    ingressi %d: stagioni-squadra %d (%.1f%%)%n";
    private static final String TALENTS = "talenti fra gli entrati (livello almeno S + %d): %d su %d (%.1f%%)%n";
    private static final String FULL_ROSTERS = "rose piene che hanno impedito un ingresso: %d su %d stagioni-squadra"
            + " (%.1f%%)%n";
    private static final String SALARIES = "stipendio dei giovani entrati (migliaia): medio %.1f, massimo %d; peso sul"
            + " monte stipendi delle rose con ingressi: %.1f%% (per conferma, non per decidere)%n";
    private static final String TARGET = "obiettivo della SPEC (orientamento): quota di stagioni-squadra con almeno un"
            + " ingresso fra %.0f%% e %.0f%%, margine di tolleranza fra %.0f%% e %.0f%%; fuori dall'obiettivo la quota"
            + " va mostrata all'utente anche se dentro il margine; nessuna soglia di arresto%n";
    private static final String LEVEL_NOTE = "nota: S è il livello medio della serie senza i giovani del vivaio del"
            + " giro; i giovani del riempimento al minimo, aggiunti dopo, restano nella media%n";
    private static final String ALL_SERIES = "tutte le serie";
    private static final String WITHIN_TARGET = "nell'obiettivo";
    private static final String WITHIN_TOLERANCE = "nel margine";
    private static final String OUTSIDE = "fuori";
    private static final int TALENT_LEVEL_MARGIN = 5;
    private static final double TARGET_MINIMUM = 0.25;
    private static final double TARGET_MAXIMUM = 0.33;
    private static final double TOLERANCE_MINIMUM = 0.22;
    private static final double TOLERANCE_MAXIMUM = 0.36;
    private static final double PERCENT = 100.0;

    public AcademyReport {
        Objects.requireNonNull(profile, "profile must not be null");
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(seasons, "seasons must not be null");
        seasons = List.copyOf(seasons);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String threadsText = renderThreads();
        text.append(threadsText);
        String profileText = renderProfile();
        text.append(profileText);
        String setupText = renderSetup();
        text.append(setupText);
        String totalText = renderFrequency(ALL_SERIES, seasons);
        text.append(totalText);
        for (String division : divisions()) {
            List<AcademyTeamSeason> own = seasonsOf(division);
            String divisionText = renderFrequency(division, own);
            text.append(divisionText);
        }
        String talentsText = renderTalents();
        text.append(talentsText);
        String fullRostersText = renderFullRosters();
        text.append(fullRostersText);
        String salariesText = renderSalaries();
        text.append(salariesText);
        String targetText = renderTarget();
        text.append(targetText);
        text.append(LEVEL_NOTE);
        return text.toString();
    }

    private String renderThreads() {
        return String.format(Locale.ROOT, THREADS, threads);
    }

    private String renderProfile() {
        return String.format(Locale.ROOT, PROFILE, profile.candidateCount(), profile.maximumAdmitted(),
                profile.minimumAge(), profile.maximumAge(), profile.contractYears(), profile.levelGap(),
                profile.levelSpread(), profile.tolerance(), profile.talentPercent(), profile.talentBonus());
    }

    private String renderSetup() {
        int seasonsPerChain = config.seasonsPerChain();
        List<Long> seeds = config.seeds();
        int seasonCount = seasons.size();
        return String.format(Locale.ROOT, SETUP, seasonsPerChain, seeds, seasonCount);
    }

    private String renderFrequency(String label, List<AcademyTeamSeason> own) {
        int count = own.size();
        long withIntake = own.stream()
                .filter(AcademyTeamSeason::hasIntake)
                .count();
        double quota = ratio(withIntake, count);
        String verdict = verdictOf(quota);
        double quotaPercent = quota * PERCENT;
        StringBuilder text = new StringBuilder();
        String head = String.format(Locale.ROOT, FREQUENCY, label, count, quotaPercent, verdict);
        text.append(head);
        for (int intakeCount = 0; intakeCount <= profile.maximumAdmitted(); intakeCount++) {
            String line = renderDistributionLine(own, intakeCount);
            text.append(line);
        }
        return text.toString();
    }

    private String renderDistributionLine(List<AcademyTeamSeason> own, int intakeCount) {
        long matching = own.stream()
                .filter(season -> season.admittedCount() == intakeCount)
                .count();
        double sharePercent = ratio(matching, own.size()) * PERCENT;
        return String.format(Locale.ROOT, DISTRIBUTION_LINE, intakeCount, matching, sharePercent);
    }

    private String renderTalents() {
        int entrants = seasons.stream()
                .mapToInt(AcademyTeamSeason::admittedCount)
                .sum();
        int talents = seasons.stream()
                .mapToInt(season -> season.talentCount(TALENT_LEVEL_MARGIN))
                .sum();
        double sharePercent = ratio(talents, entrants) * PERCENT;
        return String.format(Locale.ROOT, TALENTS, TALENT_LEVEL_MARGIN, talents, entrants, sharePercent);
    }

    private String renderFullRosters() {
        long fullRosters = seasons.stream()
                .filter(AcademyTeamSeason::rosterFull)
                .count();
        double sharePercent = ratio(fullRosters, seasons.size()) * PERCENT;
        return String.format(Locale.ROOT, FULL_ROSTERS, fullRosters, seasons.size(), sharePercent);
    }

    private String renderSalaries() {
        List<Integer> salaries = seasons.stream()
                .flatMap(season -> season.youngsterSalaries().stream())
                .toList();
        long salaryTotal = seasons.stream()
                .mapToLong(AcademyTeamSeason::salaryTotal)
                .sum();
        int maximum = salaries.stream()
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0);
        long payrollWithIntake = seasons.stream()
                .filter(AcademyTeamSeason::hasIntake)
                .mapToLong(AcademyTeamSeason::teamPayroll)
                .sum();
        double mean = ratio(salaryTotal, salaries.size());
        double weightPercent = ratio(salaryTotal, payrollWithIntake) * PERCENT;
        return String.format(Locale.ROOT, SALARIES, mean, maximum, weightPercent);
    }

    private String renderTarget() {
        double targetMinimum = TARGET_MINIMUM * PERCENT;
        double targetMaximum = TARGET_MAXIMUM * PERCENT;
        double toleranceMinimum = TOLERANCE_MINIMUM * PERCENT;
        double toleranceMaximum = TOLERANCE_MAXIMUM * PERCENT;
        return String.format(Locale.ROOT, TARGET, targetMinimum, targetMaximum, toleranceMinimum, toleranceMaximum);
    }

    private String verdictOf(double quota) {
        if (quota >= TARGET_MINIMUM && quota <= TARGET_MAXIMUM) {
            return WITHIN_TARGET;
        }
        if (quota >= TOLERANCE_MINIMUM && quota <= TOLERANCE_MAXIMUM) {
            return WITHIN_TOLERANCE;
        }
        return OUTSIDE;
    }

    private List<String> divisions() {
        return seasons.stream()
                .map(AcademyTeamSeason::division)
                .distinct()
                .toList();
    }

    private List<AcademyTeamSeason> seasonsOf(String division) {
        return seasons.stream()
                .filter(season -> season.division().equals(division))
                .toList();
    }

    private static double ratio(double numerator, double denominator) {
        if (denominator == 0) {
            return 0;
        }
        return numerator / denominator;
    }

    public record AcademyTeamSeason(String division, double seriesLevel, List<Double> entrantLevels,
            boolean rosterFull, List<Integer> youngsterSalaries, int teamPayroll) {

        public AcademyTeamSeason {
            Objects.requireNonNull(division, "division must not be null");
            Objects.requireNonNull(entrantLevels, "entrant levels must not be null");
            Objects.requireNonNull(youngsterSalaries, "youngster salaries must not be null");
            entrantLevels = List.copyOf(entrantLevels);
            youngsterSalaries = List.copyOf(youngsterSalaries);
        }

        public int admittedCount() {
            return entrantLevels.size();
        }

        public boolean hasIntake() {
            return !entrantLevels.isEmpty();
        }

        public int talentCount(int levelMargin) {
            double talentLevel = seriesLevel + levelMargin;
            return (int) entrantLevels.stream()
                    .filter(level -> level >= talentLevel)
                    .count();
        }

        public long salaryTotal() {
            return youngsterSalaries.stream()
                    .mapToLong(Integer::longValue)
                    .sum();
        }
    }
}
