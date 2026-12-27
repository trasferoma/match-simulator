package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.Skill;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.RenewalOutcome;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksMood;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksOutcome;
import org.tasktelemetry.matchsimulator.league.lineup.LineupNotice;
import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ObjectiveVerdict;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageReason;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.market.ListingOutcome;
import org.tasktelemetry.matchsimulator.league.market.PurchaseOutcome;
import org.tasktelemetry.matchsimulator.league.message.LeagueMessages;
import org.tasktelemetry.matchsimulator.league.model.Ambition;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.records.RecordGroup;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class LeagueTextMessagesTest {

    private static final Object[] SIX_ARGUMENTS = {"uno", "due", "tre", "quattro", "cinque", "sei"};

    private final UserMessages italian = LeaguePresenter.italianMessages();

    @Test
    void everyLeagueTextHasItsItalianMessage() {
        for (LeagueText text : LeagueText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
    }

    @Test
    void everyTeamTierHasItsItalianMessage() {
        for (TeamTier tier : TeamTier.values()) {
            assertThat(italian.has(tier)).as(tier.name()).isTrue();
        }
    }

    @Test
    void everyLineupNoticeHasItsItalianMessage() {
        for (LineupNotice notice : LineupNotice.values()) {
            assertThat(italian.has(notice)).as(notice.name()).isTrue();
        }
    }

    @Test
    void everyAmbitionHasItsItalianMessage() {
        for (Ambition ambition : Ambition.values()) {
            assertThat(italian.has(ambition)).as(ambition.name()).isTrue();
        }
    }

    @Test
    void everySkillHasItsItalianMessage() {
        for (Skill skill : Skill.values()) {
            assertThat(italian.has(skill)).as(skill.name()).isTrue();
        }
    }

    @Test
    void everyMovementKindHasItsItalianMessage() {
        for (MovementKind kind : MovementKind.values()) {
            assertThat(italian.has(kind)).as(kind.name()).isTrue();
        }
    }

    @Test
    void everyCupResultKindHasItsItalianMessage() {
        for (CupResultKind kind : CupResultKind.values()) {
            assertThat(italian.has(kind)).as(kind.name()).isTrue();
        }
    }

    @Test
    void everyCupRoundNameHasItsItalianMessage() {
        for (CupRoundName name : CupRoundName.values()) {
            assertThat(italian.has(name)).as(name.name()).isTrue();
        }
    }

    @Test
    void everyCupEliminationPlaceHasItsItalianMessage() {
        for (CupEliminationPlace place : CupEliminationPlace.values()) {
            assertThat(italian.has(place)).as(place.name()).isTrue();
        }
    }

    @Test
    void everyTraitLevelHasItsItalianMessage() {
        for (TraitLevel level : TraitLevel.values()) {
            assertThat(italian.has(level)).as(level.name()).isTrue();
        }
    }

    @Test
    void everyApprovalReasonHasItsItalianMessage() {
        for (ApprovalReason reason : ApprovalReason.values()) {
            assertThat(italian.has(reason)).as(reason.name()).isTrue();
        }
    }

    @Test
    void everyObjectiveVerdictHasItsItalianMessage() {
        for (ObjectiveVerdict verdict : ObjectiveVerdict.values()) {
            assertThat(italian.has(verdict)).as(verdict.name()).isTrue();
        }
    }

    @Test
    void everyApprovalBandHasItsItalianMessage() {
        for (ApprovalBand band : ApprovalBand.values()) {
            assertThat(italian.has(band)).as(band.name()).isTrue();
        }
    }

    @Test
    void everyMoraleBandHasItsOwnItalianMessage() {
        Set<String> phrases = new HashSet<>();
        for (MoraleBand band : MoraleBand.values()) {
            assertThat(italian.has(band)).as(band.name()).isTrue();
            phrases.add(italian.text(band));
        }
        assertThat(phrases).hasSize(MoraleBand.values().length);
    }

    @Test
    void everyMovementCauseHasItsItalianMessage() {
        for (MovementCause cause : MovementCause.values()) {
            assertThat(italian.has(cause)).as(cause.name()).isTrue();
        }
    }

    @Test
    void everyDemandReasonHasItsItalianMessage() {
        for (DemandReason reason : DemandReason.values()) {
            assertThat(italian.has(reason)).as(reason.name()).isTrue();
        }
    }

    @Test
    void everyRenewalOutcomeHasItsItalianMessage() {
        for (RenewalOutcome outcome : RenewalOutcome.values()) {
            assertThat(italian.has(outcome)).as(outcome.name()).isTrue();
        }
    }

    @Test
    void everyTalksMoodHasItsItalianMessage() {
        for (TalksMood mood : TalksMood.values()) {
            assertThat(italian.has(mood)).as(mood.name()).isTrue();
        }
    }

    @Test
    void everyTalksOutcomeHasItsItalianMessage() {
        for (TalksOutcome outcome : TalksOutcome.values()) {
            assertThat(italian.has(outcome)).as(outcome.name()).isTrue();
        }
    }

    @Test
    void everyPurchaseOutcomeHasItsItalianMessage() {
        for (PurchaseOutcome outcome : PurchaseOutcome.values()) {
            assertThat(italian.has(outcome)).as(outcome.name()).isTrue();
        }
    }

    @Test
    void everyListingOutcomeHasItsItalianMessage() {
        for (ListingOutcome outcome : ListingOutcome.values()) {
            assertThat(italian.has(outcome)).as(outcome.name()).isTrue();
        }
    }

    @Test
    void everyManagementMessageReasonHasItsItalianMessage() {
        for (ManagementMessageReason reason : ManagementMessageReason.values()) {
            assertThat(italian.has(reason)).as(reason.name()).isTrue();
        }
    }

    @Test
    void everyManagementMessageMoodHasItsItalianMessage() {
        for (ManagementMessageMood mood : ManagementMessageMood.values()) {
            assertThat(italian.has(mood)).as(mood.name()).isTrue();
        }
    }

    @Test
    void everyRecordKindHasItsItalianMessage() {
        for (RecordKind kind : RecordKind.values()) {
            assertThat(italian.has(kind)).as(kind.name()).isTrue();
        }
    }

    @Test
    void everyRecordGroupHasItsItalianMessage() {
        for (RecordGroup group : RecordGroup.values()) {
            assertThat(italian.has(group)).as(group.name()).isTrue();
        }
    }

    @Test
    void everyMatchCompetitionHasItsItalianMessage() {
        for (MatchCompetition competition : MatchCompetition.values()) {
            assertThat(italian.has(competition)).as(competition.name()).isTrue();
        }
    }

    @Test
    void everyMessageIsFilledWithoutLeavingPlaceholders() {
        for (LeagueText text : LeagueText.values()) {
            assertThat(italian.text(text, SIX_ARGUMENTS)).as(text.name()).doesNotContain("{");
        }
    }

    @Test
    void theMessageFileHasNoKeyBeyondTheTwelveEnums() {
        int expected = LeagueText.values().length + Skill.values().length + TeamTier.values().length
                + Ambition.values().length + LineupNotice.values().length + MovementKind.values().length
                + CupResultKind.values().length + CupRoundName.values().length
                + CupEliminationPlace.values().length + TraitLevel.values().length
                + ApprovalReason.values().length + ApprovalBand.values().length
                + ObjectiveVerdict.values().length + MovementCause.values().length
                + DemandReason.values().length + RenewalOutcome.values().length
                + TalksMood.values().length + TalksOutcome.values().length
                + PurchaseOutcome.values().length + ListingOutcome.values().length
                + ManagementMessageReason.values().length + ManagementMessageMood.values().length
                + MoraleBand.values().length + RecordKind.values().length + RecordGroup.values().length
                + MatchCompetition.values().length;

        assertThat(italian.keys()).hasSize(expected);
    }

    @Test
    void theEconomyTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.MONEY_THOUSANDS, 850)).isEqualTo("850 mila");
        assertThat(italian.text(LeagueText.MONEY_MILLIONS, "12,4")).isEqualTo("12,4 mln");
        assertThat(italian.text(LeagueText.CONTRACT_LINE_MANY_YEARS, "420 mila", 2))
                .isEqualTo("420 mila l'anno, ancora 2 anni");
        assertThat(italian.text(LeagueText.CONTRACT_LINE_ONE_YEAR, "420 mila"))
                .isEqualTo("420 mila l'anno, ancora 1 anno");
        assertThat(italian.text(LeagueText.CONTRACT_MARK)).isEqualTo("C");
        assertThat(italian.text(LeagueText.RENEWAL_BUTTON)).isEqualTo("Firma il rinnovo");
        assertThat(italian.text(LeagueText.FINANCES_TITLE)).isEqualTo("Conti");
        assertThat(italian.text(LeagueText.FINANCES_BAND_HEALTHY)).isEqualTo("Conti in attivo");
        assertThat(italian.text(LeagueText.FINANCES_BAND_LOW)).isEqualTo("Conti bassi");
        assertThat(italian.text(LeagueText.FINANCES_BAND_NEGATIVE)).isEqualTo("Conti in rosso");
        assertThat(italian.text(DemandReason.RISING_TALENT, 8)).isEqualTo("Giovane promessa +8%");
        assertThat(italian.text(DemandReason.LONG_DEAL_DISCOUNT, 4)).isEqualTo("Contratto lungo -4%");
        assertThat(italian.text(ApprovalReason.FINANCES_LOW, 150, 400))
                .isEqualTo("Conti bassi: saldo di 150 mila, soglia di 400 mila");
        assertThat(italian.text(ApprovalReason.FINANCES_NEGATIVE, -120)).isEqualTo("Conti in rosso: saldo di -120 mila");
        assertThat(italian.text(RenewalOutcome.SIGNED)).isEqualTo("Rinnovo firmato");
    }

    @Test
    void theNegotiationTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.NEGOTIATION_TERM_ONE_YEAR, "1104 mila"))
                .isEqualTo("1 anno: 1104 mila");
        assertThat(italian.text(LeagueText.NEGOTIATION_TERM_MANY_YEARS, 2, "1008 mila"))
                .isEqualTo("2 anni: 1008 mila");
        assertThat(italian.text(LeagueText.NEGOTIATION_OFFER_ACCEPT, "1008 mila")).isEqualTo("Accetta: 1008 mila");
        assertThat(italian.text(LeagueText.NEGOTIATION_OFFER_PERCENT, 90, "907 mila"))
                .isEqualTo("Offri 907 mila (90%)");
        assertThat(italian.text(LeagueText.NEGOTIATION_BREAK_LINE, 10)).isEqualTo("Trattativa rotta +10%");
        assertThat(italian.text(LeagueText.NEGOTIATION_REOPEN_AFTER_ROUND, 14))
                .isEqualTo("Trattativa rotta: riapribile dopo la giornata 14");
        assertThat(italian.text(LeagueText.NEGOTIATION_NOT_REOPENABLE_LINE))
                .isEqualTo("Trattativa rotta: non più riapribile in questa stagione");
        assertThat(italian.text(LeagueText.NEGOTIATION_REOPEN_BUTTON)).isEqualTo("Riapri la trattativa");
        assertThat(italian.text(DemandReason.UNWANTED_TERM, 8))
                .isEqualTo("Durata lontana da quella che preferisce +8%");
        assertThat(italian.text(DemandReason.REGULAR_STARTER, 5)).isEqualTo("Ha giocato quasi sempre -5%");
        assertThat(italian.text(DemandReason.LITTLE_PLAYING_TIME, 5))
                .isEqualTo("Ha giocato poco: vuole di più +5%");
        assertThat(italian.text(DemandReason.COMFORTABLE_IN_TEAM, 5)).isEqualTo("Si trova bene in squadra -5%");
        assertThat(italian.text(DemandReason.OUTGROWN_TEAM, 5))
                .isEqualTo("Si sente più forte della squadra +5%");
        assertThat(italian.text(TalksMood.AVAILABLE)).isEqualTo("Disponibile a trattare");
        assertThat(italian.text(TalksMood.IMPATIENT)).isEqualTo("Spazientito");
        assertThat(italian.text(TalksOutcome.REQUEST_LOWERED, "974 mila")).isEqualTo("Il giocatore scende a 974 mila l'anno");
        assertThat(italian.text(TalksOutcome.SIGNED, "957 mila"))
                .isEqualTo("Accordo raggiunto: rinnovo firmato a 957 mila l'anno");
    }

    @Test
    void theMarketTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.MARKET_TITLE)).isEqualTo("Mercato");
        assertThat(italian.text(LeagueText.MARKET_BAND_UP_TO, "250 mila")).isEqualTo("Fino a 250 mila");
        assertThat(italian.text(LeagueText.MARKET_BAND_BETWEEN, "250 mila", "1,0 mln"))
                .isEqualTo("Da 250 mila a 1,0 mln");
        assertThat(italian.text(LeagueText.MARKET_LISTED_LINE_MANY_ROUNDS, 4)).isEqualTo("In vendita da 4 giornate");
        assertThat(italian.text(LeagueText.MARKET_CONTRACT_LINE_MANY_YEARS, "420 mila", 2))
                .isEqualTo("Contratto: 420 mila l'anno per 2 anni");
        assertThat(italian.text(LeagueText.MARKET_BUY_BUTTON)).isEqualTo("Compra");
        assertThat(italian.text(LeagueText.SALE_BUTTON)).isEqualTo("Metti in vendita");
        assertThat(italian.text(LeagueText.SALE_WITHDRAW_BUTTON)).isEqualTo("Ritira dal mercato");
        assertThat(italian.text(MovementCause.TRANSFER_PURCHASE, "Rossi", "Verdi"))
                .isEqualTo("Acquisto di Rossi (Verdi)");
        assertThat(italian.text(MovementCause.TRANSFER_PURCHASE_FREE_AGENT, "Rossi"))
                .isEqualTo("Acquisto di Rossi (svincolato)");
        assertThat(italian.text(MovementCause.TRANSFER_SALE, "Rossi", "Verdi")).isEqualTo("Cessione di Rossi a Verdi");
        assertThat(italian.text(PurchaseOutcome.NOT_ENOUGH_MONEY))
                .isEqualTo("Il saldo non basta per prezzo e stipendio delle giornate rimaste");
        assertThat(italian.text(ListingOutcome.BELOW_ROLE_MINIMUM, "portieri"))
                .isEqualTo("Il reparto portieri scenderebbe sotto il suo minimo");
    }

    @Test
    void theLeadersTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.LEADERS_SCORERS_TITLE)).isEqualTo("Cannonieri");
        assertThat(italian.text(LeagueText.LEADERS_GOALKEEPERS_TITLE)).isEqualTo("Portieri");
        assertThat(italian.text(LeagueText.LEADERS_SCORERS_EMPTY)).isEqualTo("Nessun gol ancora segnato");
        assertThat(italian.text(LeagueText.LEADERS_GOALKEEPERS_EMPTY))
                .isEqualTo("Nessun portiere ancora in classifica");
        assertThat(italian.text(LeagueText.LEADERS_POSITION, 3)).isEqualTo("3°");
        assertThat(italian.text(LeagueText.LEADERS_SCORER_FIGURE, 5, 10)).isEqualTo("5 gol in 10 partite");
        assertThat(italian.text(LeagueText.LEADERS_GOALKEEPER_FIGURE, "0,72"))
                .isEqualTo("0,72 gol subiti ogni 90 minuti");
    }

    @Test
    void theLeagueTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.DIVISION_TITLE, "A")).isEqualTo("Serie A");
        assertThat(italian.text(LeagueText.GROUP_TITLE, "C", 2)).isEqualTo("Serie C - girone 2");
        assertThat(italian.text(LeagueText.ROUND_HEADING, 10)).isEqualTo("Giornata 10");
        assertThat(italian.text(LeagueText.SEASON_OVER_HEADING)).isEqualTo("Fine stagione");
        assertThat(italian.text(LeagueText.NEXT_MATCH_HOME, "Verdi"))
                .isEqualTo("Prossima partita: in casa contro Verdi");
        assertThat(italian.text(LeagueText.NEXT_MATCH_AWAY, "Verdi"))
                .isEqualTo("Prossima partita: in trasferta contro Verdi");
        assertThat(italian.text(LeagueText.FINAL_POSITION, 3, "Serie B"))
                .isEqualTo("Stagione finita: 3° posto in Serie B");
        assertThat(italian.text(LeagueText.COACH_LINE, "Bianchi")).isEqualTo("Allenatore: Bianchi");
    }

    @Test
    void theCupAndMovementTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.CUP_ROUND_HEADING, "Ottavi di finale"))
                .isEqualTo("Coppa: Ottavi di finale");
        assertThat(italian.text(LeagueText.NEXT_CUP_MATCH_HOME, "Verdi"))
                .isEqualTo("Prossima partita (coppa): in casa contro Verdi");
        assertThat(italian.text(LeagueText.NEXT_CUP_MATCH_AWAY, "Verdi"))
                .isEqualTo("Prossima partita (coppa): in trasferta contro Verdi");
        assertThat(italian.text(LeagueText.CUP_IN_PROGRESS)).isEqualTo("Coppa: ancora in gara");
        assertThat(italian.text(CupResultKind.NOT_IN_CUP)).isEmpty();
        assertThat(italian.text(CupResultKind.ELIMINATED, "ai quarti di finale"))
                .isEqualTo("Coppa: eliminata ai quarti di finale");
        assertThat(italian.text(CupResultKind.WINNER)).isEqualTo("Coppa: vincitrice");
        assertThat(italian.text(MovementKind.PROMOTED, "Rossi", "Serie A")).isEqualTo("Rossi sale in Serie A");
        assertThat(italian.text(MovementKind.RELEGATED, "Rossi", "Serie B")).isEqualTo("Rossi scende in Serie B");
        assertThat(italian.text(MovementKind.STAYED, "Rossi", "Serie A")).isEqualTo("Rossi resta in Serie A");
    }

    @Test
    void theSquadAndLineupTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.GOALKEEPERS_TITLE)).isEqualTo("Portieri");
        assertThat(italian.text(LeagueText.DEFENDERS_TITLE)).isEqualTo("Difensori");
        assertThat(italian.text(LeagueText.MIDFIELDERS_TITLE)).isEqualTo("Centrocampisti");
        assertThat(italian.text(LeagueText.FORWARDS_TITLE)).isEqualTo("Attaccanti");
        assertThat(italian.text(LeagueText.YOUTH_STATUS)).isEqualTo("Primavera");
        assertThat(italian.text(LeagueText.UNAVAILABLE_STATUS)).isEqualTo("indisponibile");
        assertThat(italian.text(LeagueText.INJURED_ONE_ROUND, 1)).isEqualTo("infortunato: 1 giornata");
        assertThat(italian.text(LeagueText.INJURED_MANY_ROUNDS, 3)).isEqualTo("infortunato: 3 giornate");
        assertThat(italian.text(LeagueText.SUSPENDED_ONE_ROUND, 1)).isEqualTo("squalificato: 1 giornata");
        assertThat(italian.text(LeagueText.SUSPENDED_MANY_ROUNDS, 2)).isEqualTo("squalificato: 2 giornate");
        assertThat(italian.text(LeagueText.LETTER_BUTTON, "D", 4, 3)).isEqualTo("D 4/3");
        assertThat(italian.text(LeagueText.LINEUP_READY_LINE, "4-4-2")).isEqualTo("Formazione: 4-4-2");
        assertThat(italian.text(LeagueText.LINEUP_INCOMPLETE_LINE)).isEqualTo("Formazione da completare");
        assertThat(italian.text(LeagueText.LINEUP_UNAVAILABLE_PLAYERS_LINE))
                .isEqualTo("Correggi la formazione");
        assertThat(italian.text(LineupNotice.NONE)).isEmpty();
        assertThat(italian.text(LineupNotice.LINEUP_FULL))
                .isEqualTo("Formazione completa: tutti i posti sono già assegnati");
        assertThat(italian.text(LineupNotice.PLAYER_UNAVAILABLE)).isEqualTo("Il giocatore non è disponibile");
        assertThat(italian.text(LineupNotice.LETTER_EXHAUSTED))
                .isEqualTo("Tutti i posti di questa lettera sono già assegnati");
    }

    @Test
    void theSkillLabelsAndTitlesAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.KEY_SKILLS_TITLE)).isEqualTo("Chiave per il ruolo");
        assertThat(italian.text(LeagueText.OTHER_SKILLS_TITLE)).isEqualTo("Altre abilità");
        assertThat(italian.text(Skill.PASSING)).isEqualTo("Passaggi");
        assertThat(italian.text(Skill.DRIBBLING)).isEqualTo("Dribbling");
        assertThat(italian.text(Skill.SHOOTING)).isEqualTo("Tiro");
        assertThat(italian.text(Skill.TACKLING)).isEqualTo("Contrasto");
        assertThat(italian.text(Skill.POSITIONING)).isEqualTo("Piazzamento");
        assertThat(italian.text(Skill.PACE)).isEqualTo("Velocità");
        assertThat(italian.text(Skill.AERIAL)).isEqualTo("Gioco aereo");
        assertThat(italian.text(Skill.GOALKEEPING)).isEqualTo("Parate");
        assertThat(italian.text(Skill.STAMINA)).isEqualTo("Resistenza");
    }

    @Test
    void theRatingTraitAndEvolutionTextsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(LeagueText.RATING_LINE_ONE_MATCH, 6, 4, 1)).isEqualTo("Pagella media 6,4 in 1 partita");
        assertThat(italian.text(LeagueText.RATING_LINE_MANY_MATCHES, 6, 4, 12))
                .isEqualTo("Pagella media 6,4 in 12 partite");
        assertThat(italian.text(LeagueText.NO_RATING_LINE)).isEqualTo("Nessuna pagella");
        assertThat(italian.text(LeagueText.GROWTH_LINE, "alto")).isEqualTo("Talento: alto");
        assertThat(italian.text(LeagueText.RESILIENCE_LINE, "medio")).isEqualTo("Resilienza: medio");
        assertThat(italian.text(TraitLevel.LOW)).isEqualTo("basso");
        assertThat(italian.text(TraitLevel.MEDIUM)).isEqualTo("medio");
        assertThat(italian.text(TraitLevel.HIGH)).isEqualTo("alto");
        assertThat(italian.text(LeagueText.EVOLUTION_TITLE)).isEqualTo("Evoluzione della rosa");
        assertThat(italian.text(LeagueText.EVOLUTION_STARS_GAINED_TITLE)).isEqualTo("Chi ha guadagnato una stella");
        assertThat(italian.text(LeagueText.EVOLUTION_STARS_LOST_TITLE)).isEqualTo("Chi ha perso una stella");
        assertThat(italian.text(LeagueText.EVOLUTION_AVERAGE_CHANGED_TITLE)).isEqualTo("Chi è cambiato nella media");
        assertThat(italian.text(LeagueText.EVOLUTION_UNCHANGED_ONE)).isEqualTo("Un altro giocatore senza variazioni");
        assertThat(italian.text(LeagueText.EVOLUTION_UNCHANGED_MANY, 5)).isEqualTo("Altri 5 giocatori senza variazioni");
        assertThat(italian.text(LeagueText.EVOLUTION_RETIRED_TITLE)).isEqualTo("Ritirati");
        assertThat(italian.text(LeagueText.EVOLUTION_ARRIVED_TITLE)).isEqualTo("Nuovi arrivati");
        assertThat(italian.text(LeagueText.AGE_CHANGE, 31, 32)).isEqualTo("età 31 → 32");
        assertThat(italian.text(LeagueText.AVERAGE_CHANGE, 62, 63, "+1")).isEqualTo("media 62 → 63 (+1)");
        assertThat(italian.text(LeagueText.CAUSE_LINE, "-1", "0", "0", "+1"))
                .isEqualTo("età: fisico -1, tecnico 0, esperienza 0; pagelle +1");
        assertThat(italian.text(LeagueText.RETIRED_LINE, "Rossi", "difensore", 35))
                .isEqualTo("Rossi, difensore, 35 anni");
        assertThat(italian.text(LeagueText.ARRIVED_STARS, 2)).isEqualTo("Stelle: 2");
        assertThat(italian.text(LeagueText.VARIATION_INCREASE, 2)).isEqualTo("+2");
    }

    @Test
    void theTierAndAmbitionLabelsAreTheOnesOfTheSpecification() {
        assertThat(italian.text(TeamTier.STRONG)).isEqualTo("forte");
        assertThat(italian.text(TeamTier.MEDIUM)).isEqualTo("media");
        assertThat(italian.text(TeamTier.WEAK)).isEqualTo("debole");
        assertThat(italian.text(Ambition.TITLE)).isEqualTo("lotta per il titolo");
        assertThat(italian.text(Ambition.HIGH_TABLE)).isEqualTo("punta all'alta classifica");
        assertThat(italian.text(Ambition.MID_TABLE)).isEqualTo("punta a una posizione di metà classifica");
        assertThat(italian.text(Ambition.SURVIVAL)).isEqualTo("lotta per la salvezza");
    }

    @Test
    void aMissingMessageFileIsReportedWithItsName() {
        assertThatIllegalStateException()
                .isThrownBy(() -> LeagueMessages.italian("/league/message/missing_it.properties"))
                .withMessageContaining("/league/message/missing_it.properties");
    }
}
