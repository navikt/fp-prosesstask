package no.nav.vedtak.felles.prosesstask.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.InjectionException;
import jakarta.inject.Inject;
import no.nav.vedtak.exception.TekniskException;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskGruppe;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskType;

/**
 * Implementasjon av repository som er tilgjengelig for å lagre og opprette nye tasks.
 */
@ApplicationScoped
public class ProsessTaskTjenesteImpl implements ProsessTaskTjeneste {

    public static final String MANGLER_IMPL = "PT-492729";

    private static final Set<ProsessTaskStatus> AKTIVE_STATUS = Arrays.stream(ProsessTaskStatus.values())
        .filter(ProsessTaskStatus::erIkkeKjørt)
        .collect(java.util.stream.Collectors.toSet());

    private ProsessTaskRepository prosessTaskRepository;

    ProsessTaskTjenesteImpl() {
        // for CDI proxying
    }

    @Inject
    public ProsessTaskTjenesteImpl(ProsessTaskRepository prosessTaskRepository) {
        this.prosessTaskRepository = prosessTaskRepository;
    }

    @Override
    public String lagre(ProsessTaskGruppe sammensattTask) {
        return prosessTaskRepository.lagre(sammensattTask);
    }

    @Override
    public String lagre(ProsessTaskData task) {
        // prosesserer enkelt task som en gruppe av 1
        var gruppe = new ProsessTaskGruppe(task);
        return prosessTaskRepository.lagre(gruppe);
    }

    @Override
    public void valider(TaskType taskType) {
        try (var ref = ProsessTaskHandlerRef.lookup(taskType)) {
            ref.getHandlerClass();
        } catch (InjectionException _) {
            throw new TekniskException(MANGLER_IMPL, "Finner ikke gyldig (entydig) implementasjon av " + taskType);
        }
    }

    @Override
    public Optional<ProsessTaskData> finn(Long prosessTaskId) {
        return prosessTaskRepository.finn(prosessTaskId);
    }

    @Override
    public ProsessTaskData hent(Long prosessTaskId) {
        return prosessTaskRepository.hent(prosessTaskId);
    }

    @Override
    public List<ProsessTaskData> finnAlleMedParameterTekst(String tekst, LocalDate fom, LocalDate tom) {
        return prosessTaskRepository.finnAlleForAngittSøk(tekst, fom, tom);
    }


    @Override
    public List<ProsessTaskData> finnAktive() {
        return prosessTaskRepository.finnAktive(AKTIVE_STATUS);
    }


    @Override
    public List<ProsessTaskData> finnAktive(ProsessTaskStatus... status) {
        var statusListe = Arrays.stream(status).filter(AKTIVE_STATUS::contains).toList();
        return prosessTaskRepository.finnAktive(statusListe);
    }

    @Override
    public List<ProsessTaskData> finnAktiveForGruppe(String gruppe) {
        return prosessTaskRepository.finnAktiveForGruppe(gruppe);
    }

    @Override
    public List<ProsessTaskData> finnAktiveForTaskType(TaskType taskType) {
        return prosessTaskRepository.finnAktiveForTaskType(taskType, AKTIVE_STATUS);
    }

    @Override
    public List<ProsessTaskData> finnAktiveForTaskType(TaskType taskType, ProsessTaskStatus... status) {
        var statusListe = Arrays.stream(status).filter(AKTIVE_STATUS::contains).toList();
        return prosessTaskRepository.finnAktiveForTaskType(taskType, statusListe);
    }

    @Override
    public List<ProsessTaskData> finnAktiveForProperty(String nøkkel, String verdi) {
        return prosessTaskRepository.finnAktiveForProperty(nøkkel, verdi, AKTIVE_STATUS);
    }

    @Override
    public List<ProsessTaskData> finnAktiveForProperty(String nøkkel, String verdi, ProsessTaskStatus... status) {
        var statusListe = Arrays.stream(status).filter(AKTIVE_STATUS::contains).toList();
        return prosessTaskRepository.finnAktiveForProperty(nøkkel, verdi, statusListe);
    }

    @Override
    public List<ProsessTaskData> finnAktiveKorrelerte(String nøkkel) {
        return prosessTaskRepository.finnAktiveKorrelerte(nøkkel, AKTIVE_STATUS);
    }

    @Override
    public List<ProsessTaskData> finnAktiveKorrelerte(String nøkkel, ProsessTaskStatus... status) {
        var statusListe = Arrays.stream(status).filter(AKTIVE_STATUS::contains).toList();
        return prosessTaskRepository.finnAktiveKorrelerte(nøkkel, statusListe);
    }

    @Override
    public void setProsessTaskFerdig(Long prosessTaskId) {
        prosessTaskRepository.setProsessTaskFerdig(prosessTaskId);
    }

    @Override
    public void setProsessTaskKlar(Long prosessTaskId) {
        prosessTaskRepository.setProsessTaskKlar(prosessTaskId);
    }

    @Override
    public void venterHendelse(Long prosessTaskId, String hendelse) {
        if (hendelse == null || hendelse.isBlank()) {
            throw new IllegalArgumentException("Hendelse må være satt");
        }
        prosessTaskRepository.venterHendelse(prosessTaskId, hendelse);
    }

    @Override
    public void mottaHendelse(Long prosessTaskId, String hendelse, Properties properties) {
        if (hendelse == null || hendelse.isBlank()) {
            throw new IllegalArgumentException("Hendelse må være satt");
        }
        prosessTaskRepository.mottaHendelse(prosessTaskId, hendelse, properties);
    }

    @Override
    public void setVentendeTaskFeilet(Long prosessTaskId, String feilmelding) {
        prosessTaskRepository.setVentendeTaskFeilet(prosessTaskId, feilmelding);
    }

    @Override
    public int restartAlleFeiledeTasks() {
        return prosessTaskRepository.settAlleFeiledeTasksKlar();
    }

    @Override
    public void slettÅrsgamleFerdige() {
        prosessTaskRepository.slettGamleFerdige(LocalDateTime.now().minusYears(1));
    }

    @Override
    public void slettFerdigeEldreEnn(LocalDateTime opprettetFør) {
        prosessTaskRepository.slettGamleFerdige(opprettetFør);
    }


    @Override
    public void tømNestePartisjon() {
        prosessTaskRepository.tømNestePartisjon();
    }

}
