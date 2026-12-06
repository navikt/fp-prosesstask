package no.nav.vedtak.felles.prosesstask.api;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;

import no.nav.vedtak.felles.prosesstask.impl.ProsessTaskEntitet;

/**
 * Task info describing the task to run, including error handling.
 */
public class ProsessTaskData implements ProsessTaskInfo {

    public static final Pattern VALID_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+(\\.[a-zA-Z0-9_-]+)*$");

    // Hovedegenskaper
    private final TaskType taskType;
    private final Properties props = new Properties();
    private String payload;
    private int prioritet = 1;

    // Statusrelatert
    private ProsessTaskStatus status = ProsessTaskStatus.KLAR;
    private LocalDateTime nesteKjøringEtter = LocalDateTime.now();

    // Gruppe og rekkefølge
    private String gruppe;
    private Long sekvens;

    // Kjøretidsdata
    private int antallFeiledeForsøk;
    private String sisteFeil;
    private String sisteFeilKode;
    private String sisteKjøringServerProsess;
    private LocalDateTime sistKjørt;

    // Internt - for lagrete tasks
    private Long id;
    private LocalDateTime opprettetTid;

    ProsessTaskData(TaskType taskType) {
        this.taskType = taskType;
        Optional.ofNullable(MDC.get(CallId.CALL_ID)).filter(c -> !c.isEmpty()).ifPresent(this::setCallId);
    }

    public static ProsessTaskData forProsessTask(Class<? extends ProsessTaskHandler> clazz) {
        return forTaskAnnotering(TaskAnnotering.forProsessTask(clazz));
    }

    public static ProsessTaskData forTaskAnnotering(TaskAnnotering annotering) {
        var prosessTaskData = new ProsessTaskData(annotering.taskType());
        prosessTaskData.setPrioritet(annotering.prioritet());
        return prosessTaskData;
    }

