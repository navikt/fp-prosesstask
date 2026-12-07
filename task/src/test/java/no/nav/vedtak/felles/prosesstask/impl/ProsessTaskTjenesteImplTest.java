package no.nav.vedtak.felles.prosesstask.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import no.nav.vedtak.exception.TekniskException;
import no.nav.vedtak.felles.prosesstask.api.ProsessTask;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskDataBuilder;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskGruppe;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskHandler;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskAnnotering;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.felles.testutilities.cdi.CdiAwareExtension;

@ExtendWith(CdiAwareExtension.class)
class ProsessTaskTjenesteImplTest {

    private static final String TASK_TYPE_NAME_OPPR = "random-string-opprett";

    private ProsessTaskRepository prosessTaskRepositoryMock;

    private ProsessTaskTjeneste prosessTaskTjeneste;

    @ProsessTask(value = TASK_TYPE_NAME_OPPR, prioritet = 3)
    private static class DummyHandlerOpprett implements ProsessTaskHandler {
        @Override
        public void doTask(ProsessTaskData prosessTaskData) {
            //
        }
    }

    @BeforeEach
    void setUp()  {
        prosessTaskRepositoryMock = mock(ProsessTaskRepository.class);
        prosessTaskTjeneste = new ProsessTaskTjenesteImpl(prosessTaskRepositoryMock);
    }

    @Test
    void skal_opprette_task() {
        var ptd = ProsessTaskDataBuilder.forProsessTask(DummyHandlerOpprett.class)
                .build();
        var annotering = TaskAnnotering.forProsessTask(DummyHandlerOpprett.class);

        assertThat(ptd.getPrioritet()).isEqualTo(annotering.prioritet());

        prosessTaskTjeneste.valider(ptd.taskType());
        prosessTaskTjeneste.lagre(ptd);

        var argumentCaptor = ArgumentCaptor.forClass(ProsessTaskGruppe.class);
        verify(prosessTaskRepositoryMock).lagre(argumentCaptor.capture());

        var dataTilPersistering = argumentCaptor.getValue();

        verify(prosessTaskRepositoryMock, times(1)).lagre(any(ProsessTaskGruppe.class));
        assertThat(dataTilPersistering.getTasks().get(0).task().taskType()).isEqualTo(annotering.taskType());
        assertThat(dataTilPersistering.getTasks().get(0).task().getPrioritet()).isEqualTo(annotering.prioritet());
    }

    @Test
    void skal_feile_ved_manglende_implementasjon() {
        var ptd = ProsessTaskDataBuilder.forTaskType(new TaskType("abc"))
            .medProperty("ikkepaakrevd", "Verdi")
            .build();

        var message = Assertions.assertThrows(TekniskException.class, () -> {
            prosessTaskTjeneste.valider(ptd.taskType());
        });
        verifyNoInteractions(prosessTaskRepositoryMock);
        assertThat(message).hasMessageContaining(ProsessTaskTjenesteImpl.MANGLER_IMPL).hasMessageContaining("abc");
    }

}
