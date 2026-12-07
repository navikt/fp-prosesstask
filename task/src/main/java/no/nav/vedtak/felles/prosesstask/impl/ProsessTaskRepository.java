package no.nav.vedtak.felles.prosesstask.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;

import org.hibernate.jpa.HibernateHints;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.persistence.CacheRetrieveMode;
import jakarta.persistence.CacheStoreMode;
import jakarta.persistence.EntityManager;
import no.nav.vedtak.felles.prosesstask.api.CallId;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskGruppe;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.TaskType;

/**
 * Implementasjon av repository som er tilgjengelig for å lagre og opprette nye tasks.
 */
@ApplicationScoped
public class ProsessTaskRepository {

    static final Logger LOG = LoggerFactory.getLogger(ProsessTaskRepository.class);
    private static final String STATUSES = "statuses";

    private EntityManager entityManager;
    private SubjectProvider subjectProvider;

    ProsessTaskRepository() {
        // for CDI proxying
    }

    public ProsessTaskRepository(EntityManager entityManager,
                                 SubjectProvider subjectProvider) {
        // for kompatibilitet og forenkling av tester
        Objects.requireNonNull(entityManager, "entityManager");
        this.entityManager = entityManager;
        this.subjectProvider = subjectProvider;
    }

    /**
     * Ctor - oppretter repository basert på CDI injection av relevante beans.
     *
     * @param entityManager - Required - kan p.t. bare finnes en av. Dersom en ønsker flere, subklass dette repoet
     * @param subjectProvider - Optional - hvis definert og eksisterer vil sette brukernavn som endrer tasks ved lagring
     */
    @Inject
    public ProsessTaskRepository(@Any Instance<EntityManager> entityManager,
                                 @Any Instance<SubjectProvider> subjectProvider) {
        Objects.requireNonNull(entityManager, "entityManager");

        if (subjectProvider.isAmbiguous()) {
            // vil kaste exception siden flere mulige instanser med detaljert feilmelding
            @SuppressWarnings("unused")
            var instans = subjectProvider.get();
        }

        this.entityManager = entityManager.get();
        this.subjectProvider = subjectProvider.isResolvable() ? subjectProvider.get() : null;

    }

    public String lagre(ProsessTaskGruppe sammensattTask) {
        var tasks = sammensattTask.getTasks();
        if (tasks.isEmpty()) {
            return null;
        }
        var grupper = tasks.stream().map(ProsessTaskGruppe.Entry::task).map(ProsessTaskData::getGruppe).distinct().toList();
        if (grupper.size() > 1) {
            throw new IllegalArgumentException("Kan ikke lagre tasks med ulik gruppe i samme gruppe: " + grupper);
        }
        for (var entry : tasks) {
            var task = entry.task();
            if (task.getGruppe() == null) {
                throw new IllegalArgumentException("Task må ha gruppe for å lagres i gruppe " + task.taskType());
            }
            if (task.getSekvens() == null) {
                throw new IllegalArgumentException("Task må ha sekvens for å lagres i gruppe " + task.taskType());
            }
            var id = doLagreTask(task);
            task.setId(id);
        }

        entityManager.flush();
        return grupper.getFirst();
    }

    public String lagre(ProsessTaskData task) {
        // prosesserer enkelt task som en gruppe av 1
        var gruppe = new ProsessTaskGruppe(task);
        return lagre(gruppe);
    }

    /**
     * Lagre ny task og returner id.
     */
    protected Long doLagreTask(ProsessTaskData task) {
        var callId = Optional.ofNullable(task.getPropertyValue(CallId.CALL_ID)).filter(c -> !c.isEmpty());
        if (callId.isEmpty()) {
            LOG.info("Lagrer prosesstask uten callId - taskType {}", task.taskType());
        }
        trackTaskLineage("parent", task);

        var pte = new ProsessTaskEntitet();
        pte.kopierFraNy(task);
        pte.setSubjectProvider(subjectProvider);
        entityManager.persist(pte);
        task.setId(pte.getId()); // oppdaterer input med Id slik at denne kan brukes (og ikke lagres på nytt)
        return pte.getId();
    }

    public void setProsessTaskFerdig(Long prosessTaskId) {
        oppdater(prosessTaskId, ProsessTaskEntitet::settFerdig);
    }

    public void setProsessTaskKlar(Long prosessTaskId) {
        oppdater(prosessTaskId, ProsessTaskEntitet::setKlar);
    }

    public void venterHendelse(Long prosessTaskId, String hendelse) {
        oppdater(prosessTaskId, pte -> pte.venterPåHendelse(hendelse));
    }

    public void mottaHendelse(Long prosessTaskId, String hendelse, Properties properties) {
        oppdater(prosessTaskId, pte -> pte.mottaHendelse(hendelse, properties));
    }