    public static ProsessTaskData forTaskType(TaskType taskType) {
        return new ProsessTaskData(taskType);
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ProsessTaskData other)) {
            return false;
        } else if (obj == this) {
            return true;
        }
        return Objects.equals(taskType, other.taskType)
            && Objects.equals(props, other.props);

    }

    @Override
    public int getAntallFeiledeForsøk() {
        return antallFeiledeForsøk;
    }

    public void setAntallFeiledeForsøk(int antallForsøk) {
        this.antallFeiledeForsøk = antallForsøk;
    }

    @Override
    public String getGruppe() {
        return gruppe;
    }

    void setGruppe(String gruppe) {
        this.gruppe = gruppe;
    }

    // Normal-tilfelle som ikke trengs settes - velges av systemet dersom ikke satt.
    public void setGruppeRekkefølge() {
        this.gruppe = UUID.randomUUID().toString();
    }

    // For tilfelle der man har behov for å finne korrelerte grupper.
    public void setKorrelertGruppeRekkefølge(String nøkkel) {
        this.gruppe = ProsessTaskGruppe.korrelertGruppeNavn(nøkkel);
    }

    // Pattern: Spawning av sub-tasks
    public void setSammeGruppeSammeSekvens(ProsessTaskInfo task) {
        this.gruppe = task.getGruppe();
        this.sekvens = task.getSekvens();
    }

    // Pattern: Utvider gruppe dynamisk
    public void setSammeGruppeNesteSekvens(ProsessTaskInfo task) {
        this.gruppe = task.getGruppe();
        this.sekvens = Optional.ofNullable(task.getSekvens()).map(s -> s + 1).orElse(null);
    }

    // For tilfelle med sekvensiell ordning over en nøkkel som fx saksnummer, behandlingUuid, etc.
    public void setGlobalRekkefølge(String nøkkel) {
        this.gruppe = nøkkel;
        this.sekvens = Instant.now().toEpochMilli();
    }

    // For tilfelle uten rekkefølge. Eksempel er repeterende batches eller uavhengige migreringer.
    public void setUtenRekkefølge(TaskType taskType) {
        this.gruppe = taskType.value();
    }

    @Override
    public Optional<String> getVentetHendelse() {
        return Optional.ofNullable(getPropertyValue(ProsessTaskEntitet.HENDELSE_PROPERTY));
    }

    @Override
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    @Override
    public LocalDateTime getNesteKjøringEtter() {
        return this.nesteKjøringEtter;
    }

    public void setNesteKjøringEtter(LocalDateTime nesteKjøringEtter) {
        this.nesteKjøringEtter = nesteKjøringEtter;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    @Override
    public String getPayloadAsString() {
        return payload;
    }

    @Override
    public int getPriority() {
        return prioritet;
    }

    @Override
    public Properties getProperties() {
        return props;
    }

    public void setProperties(Properties props) {
        this.props.putAll(props);
    }

    @Override
    public String getPropertyValue(String key) {
        return props.getProperty(key);
    }

    @Override
    public Long getSekvens() {
        return sekvens;
    }

    void setSekvens(Long sekvens) {
        if (sekvens != null && sekvens < 0) {
            throw new IllegalArgumentException("Sekvens kan ikke være negativ: " + sekvens);
        }
        this.sekvens = sekvens;
    }

    @Override
    public String getSisteFeil() {
        return sisteFeil;
    }

    public void setSisteFeil(String sisteFeil) {
        this.sisteFeil = sisteFeil;
    }

    @Override
    public String getSisteFeilKode() {
        return sisteFeilKode;
    }

    public void setSisteFeilKode(String sisteFeilKode) {
        this.sisteFeilKode = sisteFeilKode;
    }

    public String getSisteKjøringServerProsess() {
        return sisteKjøringServerProsess;
    }

    public void setSisteKjøringServerProsess(String sisteKjøringServerProsess) {
        this.sisteKjøringServerProsess = sisteKjøringServerProsess;
    }

    @Override
    public LocalDateTime getSistKjørt() {
        return sistKjørt;
    }

    public void setSistKjørt(LocalDateTime sistKjørt) {
        this.sistKjørt = sistKjørt;
    }

    @Override
    public ProsessTaskStatus getStatus() {
        return status;
    }

    public void setStatus(ProsessTaskStatus status) {
        this.status = status;
    }

    @Override
    public TaskType taskType() {
        return taskType;
    }

    @Override
    public LocalDateTime getOpprettetTid() {
        return opprettetTid;
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskType, props);
    }

    /*
     * Hele denne seksjons flyttes til applikasjon så man kan mappe t/f lokale valueobjects
     */
    @Override
    public String getAktørId() {
        return getPropertyValue(CommonTaskProperties.AKTØR_ID);
    }

    public void setAktørId(String id) {
        setProperty(CommonTaskProperties.AKTØR_ID, id);
    }

    @Override
    public Long getBehandlingIdAsLong() {
        return Optional.ofNullable(getPropertyValue(CommonTaskProperties.BEHANDLING_ID)).map(Long::valueOf).orElse(null);
    }

    protected void setBehandlingId(String id) {
        Objects.requireNonNull(id, CommonTaskProperties.BEHANDLING_ID);
        setProperty(CommonTaskProperties.BEHANDLING_ID, id);
    }

    protected void setBehandlingId(Long behandlingId) {
        Objects.requireNonNull(behandlingId, CommonTaskProperties.BEHANDLING_ID);
        setProperty(CommonTaskProperties.BEHANDLING_ID, behandlingId.toString());
    }

    @Override
    public UUID getBehandlingUuid() {
        return Optional.ofNullable(getPropertyValue(CommonTaskProperties.BEHANDLING_UUID)).map(UUID::fromString).orElse(null);
    }

    public void setBehandlingUuid(UUID behandlingUuid) {
        Objects.requireNonNull(behandlingUuid, CommonTaskProperties.BEHANDLING_UUID);
        setProperty(CommonTaskProperties.BEHANDLING_UUID, behandlingUuid.toString());
    }

    @Override
    public String getSaksnummer() {
        return getPropertyValue(CommonTaskProperties.SAKSNUMMER);
    }

    public void setSaksnummer(String saksnummer) {
        Objects.requireNonNull(saksnummer, CommonTaskProperties.SAKSNUMMER);
        if (!CommonTaskProperties.VALID_SAKSNUMMER.matcher(saksnummer).matches()) {
            throw new IllegalArgumentException("Ugyldig saksnummer: " + saksnummer);
        }
        setProperty(CommonTaskProperties.SAKSNUMMER, saksnummer);
    }

    /**
     * Convenience API - setBehandling/setFagsak med flere parametere
     *
     * saksnummer   offisielt saksnummer
     * fagsakId     intern tabell-Id for sak - trengs en stund pga taskrammeverk for saksrekkefølge
     * behandlingId angitt behandlingId definert av fagsystem (kan være Long, UUID, etc)
     */

    public void setBehandling(String saksnummer, Long behandlingId) {
        setSaksnummer(saksnummer);
        setBehandlingId(behandlingId);
    }

    public void setBehandling(String saksnummer, UUID behandlingUuid, Long behandlingId) {
        setSaksnummer(saksnummer);
        setBehandlingUuid(behandlingUuid);
        setBehandlingId(behandlingId);
    }

    public void setFagsak(String saksnummer) {
        setSaksnummer(saksnummer);
    }

    public void setOpprettetTid(LocalDateTime opprettetTid) {
        this.opprettetTid = opprettetTid;
    }

    public void setPrioritet(int prioritet) {
        this.prioritet = prioritet;
    }

    public void setProperty(String key, String value) {
        if (!VALID_KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid key:" + key);
        }
        if (value == null) {
            this.props.remove(key);
        } else {
            this.props.setProperty(key, value);
        }
    }

    @Override
    public String toString() {
        return getClass().getSimpleName()
            + "<id=" + getId()
            + ", taskType=" + taskType()
            + ", props=" + getProperties()
            + ", status=" + getStatus()
            + ">";
    }

    // Sett til null for å fjerne.
    public void setCallId(String callId) {
        setProperty(CallId.CALL_ID, callId);
    }

    public boolean harCallId() {
        return Optional.ofNullable(getPropertyValue(CallId.CALL_ID)).filter(c -> !c.isEmpty()).isPresent();
    }

}
