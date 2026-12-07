package no.nav.vedtak.felles.prosesstask.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProsessTaskDataTest {

    private static final TaskType ORIGINALTYPE = new TaskType("ORIGINALTYPE");

    private ProsessTaskData original;

    @ProsessTask(value = "test.prioritert", prioritet = 2)
    private static class PrioritertTask implements ProsessTaskHandler {
        @Override
        public void doTask(ProsessTaskData prosessTaskData) {
            // test
        }
    }

    @ProsessTask("test.vanlig")
    private static class VanligTask implements ProsessTaskHandler {
        @Override
        public void doTask(ProsessTaskData prosessTaskData) {
            // test
        }
    }

    private static class UannotertTask implements ProsessTaskHandler {
        @Override
        public void doTask(ProsessTaskData prosessTaskData) {
            // test
        }
    }

    @BeforeEach
    void oppsett() {
        original = new ProsessTaskData(ORIGINALTYPE);
    }

    @Test
    void testVenterIkkePåHendelse() {
        var venterPå = original.getVentetHendelse();
        assertThat(venterPå).isEmpty();
    }

    @Test
    void taskAnnotering_leser_metadata_og_feiler_uten_annotering() {
        var prioritert = TaskAnnotering.forProsessTask(PrioritertTask.class);
        assertThat(prioritert.taskType()).isEqualTo(new TaskType("test.prioritert"));
        assertThat(prioritert.prioritet()).isEqualTo(2);

        var vanlig = TaskAnnotering.forProsessTask(VanligTask.class);
        assertThat(vanlig.prioritet()).isEqualTo(1);

        assertThatThrownBy(() -> TaskAnnotering.forProsessTask(UannotertTask.class))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void setKorrelertGruppeRekkefølge_prefikser_gruppe_og_validerer_nøkkel() {
        var korrelert = ProsessTaskData.forProsessTask(VanligTask.class);
        korrelert.setKorrelertGruppeRekkefølge("12345");
        var korrelertGruppe = new ProsessTaskGruppe(korrelert);
        assertThat(korrelertGruppe.getTasks().getFirst().task().getGruppe()).startsWith("Z12345Z");
        assertThat(korrelertGruppe.getTasks().getFirst().task().getSekvens()).isEqualTo(1L);

        var vanlig = ProsessTaskData.forProsessTask(VanligTask.class);
        vanlig.setSaksnummer("12345");
        var vanligGruppe = new ProsessTaskGruppe(vanlig);
        assertThat(vanligGruppe.getTasks().getFirst().task().getGruppe()).doesNotStartWith("Z");

        var task = ProsessTaskData.forProsessTask(VanligTask.class);
        assertThatThrownBy(() -> task.setKorrelertGruppeRekkefølge("ugyldig#nøkkel"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void eksplisitt_forKorrelertGruppeRekkefølge_validerer_nøkkel_og_prefikser_gruppe() {
        var gruppe = ProsessTaskGruppe.forKorrelertGruppeRekkefølge("12345");
        gruppe.addNesteSekvensiell(ProsessTaskData.forProsessTask(VanligTask.class));
        assertThat(gruppe.getTasks().getFirst().task().getGruppe()).startsWith("Z12345Z");

        assertThatThrownBy(() -> ProsessTaskGruppe.forKorrelertGruppeRekkefølge("ugyldig#nøkkel"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProsessTaskGruppe.forKorrelertGruppeRekkefølge("12_3"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProsessTaskGruppe.forKorrelertGruppeRekkefølge("12:3"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fraLagret_kopierer_alle_felter_uten_å_dele_properties_referanse() {
        var nå = LocalDateTime.now();
        var kilde = ProsessTaskData.forProsessTask(PrioritertTask.class);
        kilde.setId(42L);
        kilde.setStatus(ProsessTaskStatus.FEILET);
        kilde.setGruppe("gruppe-1");
        kilde.setSekvens(3L);
        kilde.setPayload("{\"a\":1}");
        kilde.setProperty("ekstra", "verdi");
        kilde.setProperty(CommonTaskProperties.HENDELSE, "EVENT_X");
        kilde.setAntallFeiledeForsøk(2);
        kilde.setSisteFeil("feiltekst");
        kilde.setSisteFeilKode("FEIL-1");
        kilde.setSisteKjøringServerProsess("srv-1");
        kilde.setSistKjørt(nå.minusMinutes(5));
        kilde.setNesteKjøringEtter(nå.plusMinutes(5));
        kilde.setOpprettetTid(nå.minusHours(1));

        var kopi = ProsessTaskData.fraLagret(kilde);

        assertThat(kopi.getId()).isEqualTo(42L);
        assertThat(kopi.taskType()).isEqualTo(new TaskType("test.prioritert"));
        assertThat(kopi.getPrioritet()).isEqualTo(2);
        assertThat(kopi.getStatus()).isEqualTo(ProsessTaskStatus.FEILET);
        assertThat(kopi.getGruppe()).isEqualTo("gruppe-1");
        assertThat(kopi.getSekvens()).isEqualTo(3L);
        assertThat(kopi.getPayloadAsString()).isEqualTo("{\"a\":1}");
        assertThat(kopi.getPropertyValue("ekstra")).isEqualTo("verdi");
        assertThat(kopi.getVentetHendelse()).contains("EVENT_X");
        assertThat(kopi.getAntallFeiledeForsøk()).isEqualTo(2);
        assertThat(kopi.getSisteFeil()).isEqualTo("feiltekst");
        assertThat(kopi.getSisteFeilKode()).isEqualTo("FEIL-1");
        assertThat(kopi.getSisteKjøringServerProsess()).isEqualTo("srv-1");
        assertThat(kopi.getSistKjørt()).isEqualTo(nå.minusMinutes(5));
        assertThat(kopi.getNesteKjøringEtter()).isEqualTo(nå.plusMinutes(5));
        assertThat(kopi.getOpprettetTid()).isEqualTo(nå.minusHours(1));

        kopi.setProperty("ekstra", "endret");
        assertThat(kilde.getPropertyValue("ekstra")).isEqualTo("verdi");
    }

    @Test
    void builder_kopierer_data_uten_hendelse_og_beholder_målets_taskType_og_prioritet() {
        var kilde = ProsessTaskData.forProsessTask(VanligTask.class);
        kilde.setId(99L);
        kilde.setStatus(ProsessTaskStatus.VENTER_SVAR);
        kilde.setGruppe("gruppe-kilde");
        kilde.setSekvens(5L);
        kilde.setBehandling("12345", 10L);
        kilde.setProperty(CommonTaskProperties.HENDELSE, "VENTER_PÅ_NOE");
        kilde.setPayload("payload-data");

        var ny = ProsessTaskDataBuilder.forProsessTask(PrioritertTask.class, kilde)
            .medProperty("nyKey", "nyVerdi")
            .build();

        assertThat(ny.taskType()).isEqualTo(new TaskType("test.prioritert"));
        assertThat(ny.getPrioritet()).isEqualTo(2);
        assertThat(ny.getId()).isNull();
        assertThat(ny.getStatus()).isEqualTo(ProsessTaskStatus.KLAR);
        assertThat(ny.getGruppe()).isNull();
        assertThat(ny.getSekvens()).isNull();
        assertThat(ny.getSaksnummer()).isEqualTo("12345");
        assertThat(ny.getBehandlingIdAsLong()).isEqualTo(10L);
        assertThat(ny.getPropertyValue("nyKey")).isEqualTo("nyVerdi");
        assertThat(ny.getVentetHendelse()).isEmpty();
        assertThat(ny.getPayloadAsString()).isEqualTo("payload-data");
    }

    @Test
    void builder_spawnSammeSteg_og_spawnNesteSteg_arver_data_og_gruppe_sekvens() {
        var kilde = ProsessTaskData.forProsessTask(VanligTask.class);
        kilde.setId(100L);
        kilde.setStatus(ProsessTaskStatus.KJOERT);
        kilde.setGruppe("Z12345Zabc");
        kilde.setSekvens(4L);
        kilde.setSaksnummer("12345");
        kilde.setProperty(CommonTaskProperties.HENDELSE, "IGNORES");
        kilde.setPayload("p");

        var samme = ProsessTaskDataBuilder.spawnSammeSteg(PrioritertTask.class, kilde)
            .medProperty("sub", "1")
            .build();
        assertThat(samme.getId()).isNull();
        assertThat(samme.getStatus()).isEqualTo(ProsessTaskStatus.KLAR);
        assertThat(samme.taskType()).isEqualTo(new TaskType("test.prioritert"));
        assertThat(samme.getPrioritet()).isEqualTo(2);
        assertThat(samme.getGruppe()).isEqualTo("Z12345Zabc");
        assertThat(samme.getSekvens()).isEqualTo(4L);
        assertThat(samme.getSaksnummer()).isEqualTo("12345");
        assertThat(samme.getPropertyValue("sub")).isEqualTo("1");
        assertThat(samme.getVentetHendelse()).isEmpty();
        assertThat(samme.getPayloadAsString()).isEqualTo("p");

        var neste = ProsessTaskDataBuilder.spawnNesteSteg(PrioritertTask.class, kilde).build();
        assertThat(neste.getGruppe()).isEqualTo("Z12345Zabc");
        assertThat(neste.getSekvens()).isEqualTo(5L);
        assertThat(neste.getSaksnummer()).isEqualTo("12345");
        assertThat(neste.getVentetHendelse()).isEmpty();
    }

    @Test
    void builder_støtter_domene_og_rekkefølge_metoder() {
        var uuid = UUID.randomUUID();
        var korrelert = ProsessTaskDataBuilder.forProsessTask(VanligTask.class)
            .medBehandling("555", uuid, 7L)
            .medKorrelertGruppeRekkefølge("555")
            .build();
        assertThat(korrelert.getSaksnummer()).isEqualTo("555");
        assertThat(korrelert.getBehandlingUuid()).isEqualTo(uuid);
        assertThat(korrelert.getBehandlingIdAsLong()).isEqualTo(7L);
        assertThat(korrelert.getGruppe()).startsWith("Z555Z");

        var utenRekkefølge = ProsessTaskDataBuilder.forProsessTask(PrioritertTask.class)
            .medUtenRekkefølge()
            .build();
        assertThat(utenRekkefølge.getGruppe()).isEqualTo("test.prioritert");
    }

}
