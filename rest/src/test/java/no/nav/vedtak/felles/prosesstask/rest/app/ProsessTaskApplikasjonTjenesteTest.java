package no.nav.vedtak.felles.prosesstask.rest.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import no.nav.vedtak.felles.prosesstask.api.CommonTaskProperties;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.felles.prosesstask.rest.dto.ProsessTaskOpprettInputDto;
import no.nav.vedtak.felles.prosesstask.rest.dto.SokeFilterDto;

@ExtendWith(MockitoExtension.class)
class ProsessTaskApplikasjonTjenesteTest {

    private static final String TASK_TYPE_NAME = "random-string-uten-mening";
    private static final TaskType TASK_TYPE = new TaskType(TASK_TYPE_NAME);

    @Mock
    private ProsessTaskTjeneste tjenesteMock;

    private ProsessTaskApplikasjonTjeneste prosessTaskApplikasjonTjeneste;

    @BeforeEach
    void setUp() {
        prosessTaskApplikasjonTjeneste = new ProsessTaskApplikasjonTjeneste(tjenesteMock);
    }

    @Test
    void skal_tvinge_restart_når_prosesstask_har_feilet_maks() {
        var taskId = 10L;
        var taskStatus = ProsessTaskStatus.FEILET;
        when(tjenesteMock.hent(taskId)).thenReturn(lagMedStatusPlussParameters(Map.of()));

        var restartResultatDto = prosessTaskApplikasjonTjeneste.flaggProsessTaskForRestart(taskId, taskStatus);

        verify(tjenesteMock).setProsessTaskKlar(taskId);

        assertThat(restartResultatDto.prosessTaskId()).isEqualTo(taskId);
        assertThat(restartResultatDto.prosessTaskStatus()).isEqualTo(ProsessTaskStatus.KLAR);
    }

    @Test
    void skal_returnere_tre_restartet_prosesstask() {
        when(tjenesteMock.restartAlleFeiledeTasks()).thenReturn(3);

        var result = prosessTaskApplikasjonTjeneste.flaggAlleFeileteProsessTasksForRestart();

        assertThat(result.antall()).isEqualTo(3);
        verify(tjenesteMock).restartAlleFeiledeTasks();
    }

    @Test
    void skal_filtrere_ut_prosesstask_med_status_feilet() {
        final Long taskId = 10L;
        var uuid = UUID.randomUUID();
        var parameters = Map.of(CommonTaskProperties.AKTØR_ID, "1111111111111", "behandlingUUId", uuid.toString(), "localProp",
            String.valueOf(123L));
        when(tjenesteMock.finn(anyLong())).thenReturn(Optional.of(lagMedStatusPlussParameters(parameters)));

        var result = prosessTaskApplikasjonTjeneste.finnFeiletProsessTask(taskId);

        verify(tjenesteMock).finn(taskId);
        assertThat(result).isPresent();

        var prosessTaskDataDto = result.get().prosessTaskDataDto();
        assertThat(prosessTaskDataDto.status()).isEqualTo(ProsessTaskStatus.FEILET.name());
        assertThat(prosessTaskDataDto.opprettetTid()).isNotNull();
        assertThat(prosessTaskDataDto.taskParametre().stringPropertyNames()).hasSize(1);
        assertThat(prosessTaskDataDto.taskParametre().getProperty("behandlingUUId")).isEqualTo(uuid.toString());
    }

    @Test
    void skal_returnere_null_hvis_prosesstask_har_status_ulik_feilet() {
        final Long taskId = 10L;
        when(tjenesteMock.finn(anyLong())).thenReturn(Optional.of(lagMedStatus()));
        var result = prosessTaskApplikasjonTjeneste.finnFeiletProsessTask(taskId).orElse(null);

        verify(tjenesteMock, times(1)).finn(taskId);
        assertThat(result).isNull();
    }

    @Test
    void finn_alle_uten_status_oppgitt() {
        when(tjenesteMock.finnAktive(any(ProsessTaskStatus[].class))).thenReturn(List.of(ProsessTaskData.forTaskType(TASK_TYPE)));

        var resultat = prosessTaskApplikasjonTjeneste.finnAlle(List.of());

        verify(tjenesteMock).finnAktive(ProsessTaskStatus.KLAR, ProsessTaskStatus.VENTER_SVAR);
        assertThat(resultat).isNotEmpty().hasSize(1);
        assertThat(resultat.getFirst().taskType()).isEqualTo(TASK_TYPE_NAME);
    }

    @Test
    void finn_alle_med_parameter_tekst() {
        var søkeTekst = "haha";
        when(tjenesteMock.finnAlleMedParameterTekst(eq(søkeTekst), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(ProsessTaskData.forTaskType(TASK_TYPE)));

        var søkeFilterDto = new SokeFilterDto(søkeTekst, null, null);
        var resultat = prosessTaskApplikasjonTjeneste.søk(søkeFilterDto);

        verify(tjenesteMock).finnAlleMedParameterTekst(eq(søkeTekst), any(LocalDate.class), any(LocalDate.class));
        assertThat(resultat).isNotEmpty().hasSize(1);
        assertThat(resultat.getFirst().taskType()).isEqualTo(TASK_TYPE_NAME);
    }

    @Test
    void set_prosess_task_ferdig() {
        var prosessTaskId = 10L;
        var status = ProsessTaskStatus.KLAR;
        when(tjenesteMock.hent(prosessTaskId)).thenReturn(lagMedStatus());
        prosessTaskApplikasjonTjeneste.setProsessTaskFerdig(prosessTaskId, status);
        verify(tjenesteMock).setProsessTaskFerdig(prosessTaskId);
    }

    @Test
    void opprett_prosess_task() {
        var input = new ProsessTaskOpprettInputDto(TASK_TYPE_NAME, Map.of());

        var prosessTaskDataDto = prosessTaskApplikasjonTjeneste.opprettTask(input);

        verify(tjenesteMock).valider(any(TaskType.class));
        verify(tjenesteMock).lagre(any(ProsessTaskData.class));
        assertThat(prosessTaskDataDto.taskType()).isEqualTo(TASK_TYPE_NAME);
    }

    private ProsessTaskData lagMedStatus() {
        var prosessTaskData = ProsessTaskData.forTaskType(TASK_TYPE);
        prosessTaskData.setStatus(ProsessTaskStatus.KLAR);
        prosessTaskData.setAntallFeiledeForsøk(0);
        return prosessTaskData;
    }

    private ProsessTaskData lagMedStatusPlussParameters(Map<String, String> parameters) {
        var prosessTaskData = ProsessTaskData.forTaskType(TASK_TYPE);
        prosessTaskData.setStatus(ProsessTaskStatus.FEILET);
        prosessTaskData.setAntallFeiledeForsøk(0);
        prosessTaskData.setOpprettetTid(LocalDateTime.now());
        parameters.forEach(prosessTaskData::setProperty);
        return prosessTaskData;
    }
}