    public void setVentendeTaskFeilet(Long prosessTaskId, String feilmelding) {
        oppdater(prosessTaskId, pte -> pte.settVenterFeilet(feilmelding));
    }

    private void oppdater(Long prosessTaskId, Consumer<ProsessTaskEntitet> oppdatering) {
        Objects.requireNonNull(prosessTaskId, "prosessTaskId");
        var pte = Optional.ofNullable(entityManager.find(ProsessTaskEntitet.class, prosessTaskId))
            .orElseThrow(() -> new IllegalArgumentException("Finner ikke prosesstask med id " + prosessTaskId));
        oppdatering.accept(pte);
        pte.setSubjectProvider(subjectProvider);
        entityManager.flush();
    }

    public Optional<ProsessTaskData> finn(Long id) {
        Objects.requireNonNull(id, "prosessTaskId");
        var prosessTaskEntitet = entityManager.find(ProsessTaskEntitet.class, id, CacheRetrieveMode.BYPASS, CacheStoreMode.REFRESH);
        return Optional.ofNullable(prosessTaskEntitet).map(this::tilProsessTask);
    }

    public ProsessTaskData hent(Long id) {
        return finn(id).orElseThrow(() -> new IllegalArgumentException("Finner ikke prosesstask med id " + id));
    }

    public List<ProsessTaskData> finnAktive(Collection<ProsessTaskStatus> statuses) {
        if (statuses == null || statuses.isEmpty() || statuses.stream().anyMatch(ProsessTaskStatus::erKjørt)) {
            throw new IllegalArgumentException("Ugyldig søk etter tasks");
        }
        var query = entityManager
            .createQuery("select pt from ProsessTaskEntitet pt where pt.status in(:statuses)", ProsessTaskEntitet.class)
            .setParameter(STATUSES, statuses);
        return tilProsessTask(query.getResultList());
    }

    public List<ProsessTaskData> finnAktiveForTaskType(TaskType taskType, Collection<ProsessTaskStatus> statuses) {
        if (taskType == null) {
            throw new IllegalArgumentException("Ugyldig taskType: null");
        }
        if (statuses == null || statuses.isEmpty() || statuses.stream().anyMatch(ProsessTaskStatus::erKjørt)) {
            throw new IllegalArgumentException("Ugyldig søk etter tasks");
        }
        var query = entityManager
            .createQuery("select pt from ProsessTaskEntitet pt where pt.status in (:statuses) and pt.taskType = :taskType", ProsessTaskEntitet.class)
            .setParameter(STATUSES, statuses)
            .setParameter("taskType", taskType.value());
        return tilProsessTask(query.getResultList());
    }

    public List<ProsessTaskData> finnAktiveForProperty(String nøkkel, String verdi, Collection<ProsessTaskStatus> statuses) {
        if (nøkkel == null || nøkkel.isBlank() || !ProsessTaskData.VALID_KEY_PATTERN.matcher(nøkkel).matches()) {
            throw new IllegalArgumentException("Ugyldig nøkkel: " + nøkkel);
        }
        if (verdi == null || verdi.isBlank()) {
            throw new IllegalArgumentException("Ugyldig verdi: " + verdi);
        }
        if (statuses == null || statuses.isEmpty() || statuses.stream().anyMatch(ProsessTaskStatus::erKjørt)) {
            throw new IllegalArgumentException("Ugyldig søk etter tasks");
        }
        var statusNames = statuses.stream().map(ProsessTaskStatus::getDbKode).toList();
        // native sql for å håndtere like search for task_parametere felt,
        var query = entityManager
            .createNativeQuery("SELECT pt.* FROM PROSESS_TASK pt WHERE status in (:statuses) AND pt.task_parametere LIKE :likeSearch", ProsessTaskEntitet.class)
            .setParameter(STATUSES, statusNames)
            .setParameter("likeSearch", "%" + nøkkel + "=" + verdi + "%")
            .setHint(HibernateHints.HINT_READ_ONLY, true);

        // Sjekker på likhet for å unngå ulik-lengde-match fra query - f.eks. 123 matcher 1234
        @SuppressWarnings("unchecked")
        List<ProsessTaskEntitet> resultList = ((List<ProsessTaskEntitet>) query.getResultList()).stream()
            .filter(pt -> verdi.equals(pt.getPropertyValue(nøkkel)))
            .toList();
        return tilProsessTask(resultList);
    }

