package no.nav.vedtak.felles.prosesstask.api;

import java.time.LocalDateTime;
import java.util.Properties;
import java.util.UUID;

/**
 * Builder for creating new {@link ProsessTaskData} instances.
 */
public class ProsessTaskDataBuilder {

    private final ProsessTaskData taskData;

    private ProsessTaskDataBuilder(ProsessTaskData taskData) {
        this.taskData = taskData;
        this.taskData.setStatus(ProsessTaskStatus.KLAR);
    }

    private ProsessTaskDataBuilder(TaskType taskType) {
        this(new ProsessTaskData(taskType));
    }

    public static ProsessTaskDataBuilder forProsessTask(Class<? extends ProsessTaskHandler> clazz) {
        return new ProsessTaskDataBuilder(ProsessTaskData.forProsessTask(clazz));
    }

    public static ProsessTaskDataBuilder forProsessTask(Class<? extends ProsessTaskHandler> clazz, ProsessTaskInfo kopierDataFra) {
        return forProsessTask(clazz).medDataFra(kopierDataFra);
    }

    public static ProsessTaskDataBuilder forTaskAnnotering(TaskAnnotering annotering) {
        return new ProsessTaskDataBuilder(ProsessTaskData.forTaskAnnotering(annotering));
    }

    public static ProsessTaskDataBuilder forTaskType(TaskType taskType) {
        return new ProsessTaskDataBuilder(taskType);
    }

    public static ProsessTaskDataBuilder forTaskType(TaskType taskType, ProsessTaskInfo kopierDataFra) {
        return forTaskType(taskType).medDataFra(kopierDataFra);
    }

    // Pattern: Spawning av sub-task i samme gruppe og samme sekvens med kopi av data (properties minus hendelse + payload)
    public static ProsessTaskDataBuilder spawnSammeSteg(Class<? extends ProsessTaskHandler> clazz, ProsessTaskInfo kilde) {
        return forProsessTask(clazz, kilde).medSammeGruppeSammeSekvens(kilde);
    }

    // Pattern: Utvider gruppe dynamisk med neste steg og kopi av data (properties minus hendelse + payload)
    public static ProsessTaskDataBuilder spawnNesteSteg(Class<? extends ProsessTaskHandler> clazz, ProsessTaskInfo kilde) {
        return forProsessTask(clazz, kilde).medSammeGruppeNesteSekvens(kilde);
    }

    public ProsessTaskDataBuilder medDataFra(ProsessTaskInfo kilde) {
        this.taskData.kopierDataFra(kilde);
        return this;
    }

    public ProsessTaskDataBuilder medProperties(Properties properties) {
        this.taskData.setProperties(properties);
        return this;
    }

    public ProsessTaskDataBuilder medProperty(String key, String value) {
        this.taskData.setProperty(key, value);
        return this;
    }

    public ProsessTaskDataBuilder medPayload(String payload) {
        this.taskData.setPayload(payload);
        return this;
    }

    public ProsessTaskDataBuilder medNesteKjøringEtter(LocalDateTime tidsstempel) {
        this.taskData.setNesteKjøringEtter(tidsstempel);
        return this;
    }

    public ProsessTaskDataBuilder medCallId(String callId) {
        this.taskData.setCallId(callId);
        return this;
    }

    public ProsessTaskDataBuilder medPrioritet(int prioritet) {
        this.taskData.setPrioritet(prioritet);
        return this;
    }

    public ProsessTaskDataBuilder medAktørId(String aktørId) {
        this.taskData.setAktørId(aktørId);
        return this;
    }

    public ProsessTaskDataBuilder medSaksnummer(String saksnummer) {
        this.taskData.setSaksnummer(saksnummer);
        return this;
    }

    public ProsessTaskDataBuilder medFagsak(String saksnummer) {
        this.taskData.setFagsak(saksnummer);
        return this;
    }

    public ProsessTaskDataBuilder medBehandlingUuid(UUID behandlingUuid) {
        this.taskData.setBehandlingUuid(behandlingUuid);
        return this;
    }

    public ProsessTaskDataBuilder medBehandlingId(Long behandlingId) {
        this.taskData.setBehandlingId(behandlingId);
        return this;
    }

    public ProsessTaskDataBuilder medBehandling(String saksnummer, Long behandlingId) {
        this.taskData.setBehandling(saksnummer, behandlingId);
        return this;
    }

    public ProsessTaskDataBuilder medBehandling(String saksnummer, UUID behandlingUuid, Long behandlingId) {
        this.taskData.setBehandling(saksnummer, behandlingUuid, behandlingId);
        return this;
    }

    public ProsessTaskDataBuilder medGruppeRekkefølge() {
        this.taskData.setGruppeRekkefølge();
        return this;
    }

    public ProsessTaskDataBuilder medKorrelertGruppeRekkefølge(String nøkkel) {
        this.taskData.setKorrelertGruppeRekkefølge(nøkkel);
        return this;
    }

    public ProsessTaskDataBuilder medSammeGruppeSammeSekvens(ProsessTaskInfo task) {
        this.taskData.setSammeGruppeSammeSekvens(task);
        return this;
    }

    public ProsessTaskDataBuilder medSammeGruppeNesteSekvens(ProsessTaskInfo task) {
        this.taskData.setSammeGruppeNesteSekvens(task);
        return this;
    }

    public ProsessTaskDataBuilder medGlobalRekkefølge(String nøkkel) {
        this.taskData.setGlobalRekkefølge(nøkkel);
        return this;
    }

    public ProsessTaskDataBuilder medUtenRekkefølge() {
        this.taskData.setUtenRekkefølge();
        return this;
    }

    public ProsessTaskData build() {
        return taskData;
    }
}
