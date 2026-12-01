package no.nav.vedtak.felles.prosesstask.rest.app;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.felles.prosesstask.rest.dto.FeiletProsessTaskDataDto;
import no.nav.vedtak.felles.prosesstask.rest.dto.ProsessTaskDataDto;
import no.nav.vedtak.felles.prosesstask.rest.dto.ProsessTaskDataKonverter;
import no.nav.vedtak.felles.prosesstask.rest.dto.ProsessTaskOpprettInputDto;
import no.nav.vedtak.felles.prosesstask.rest.dto.ProsessTaskRestartResultatDto;
import no.nav.vedtak.felles.prosesstask.rest.dto.ProsessTaskRetryAllResultatDto;
import no.nav.vedtak.felles.prosesstask.rest.dto.SokeFilterDto;

@Dependent
public class ProsessTaskApplikasjonTjeneste {

    private ProsessTaskTjeneste prosessTaskTjeneste;

    ProsessTaskApplikasjonTjeneste() {
        // CDI
    }

    @Inject
    public ProsessTaskApplikasjonTjeneste(ProsessTaskTjeneste prosessTaskTjeneste) {
        this.prosessTaskTjeneste = prosessTaskTjeneste;
    }

    public List<ProsessTaskDataDto> finnAlle(List<ProsessTaskStatus> statuser) {
        var brukStatuser = new ArrayList<>(statuser);

        // Hvis ikke spesifisert, søkes det default bare på ProsessTaskStatus.KLAR og ProsessTaskStatus.VENTER_SVAR
        if (brukStatuser.isEmpty()) {
            brukStatuser.add(ProsessTaskStatus.KLAR);
            brukStatuser.add(ProsessTaskStatus.VENTER_SVAR);
        }
        var prosessTaskData = prosessTaskTjeneste.finnAktive(brukStatuser.toArray(ProsessTaskStatus[]::new));
        return prosessTaskData.stream().map(ProsessTaskDataKonverter::tilProsessTaskDataDto).toList();
    }

    public List<ProsessTaskDataDto> søk(SokeFilterDto sokeFilterDto) {

        var prosessTaskData = prosessTaskTjeneste.finnAlleMedParameterTekst(sokeFilterDto.tekst(),
                sokeFilterDto.opprettetFraOgMed(), sokeFilterDto.opprettetTilOgMed());
        return prosessTaskData.stream().map(ProsessTaskDataKonverter::tilProsessTaskDataDto).toList();
    }

    public Optional<FeiletProsessTaskDataDto> finnFeiletProsessTask(Long prosessTaskId) {
        return prosessTaskTjeneste.finn(prosessTaskId)
            .filter(task -> ProsessTaskStatus.FEILET.equals(task.getStatus()))
            .map(ProsessTaskDataKonverter::tilFeiletProsessTaskDataDto);
    }

    public void setProsessTaskFerdig(Long prosessTaskId, ProsessTaskStatus status) {
        var task = prosessTaskTjeneste.hent(prosessTaskId);
        if (task.getStatus().erKjørt() || !task.getStatus().equals(status)) {
            throw new IllegalStateException(String.format("Prosesstasken %s har ikke status %s og kan ikke settes FERDIG", prosessTaskId, status));
        }
        prosessTaskTjeneste.setProsessTaskFerdig(prosessTaskId);
    }

    public ProsessTaskRestartResultatDto flaggProsessTaskForRestart(Long prosessTaskId, ProsessTaskStatus status) {
        var task = prosessTaskTjeneste.hent(prosessTaskId);
        if (task.getStatus().erKjørt() || !task.getStatus().equals(status)) {
            throw new IllegalStateException(String.format("Prosesstasken %s har ikke status %s og kan ikke restartes", prosessTaskId, status));
        }
        prosessTaskTjeneste.setProsessTaskKlar(prosessTaskId);

        return new ProsessTaskRestartResultatDto(prosessTaskId, ProsessTaskStatus.KLAR, LocalDateTime.now());
    }

    public ProsessTaskRetryAllResultatDto flaggAlleFeileteProsessTasksForRestart() {
        return new ProsessTaskRetryAllResultatDto(prosessTaskTjeneste.restartAlleFeiledeTasks());
    }

    public ProsessTaskDataDto opprettTask(ProsessTaskOpprettInputDto inputDto) {
        var sanitizedTaskType = inputDto.taskType().replace("\n", "").replace("\r", "").trim();
        var taskType = new TaskType(sanitizedTaskType);
        prosessTaskTjeneste.valider(taskType);
        var taskData = ProsessTaskData.forTaskType(taskType);
        var properties = new Properties();
        properties.putAll(inputDto.taskParametre());
        taskData.setProperties(properties);
        prosessTaskTjeneste.lagre(taskData);

        return ProsessTaskDataKonverter.tilProsessTaskDataDto(taskData);
    }

}
