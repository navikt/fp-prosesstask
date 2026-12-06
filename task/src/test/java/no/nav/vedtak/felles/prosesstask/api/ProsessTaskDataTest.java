package no.nav.vedtak.felles.prosesstask.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        }
    }

    @ProsessTask("test.vanlig")
    private static class VanligTask implements ProsessTaskHandler {
        @Override
        public void doTask(ProsessTaskData prosessTaskData) {
        }
    }

    private static class UannotertTask implements ProsessTaskHandler {
        @Override
        public void doTask(ProsessTaskData prosessTaskData) {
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

        assertThatThrownBy(() -> ProsessTaskData.forProsessTask(VanligTask.class).setKorrelertGruppeRekkefølge("ugyldig#nøkkel"))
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

}
