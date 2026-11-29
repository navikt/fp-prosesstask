package no.nav.vedtak.felles.prosesstask.api;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;

/**
 * Task info describing the task to run, including error handling.
 */
public class ProsessTaskData implements ProsessTaskInfo {

    public static final String MANGLER_PROPS = "PT-492717";
    public static final Pattern VALID_KEY_PATTERN = Pattern.compile("[a-zA-Z0-9_\\.]+$");

    /*
     * Reservert for tasks med status VENTER_SVAR
     */
    private static final String HENDELSE_PROPERTY = "hendelse";

    private final Properties props = new Properties();
    private final TaskType taskType;
    private int antallFeiledeForsøk;
    private String gruppe;
    private Long id;
    private LocalDateTime nesteKjøringEtter = LocalDateTime.now();
    private String payload;
    private int prioritet = 1;
    private String sekvens;
    private String sisteFeil;
    private String sisteFeilKode;
    private String sisteKjøringServerProsess;
    private LocalDateTime sistKjørt;
    private ProsessTaskStatus status = ProsessTaskStatus.KLAR;
    private LocalDateTime opprettetTid;

    ProsessTaskData(TaskType taskType) {
        this.taskType = taskType;
        Optional.ofNullable(MDC.get(CallId.CALL_ID)).filter(c -> !c.isEmpty()).ifPresent(this::setCallId);
    }

    public static ProsessTaskData forProsessTask(Class<? extends ProsessTaskHandler> clazz) {
        var prosessTaskData = new ProsessTaskData(TaskType.forProsessTask(clazz));
        prosessTaskData.setPrioritet(TaskType.prioritet(clazz));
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

    /**
     * Trengs normalt ikke settes.
     * <p>
     * Hvis settes, bør være globalt unik for tasker som henger sammen (eks. kan settes til
     * behandlingId, saksnummer - da vil alle prosess tasks på disse kjøres sekvensielt), men ikke ellers.
     * <p>
     * En spesiell pattern er å sette null første gang, for deretter få tildelt en gruppe og deretter bruke samme gruppe
     * om igjen på flere tasker.
     */
    public void setGruppe(String gruppe) {
        this.gruppe = gruppe;
    }

    @Override
    public Optional<String> getVentetHendelse() {
        return Optional.ofNullable(getPropertyValue(HENDELSE_PROPERTY));
    }

    void setVentetHendelse(String hendelse) {
        setProperty(HENDELSE_PROPERTY, hendelse);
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
    public String getSekvens() {
        return sekvens;
    }

    /**
     * Trengs normalt ikke settes.
     * <p>
     * Vil defaulte til 1.
     * <p>
     * Kun interessant å sette dersom man oppretter flere tasker samtidig som man ønsker skal kjøres
     * sekvensielt (i økende sekvens) eller parallelt(med samme sekvens nr). Dette kan mixes og matches.
     */
    public void setSekvens(String sekvens) {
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

    public ProsessTaskData medNesteKjøringEtter(LocalDateTime tidsstempel) {
        this.nesteKjøringEtter = tidsstempel;
        return this;
    }

    public ProsessTaskData medSekvens(String sekvens) {
        this.sekvens = sekvens;
        return this;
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

    public void venterPåHendelse(String hendelse) {
        setVentetHendelse(hendelse);
        setStatus(ProsessTaskStatus.VENTER_SVAR);
    }

    // Sett til null for å fjerne.
    public void setCallId(String callId) {
        setProperty(CallId.CALL_ID, callId);
    }

    public boolean harCallId() {
        return Optional.ofNullable(getPropertyValue(CallId.CALL_ID)).filter(c -> !c.isEmpty()).isPresent();
    }

}
