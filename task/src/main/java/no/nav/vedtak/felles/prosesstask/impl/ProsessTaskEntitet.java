package no.nav.vedtak.felles.prosesstask.impl;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotNull;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskDataBuilder;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskInfo;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.TaskType;

/**
 * Task info describing the task to run, including error handling.
 */
@Entity(name = "ProsessTaskEntitet")
@Table(name = "PROSESS_TASK")
public class ProsessTaskEntitet {

    /*
     * Reservert for tasks med status VENTER_SVAR
     */
    public static final String HENDELSE_PROPERTY = "hendelse";

    @Column(name = "feilede_forsoek")
    private Integer feiledeForsøk = 0;

    @NotNull
    @Column(name = "task_gruppe")
    private String gruppe;

    @Id
    @SequenceGenerator(name = "seq_prosess_task", sequenceName = "SEQ_PROSESS_TASK")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_prosess_task")
    private Long id;

    @Column(name = "neste_kjoering_etter")
    private LocalDateTime nesteKjøringEtter;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "task_payload")
    private String payload;

    @NotNull
    @Column(name = "prioritet", nullable = false)
    private int prioritet;

    @Convert(converter = PropertiesToStringConverter.class)
    @Column(name = "task_parametere")
    private Properties props = new Properties();

    @NotNull
    @Column(name = "task_sekvens", nullable = false)
    private String sekvens;

    @Column(name = "siste_kjoering_feil_kode")
    private String sisteFeilKode;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "siste_kjoering_feil_tekst")
    private String sisteFeilTekst;

    @Column(name = "siste_kjoering_ts")
    private LocalDateTime sisteKjøring;

    @Column(name = "siste_kjoering_server")
    private String sisteKjøringServerProsess;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ProsessTaskStatus status = ProsessTaskStatus.KLAR;

    @NotNull
    @Column(name = "task_type", nullable = false)
    private String taskType;

    @Column(name = "opprettet_av", nullable = false) // Noen er nullable (gcp) men default overalt. Vurder NotNull-annotering. Pass på overskriving ved oppdatering
    private String opprettetAv = "SYSTEM";

    @Version
    @Column(name = "versjon", nullable = false)
    private Long versjon;

    @Column(name = "opprettet_tid", insertable = false, updatable = false) // Er not null med default overalt. Vurder NotNull-annotering
    private LocalDateTime opprettetTid;

    protected ProsessTaskEntitet() {
        // for hibernate
    }

    ProsessTaskEntitet(String taskType) {
        this.taskType = taskType;
    }

    public int getFeiledeForsøk() {
        return feiledeForsøk == null ? 0 : feiledeForsøk;
    }

    /**
     * kun test, oppdateres vha repository direkte.
     */
    void setFeiledeForsøk(Integer feiledeForsøk) {
        this.feiledeForsøk = feiledeForsøk;
    }

    void setSisteKjøring(LocalDateTime sisteKjøring) {
        this.sisteKjøring = sisteKjøring;
    }

    public String getGruppe() {
        return gruppe;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getNesteKjøringEtter() {
        return this.nesteKjøringEtter;
    }

    public void setNesteKjøringEtter(LocalDateTime nesteKjøringEtter) {
        this.nesteKjøringEtter = nesteKjøringEtter;
    }

    public void setSisteKjøringServer(String sisteKjøringServerProsess) {
        this.sisteKjøringServerProsess = sisteKjøringServerProsess;
    }

    public String getPayload() {
        return payload;
    }

    public int getPrioritet() {
        return prioritet;
    }

    public Properties getProperties() {
        return props;
    }

    public String getPropertyValue(String key) {
        return props.getProperty(key);
    }

    public Long getSekvens() {
        return parseSekvens(sekvens);
    }

    static String formatSekvens(Long sekvens, int sekvensFormatBredde) {
        if (sekvens == null) {
            return null;
        }
        var format = "%0" + sekvensFormatBredde + "d";
        return String.format(format, sekvens);
    }

    static Long parseSekvens(String sekvens) {
        return sekvens != null ? Long.valueOf(sekvens) : null;
    }

    public String getSisteFeilKode() {
        return sisteFeilKode;
    }

    public String getSisteFeilTekst() {
        return sisteFeilTekst;
    }

    public LocalDateTime getSisteKjøring() {
        return sisteKjøring;
    }

    public String getSisteKjøringServerProsess() {
        return sisteKjøringServerProsess;
    }

    public ProsessTaskStatus getStatus() {
        return status;
    }

    void setStatus(ProsessTaskStatus status) {
        this.status = status;
    }

    public String getTaskName() {
        return taskType;
    }

    public TaskType getTaskType() {
        return new TaskType(taskType);
    }

    public LocalDateTime getOpprettetTid() {
        return opprettetTid;
    }

    void setOpprettetTid(LocalDateTime tid) {
        this.opprettetTid = tid;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName()
            + "<id=" + getId()
            + ", taskType=" + getTaskType().value()
            + ", props=" + getProperties()
            + ", status=" + getStatus()
            + ", sisteKjoeringTid=" + getSisteKjøring()
            + ">";
    }

    public ProsessTaskData tilProsessTask() {
        var task = ProsessTaskDataBuilder.forTaskType(getTaskType())
                .medNesteKjøringEtter(getNesteKjøringEtter())
                .medGruppe(getGruppe())
                .medSekvens(getSekvens())
                .medPrioritet(getPrioritet())
                .medPayload(getPayload())
                .medProperties(getProperties())
                .build();
        task.setSistKjørt(getSisteKjøring());
        task.setSisteFeil(getSisteFeilTekst());
        task.setSisteFeilKode(getSisteFeilKode());
        task.setAntallFeiledeForsøk(getFeiledeForsøk());
        task.setStatus(getStatus());
        task.setSisteKjøringServerProsess(getSisteKjøringServerProsess());
        task.setOpprettetTid(getOpprettetTid());
        task.setId(getId());

        return task;
    }

    ProsessTaskEntitet kopierFraNy(ProsessTaskInfo prosessTask, int sekvensFormatBredde) {
        Objects.requireNonNull(prosessTask, "prosessTask");
        if (prosessTask.getId() != null) {
            throw new IllegalArgumentException("PT-507456 Kan ikke lagre eksisterende prosesstask med id " + prosessTask.getId());
        }
        if (prosessTask.getStatus() != ProsessTaskStatus.KLAR) {
            throw new IllegalArgumentException("PT-507556 Ny prosesstask må ha status KLAR, var " + prosessTask.getStatus());
        }
        this.taskType = prosessTask.taskType().value();
        this.nesteKjøringEtter = prosessTask.getNesteKjøringEtter();
        this.prioritet = prosessTask.getPriority();

        this.props = new Properties();
        this.props.putAll(prosessTask.getProperties());
        this.status = prosessTask.getStatus();
        this.gruppe = prosessTask.getGruppe();
        this.sekvens = formatSekvens(prosessTask.getSekvens(), sekvensFormatBredde);
        this.payload = prosessTask.getPayloadAsString();
        this.opprettetTid = prosessTask.getOpprettetTid();
        return this;
    }

    ProsessTaskEntitet kopierTilNyMedSenereKjøring(LocalDateTime nesteKjøringEtter) {
        var ny = new ProsessTaskEntitet(getTaskType().value());
        ny.nesteKjøringEtter = nesteKjøringEtter;
        ny.prioritet = getPrioritet();

        ny.props = new Properties();
        ny.props.putAll(getProperties());
        ny.status = getStatus();
        ny.gruppe = UUID.randomUUID().toString();
        ny.sekvens = sekvens;
        ny.payload = getPayload();
        ny.opprettetTid = LocalDateTime.now();
        return ny;
    }

    void settFerdig() {
        if (this.status.erKjørt()) {
            throw new IllegalStateException("Kan ikke sette allerede kjørt prosesstask til KJOERT, status=" + this.status);
        }
        this.status = ProsessTaskStatus.KJOERT;
        setSisteFeil(null);
    }

    void setKlar() {
        if (this.status.erKjørt()) {
            throw new IllegalStateException("Kan ikke restarte allerede kjørt prosesstask, status=" + this.status);
        }
        this.status = ProsessTaskStatus.KLAR;
        this.nesteKjøringEtter = LocalDateTime.now();
        setSisteFeil(null);
        if (getFeiledeForsøk() > 0) {
            this.feiledeForsøk = getFeiledeForsøk() - 1;
        }
    }

    void venterPåHendelse(String hendelse) {
        if (this.status != ProsessTaskStatus.KLAR) {
            throw new IllegalStateException("Kan bare sette KLAR prosesstask på vent, status=" + this.status);
        }
        var oppdaterteProps = copyOfProperties();
        oppdaterteProps.setProperty(HENDELSE_PROPERTY, hendelse);
        this.props = oppdaterteProps;
        this.status = ProsessTaskStatus.VENTER_SVAR;
    }

    void mottaHendelse(String hendelse, Properties properties) {
        var venterHendelse = getPropertyValue(HENDELSE_PROPERTY);
        if (this.status != ProsessTaskStatus.VENTER_SVAR || venterHendelse == null) {
            throw new IllegalStateException("Uventet hendelse " + hendelse + " mottatt i tilstand " + this.status);
        }
        if (!Objects.equals(venterHendelse, hendelse)) {
            throw new IllegalStateException("Uventet hendelse " + hendelse + " mottatt, venter hendelse " + venterHendelse);
        }
        this.status = ProsessTaskStatus.KLAR;
        this.nesteKjøringEtter = LocalDateTime.now();
        if (properties != null && !properties.isEmpty()) {
            var oppdaterteProps = copyOfProperties();
            oppdaterteProps.putAll(properties);
            this.props = oppdaterteProps;
        }
    }

    void settVenterFeilet(String feilmelding) {
        if (this.status != ProsessTaskStatus.VENTER_SVAR) {
            throw new IllegalStateException("Kan bare sette VENTER_SVAR prosesstask til FEILET, status=" + this.status);
        }
        var oppdaterteProps = copyOfProperties();
        oppdaterteProps.remove(HENDELSE_PROPERTY);
        this.props = oppdaterteProps;
        this.status = ProsessTaskStatus.FEILET;
        this.feiledeForsøk = getFeiledeForsøk() + 1;
        setSisteFeil(feilmelding);
    }

    // Kun for test
    void setId(Long id) {
        this.id = id;
    }

    private void setSisteFeil(String feilBeskrivelse) {
        this.sisteFeilTekst = feilBeskrivelse;
        this.sisteFeilKode = null;
    }

    private Properties copyOfProperties() {
        var kopiert = new Properties();
        kopiert.putAll(this.props);
        return kopiert;
    }

    /**
     * JPA konverterer for å skrive ned en key=value text til et databasefelt (output tilsvarer java.util.Properties
     * format).
     */
    @Converter
    public static class PropertiesToStringConverter implements AttributeConverter<Properties, String> {

        @Override
        public String convertToDatabaseColumn(Properties props) {
            if (props == null || props.isEmpty()) {
                return null;
            }
            var sw = new StringWriter(512);
            // custom istdf Properties.store slik at vi ikke får med default timestamp
            props.forEach((k, v) -> sw.append((String) k).append('=').append((String) v).append('\n'));
            return sw.toString();

        }

        @Override
        public Properties convertToEntityAttribute(String dbData) {
            var props = new Properties();
            if (dbData != null) {
                try {
                    props.load(new StringReader(dbData));
                } catch (IOException e) {
                    throw new IllegalArgumentException("Kan ikke lese properties til string:" + props, e);
                }
            }
            return props;
        }
    }

    void setSubjectProvider(SubjectProvider subjectProvider) {
        if (subjectProvider != null) {
            var ident = subjectProvider.getUserIdentity();
            if (ident != null) {
                this.opprettetAv = ident;
            }
        }
    }

}
