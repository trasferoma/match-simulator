package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record PlayerDetailView(
        String name,
        String roleLabel,
        String ageLine,
        int stars,
        int maxStars,
        String keySkillsTitle,
        List<PlayerSkillView> keySkills,
        String otherSkillsTitle,
        List<PlayerSkillView> otherSkills,
        String statusLine,
        String ratingLine,
        String growthLine,
        String resilienceLine,
        PastRatingsView pastRatings,
        ContractView contract,
        NegotiationView negotiation,
        TransferSectionView transfer,
        SaleSectionView sale) {

    private static final String NO_TEXT = "";
    private static final PastRatingsView NO_PAST_RATINGS = PastRatingsView.none();
    private static final ContractView NO_CONTRACT = ContractView.none();
    private static final NegotiationView NO_NEGOTIATION = NegotiationView.none();
    private static final TransferSectionView NO_TRANSFER = TransferSectionView.none();
    private static final SaleSectionView NO_SALE = SaleSectionView.none();

    public PlayerDetailView(
            String name,
            String roleLabel,
            String ageLine,
            int stars,
            int maxStars,
            String keySkillsTitle,
            List<PlayerSkillView> keySkills,
            String otherSkillsTitle,
            List<PlayerSkillView> otherSkills,
            String statusLine,
            String ratingLine,
            String growthLine,
            String resilienceLine,
            PastRatingsView pastRatings,
            ContractView contract,
            NegotiationView negotiation) {
        this(name, roleLabel, ageLine, stars, maxStars, keySkillsTitle, keySkills, otherSkillsTitle, otherSkills,
                statusLine, ratingLine, growthLine, resilienceLine, pastRatings, contract, negotiation, NO_TRANSFER,
                NO_SALE);
    }

    public PlayerDetailView(
            String name,
            String roleLabel,
            String ageLine,
            int stars,
            int maxStars,
            String keySkillsTitle,
            List<PlayerSkillView> keySkills,
            String otherSkillsTitle,
            List<PlayerSkillView> otherSkills,
            String statusLine,
            String ratingLine,
            String growthLine,
            String resilienceLine,
            PastRatingsView pastRatings,
            ContractView contract) {
        this(name, roleLabel, ageLine, stars, maxStars, keySkillsTitle, keySkills, otherSkillsTitle, otherSkills,
                statusLine, ratingLine, growthLine, resilienceLine, pastRatings, contract, NO_NEGOTIATION);
    }

    public PlayerDetailView(
            String name,
            String roleLabel,
            String ageLine,
            int stars,
            int maxStars,
            String keySkillsTitle,
            List<PlayerSkillView> keySkills,
            String otherSkillsTitle,
            List<PlayerSkillView> otherSkills,
            String statusLine,
            String ratingLine,
            String growthLine,
            String resilienceLine,
            PastRatingsView pastRatings) {
        this(name, roleLabel, ageLine, stars, maxStars, keySkillsTitle, keySkills, otherSkillsTitle, otherSkills,
                statusLine, ratingLine, growthLine, resilienceLine, pastRatings, NO_CONTRACT);
    }

    public PlayerDetailView(
            String name,
            String roleLabel,
            int stars,
            int maxStars,
            String keySkillsTitle,
            List<PlayerSkillView> keySkills,
            String otherSkillsTitle,
            List<PlayerSkillView> otherSkills) {
        this(name, roleLabel, NO_TEXT, stars, maxStars, keySkillsTitle, keySkills, otherSkillsTitle, otherSkills,
                NO_TEXT);
    }

    public PlayerDetailView(
            String name,
            String roleLabel,
            String ageLine,
            int stars,
            int maxStars,
            String keySkillsTitle,
            List<PlayerSkillView> keySkills,
            String otherSkillsTitle,
            List<PlayerSkillView> otherSkills,
            String statusLine) {
        this(name, roleLabel, ageLine, stars, maxStars, keySkillsTitle, keySkills, otherSkillsTitle, otherSkills,
                statusLine, NO_TEXT, NO_TEXT, NO_TEXT, NO_PAST_RATINGS);
    }

    public PlayerDetailView {
        Objects.requireNonNull(name, "player detail name must not be null");
        Objects.requireNonNull(roleLabel, "player detail role label must not be null");
        Objects.requireNonNull(ageLine, "player detail age line must not be null");
        Objects.requireNonNull(keySkillsTitle, "player detail key skills title must not be null");
        Objects.requireNonNull(keySkills, "player detail key skills must not be null");
        Objects.requireNonNull(otherSkillsTitle, "player detail other skills title must not be null");
        Objects.requireNonNull(otherSkills, "player detail other skills must not be null");
        Objects.requireNonNull(statusLine, "player detail status line must not be null");
        Objects.requireNonNull(ratingLine, "player detail rating line must not be null");
        Objects.requireNonNull(growthLine, "player detail growth line must not be null");
        Objects.requireNonNull(resilienceLine, "player detail resilience line must not be null");
        Objects.requireNonNull(pastRatings, "player detail past ratings must not be null");
        Objects.requireNonNull(contract, "player detail contract must not be null");
        Objects.requireNonNull(negotiation, "player detail negotiation must not be null");
        Objects.requireNonNull(transfer, "player detail transfer must not be null");
        Objects.requireNonNull(sale, "player detail sale must not be null");
        keySkills = List.copyOf(keySkills);
        otherSkills = List.copyOf(otherSkills);
        requireStarsWithinMaxStars(name, stars, maxStars);
        requireAtLeastOneKeySkill(name, keySkills);
    }

    private static void requireStarsWithinMaxStars(String name, int stars, int maxStars) {
        if (stars < SquadPlayerView.MIN_STARS || stars > maxStars) {
            String message = "stars of " + name + " must be between " + SquadPlayerView.MIN_STARS + " and "
                    + maxStars + ", were " + stars;
            throw new IllegalArgumentException(message);
        }
    }

    private static void requireAtLeastOneKeySkill(String name, List<PlayerSkillView> keySkills) {
        if (keySkills.isEmpty()) {
            throw new IllegalArgumentException("key skills of " + name + " must not be empty");
        }
    }
}
