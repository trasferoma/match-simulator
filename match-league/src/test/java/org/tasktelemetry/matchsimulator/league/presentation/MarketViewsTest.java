package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class MarketViewsTest {

    private static MarketLineView line(int playerId) {
        return new MarketLineView(playerId, "Rossi", "difensore", "25 anni", 3, 5, "");
    }

    private static PlayerDetailView detail() {
        PlayerSkillView skill = new PlayerSkillView("Tiro", 60, 100);
        return new PlayerDetailView("Rossi", "difensore", 3, 5, "Chiave", List.of(skill), "Altre", List.of());
    }

    @Test
    void theFilterThatSelectsEverythingHasNoBandAndNoRole() {
        MarketFilterView all = MarketFilterView.all();

        assertThat(all.bandIndex()).isEqualTo(-1);
        assertThat(all.role()).isEmpty();
    }

    @Test
    void aFilterRefusesABandBelowAllAndAMissingRole() {
        assertThatIllegalArgumentException().isThrownBy(() -> new MarketFilterView(-2, Optional.empty()))
                .withMessageContaining("was -2");
        assertThatNullPointerException().isThrownBy(() -> new MarketFilterView(0, null));
        assertThat(new MarketFilterView(2, Optional.of(Role.DEFENDER)).role()).contains(Role.DEFENDER);
    }

    @Test
    void aMarketViewKeepsDefensiveCopiesOfItsLists() {
        List<String> bands = new ArrayList<>(List.of("Tutte"));
        List<String> roles = new ArrayList<>(List.of("Tutti"));
        List<MarketLineView> lines = new ArrayList<>(List.of(line(4)));

        MarketView view = new MarketView("Mercato", "Cassa: 900K", bands, roles, MarketFilterView.all(), lines, "", "");
        bands.clear();
        roles.clear();
        lines.clear();

        assertThat(view.bandLabels()).containsExactly("Tutte");
        assertThat(view.roleLabels()).containsExactly("Tutti");
        assertThat(view.lines()).containsExactly(line(4));
        assertThat(view.lines()).isUnmodifiable();
    }

    @Test
    void aMarketViewRefusesMissingParts() {
        List<String> labels = List.of();
        List<MarketLineView> noLines = List.of();
        MarketFilterView all = MarketFilterView.all();

        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView(null, "", labels, labels, all, noLines, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", null, labels, labels, all, noLines, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", "", null, labels, all, noLines, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", "", labels, null, all, noLines, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", "", labels, labels, null, noLines, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", "", labels, labels, all, null, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", "", labels, labels, all, noLines, null, ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketView("M", "", labels, labels, all, noLines, "", null));
    }

    @Test
    void aMarketLineNeedsAPositiveIdAndStarsWithinTheScale() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MarketLineView(0, "Rossi", "difensore", "25 anni", 3, 5, ""))
                .withMessageContaining("player id must be positive, was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MarketLineView(1, "Rossi", "difensore", "25 anni", 0, 5, ""))
                .withMessageContaining("stars of Rossi must be between 1 and 5, were 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MarketLineView(1, "Rossi", "difensore", "25 anni", 6, 5, ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketLineView(1, "Rossi", "difensore", "25 anni", 3, 5, null));
    }

    @Test
    void theTransferSectionOfAPlayerNotOnTheMarketOffersNothing() {
        TransferSectionView none = TransferSectionView.none();

        assertThat(none.purchaseOffered()).isFalse();
        assertThat(none.priceLine()).isEmpty();
        assertThat(none.refusalLine()).isEmpty();
        assertThat(none.purchaseLabel()).isEmpty();
    }

    @Test
    void aTransferSectionRefusesMissingLines() {
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferSectionView(null, "", "", "", "", "", false, "", ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new TransferSectionView("", "", "", "", "", "", false, "", null));
    }

    @Test
    void theSaleSectionOfAPlayerNotOfTheUserOffersNothing() {
        SaleSectionView none = SaleSectionView.none();

        assertThat(none.saleOffered()).isFalse();
        assertThat(none.listed()).isFalse();
        assertThat(none.options()).isEmpty();
        assertThat(none.withdrawLabel()).isEmpty();
    }

    @Test
    void aSaleSectionKeepsADefensiveCopyOfTheOptions() {
        List<SaleOptionView> options = new ArrayList<>(List.of(new SaleOptionView(100, "Al 100%: 800 mila")));

        SaleSectionView section = new SaleSectionView(true, options, "", false, "", "");
        options.clear();

        assertThat(section.options()).containsExactly(new SaleOptionView(100, "Al 100%: 800 mila"));
        assertThat(section.options()).isUnmodifiable();
        assertThatNullPointerException().isThrownBy(() -> new SaleSectionView(true, null, "", false, "", ""));
        assertThatNullPointerException().isThrownBy(() -> new SaleOptionView(100, null));
    }

    @Test
    void aTransferResponseNeedsTheTextAndTheDetail() {
        PlayerDetailView detail = detail();

        TransferResponseView response = new TransferResponseView("Giocatore acquistato", detail);

        assertThat(response.detail()).isSameAs(detail);
        assertThatNullPointerException().isThrownBy(() -> new TransferResponseView(null, detail));
        assertThatNullPointerException().isThrownBy(() -> new TransferResponseView("ok", null));
    }
}