    public List<ProsessTaskData> finnAktiveKorrelerte(String nøkkel, Collection<ProsessTaskStatus> statuses) {
        if (statuses == null || statuses.isEmpty() || statuses.stream().anyMatch(ProsessTaskStatus::erKjørt)) {
            throw new IllegalArgumentException("Ugyldig søk etter tasks");
        }
        var prefix = ProsessTaskGruppe.korrelasjonsPrefix(nøkkel) + "%";
        var query = entityManager
            .createQuery("select pt from ProsessTaskEntitet pt where pt.status in (:statuses) and pt.gruppe like :prefix",
                ProsessTaskEntitet.class)
            .setParameter(STATUSES, statuses)
            .setParameter("prefix", prefix)
            .setHint(HibernateHints.HINT_READ_ONLY, true);
        return tilProsessTask(query.getResultList());
    }

    public List<ProsessTaskData> finnAktiveForGruppe(String gruppe) {
        if (gruppe == null) {
            throw new IllegalArgumentException("Ugyldig søk etter tasks");
        }
        var ikkeFerdigStatuser = Arrays.stream(ProsessTaskStatus.values())
            .filter(ProsessTaskStatus::erIkkeKjørt)
            .toList();
        var query = entityManager
            .createQuery("select pt from ProsessTaskEntitet pt where pt.status in(:statuses) and pt.gruppe = :gruppe",
                ProsessTaskEntitet.class)
            .setParameter(STATUSES, ikkeFerdigStatuser)
            .setParameter("gruppe", gruppe);
        return tilProsessTask(query.getResultList());
    }

    public List<ProsessTaskData> finnAlleForAngittSøk(String paramSearchText,
                                                      LocalDate opprettetFraOgMed,
                                                      LocalDate opprettetTilOgMed) {
        if (paramSearchText == null || paramSearchText.isBlank()) {
            throw new IllegalArgumentException("Tom søkestreng");
        }
        // native sql for å håndtere like search for task_parametere felt,
        var query = entityManager
            .createNativeQuery("""
                    SELECT pt.* FROM PROSESS_TASK pt
                    WHERE pt.opprettet_tid > :opprettetFraOgMed AND pt.opprettet_tid < :opprettetTilOgMed
                      AND pt.task_parametere LIKE :likeSearch
                    """, ProsessTaskEntitet.class)
            .setParameter("opprettetFraOgMed", opprettetFraOgMed.minusDays(1))
            .setParameter("opprettetTilOgMed", opprettetTilOgMed.plusDays(1))
            .setParameter("likeSearch", "%"+paramSearchText+"%")
            .setHint(HibernateHints.HINT_READ_ONLY, true);

        @SuppressWarnings("unchecked")
        List<ProsessTaskEntitet> resultList = query.getResultList();
        return tilProsessTask(resultList);
    }

    public int settAlleFeiledeTasksKlar() {
        var query = entityManager.createNativeQuery("""
                UPDATE PROSESS_TASK
                SET status = :status,
                    feilede_forsoek = feilede_forsoek-1,
                    neste_kjoering_etter = :naa,
                    siste_kjoering_feil_kode = NULL,
                    siste_kjoering_feil_tekst = NULL,
                    versjon = versjon + 1
                WHERE STATUS = :feilet
                """)
                .setParameter("naa", LocalDateTime.now())
                .setParameter("status", ProsessTaskStatus.KLAR.getDbKode())
                .setParameter("feilet", ProsessTaskStatus.FEILET.getDbKode());
        return query.executeUpdate();
    }


    public void slettGamleFerdige(LocalDateTime opprettetFør) {
        var query = entityManager.createNativeQuery("DELETE FROM PROSESS_TASK WHERE STATUS = :ferdig AND OPPRETTET_TID < :tid")
                .setParameter("ferdig", ProsessTaskStatus.FERDIG.getDbKode())
                .setParameter("tid", opprettetFør);
        query.executeUpdate();
    }

    public void tømNestePartisjon() {
        var partisjon = "prosess_task_partition_ferdig_" + utledPartisjonsNr(LocalDate.now());
        entityManager.createNativeQuery("TRUNCATE " + partisjon).executeUpdate(); // NOSONAR - denne er OK
    }

    static String utledPartisjonsNr(LocalDate date) {
        var måned = date.plusMonths(1).getMonth().getValue();
        if (måned < 10) {
            return "0" + måned;
        }
        return "" + måned;
    }

    private ProsessTaskData tilProsessTask(ProsessTaskEntitet entitet) {
        var data = entitet.tilProsessTask();
        entityManager.detach(entitet);
        return data;
    }

    private List<ProsessTaskData> tilProsessTask(List<ProsessTaskEntitet> resultList) {
        return resultList.stream().map(this::tilProsessTask).toList();
    }

    void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static void trackTaskLineage(String keyPrefix, ProsessTaskData task) {
        var lineageProps = Set.of(TaskManager.TASK_ID_PROP, TaskManager.TASK_PROP);
        lineageProps.forEach(v -> {
            var prop = MDC.get(v);
            var key = keyPrefix + "." + v;
            if (prop != null && task.getPropertyValue(key) == null) {
                task.setProperty(key, prop);
            }
        });
    }

}
