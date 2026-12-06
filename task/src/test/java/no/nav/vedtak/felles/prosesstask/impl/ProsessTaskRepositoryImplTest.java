package no.nav.vedtak.felles.prosesstask.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import no.nav.vedtak.felles.prosesstask.JpaPostgresTestcontainerExtension;
import no.nav.vedtak.felles.prosesstask.api.CommonTaskProperties;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskGruppe;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.felles.testutilities.db.EntityManagerAwareTest;

@ExtendWith(JpaPostgresTestcontainerExtension.class)
class ProsessTaskRepositoryImplTest extends EntityManagerAwareTest {

    private static final TaskType TASK_TYPE = new TaskType("hello.world");
    private static final TaskType TASK_TYPE_2 = new TaskType("hello.world2");

    private static final LocalDateTime NÅ = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
    private final LocalDateTime nesteKjøringEtter = NÅ.plusHours(1);

    private ProsessTaskRepository prosessTaskRepository;

    @BeforeEach
    void setUp() {
        prosessTaskRepository = new ProsessTaskRepository(getEntityManager(), null);

        lagTestData();
    }

    @Test
    void test_ingen_match_innenfor_et_kjøretidsintervall() {
        List<ProsessTaskStatus> statuser = Arrays.stream(ProsessTaskStatus.values()).filter(ProsessTaskStatus::erIkkeFerdig).toList();
        List<ProsessTaskData> prosessTaskData = prosessTaskRepository.finnAktive(statuser);

        Assertions.assertThat(prosessTaskData).hasSize(5);
    }

    @Test
    void test_skal_finne_tasks_som_matcher_angitt_søk() {

        List<ProsessTaskStatus> statuser = List.of(ProsessTaskStatus.VENTER_SVAR);
        List<ProsessTaskData> prosessTaskData = prosessTaskRepository.finnAktive(statuser);

        Assertions.assertThat(prosessTaskData).hasSize(1);
    }

    @Test
    void test_restart_alle() {
        int restartet = prosessTaskRepository.settAlleFeiledeTasksKlar();

        Assertions.assertThat(restartet).isEqualTo(1);
    }

    @Test
    void test_finn_ukjent_id_returnerer_null() {
        Assertions.assertThat(prosessTaskRepository.finn(-999L)).isEmpty();
    }

    @Test
    void test_hent_ukjent_id_gir_exception() {
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.hent(-999L)).isInstanceOf(Exception.class);
    }


    @Test
    void test_søk() {
        var tasks = prosessTaskRepository.finnAlleForAngittSøk(CommonTaskProperties.BEHANDLING_ID + "=2", LocalDate.now().minusMonths(1), LocalDate.now());

        Assertions.assertThat(tasks).hasSize(6);
    }

    @Test
    void test_tøm_neste_partisjon() {
        var nestePartisjon = ProsessTaskRepository.utledPartisjonsNr(LocalDate.now());
        lagFerdigTaskIPartisjon(nestePartisjon);
        lagFerdigTaskIPartisjon(nestePartisjon);

        prosessTaskRepository.tømNestePartisjon();

        Assertions.assertThat(antallRader("SELECT count(*) FROM prosess_task_partition_ferdig_" + nestePartisjon)).isZero();
        // FERDIG-tasken fra lagTestData ligger i inneværende måneds partisjon og skal ikke røres
        Assertions.assertThat(antallRader("SELECT count(*) FROM prosess_task WHERE status = 'FERDIG'")).isEqualTo(1);
    }

    private void lagFerdigTaskIPartisjon(String partisjonsNr) {
        getEntityManager().createNativeQuery(
                "INSERT INTO prosess_task (id, task_type, status, partition_key) VALUES (nextval('seq_prosess_task'), :taskType, 'FERDIG', :partisjon)")
            .setParameter("taskType", TASK_TYPE.value())
            .setParameter("partisjon", partisjonsNr)
            .executeUpdate();
    }

    private long antallRader(String sql) {
        return ((Number) getEntityManager().createNativeQuery(sql).getSingleResult()).longValue();
    }

    private void lagTestData() {
        lagre(lagTestEntitet(ProsessTaskStatus.FERDIG, NÅ.minusHours(2), TASK_TYPE));
        lagre(lagTestEntitet(ProsessTaskStatus.KJOERT, NÅ.minusMinutes(59), TASK_TYPE));
        lagre(lagTestEntitet(ProsessTaskStatus.VENTER_SVAR, NÅ.minusHours(3), TASK_TYPE));
        lagre(lagTestEntitet(ProsessTaskStatus.FEILET, NÅ.minusHours(4), TASK_TYPE));
        lagre(lagTestEntitet(ProsessTaskStatus.KLAR, NÅ.minusHours(5), TASK_TYPE));
        lagre(lagTestEntitet(ProsessTaskStatus.KLAR, NÅ.minusHours(6), TASK_TYPE_2));
        flushAndClear();
    }

    private void flushAndClear() {
        var em = getEntityManager();
        em.flush();
        em.clear();
    }

    private void lagre(Object entity) {
        var em = getEntityManager();
        em.persist(entity);
    }

    private ProsessTaskEntitet lagTestEntitet(ProsessTaskStatus status, LocalDateTime sistKjørt, TaskType taskType) {
        ProsessTaskData data = ProsessTaskData.forTaskType(taskType);
        data.setPayload("payload");
        data.setSisteKjøringServerProsess("prossess-123");
        data.setSisteFeilKode("feilkode-123");
        data.setSisteFeil("siste-feil");
        data.setAntallFeiledeForsøk(2);
        data.setBehandling("345", 2L);
        data.setGlobalRekkefølge("gruppe");
        data.setNesteKjøringEtter(nesteKjøringEtter);
        data.setPrioritet(2);

        if (sistKjørt != null) {
            data.setSistKjørt(sistKjørt);
        }

        ProsessTaskEntitet pte = new ProsessTaskEntitet();
        pte.kopierFraNy(data);
        pte.setOpprettetTid(LocalDateTime.now());
        pte.setStatus(status);
        return pte;
    }

    @Test
    void test_lagre_avviser_eksisterende_eller_feil_status() {
        var eksisterende = prosessTaskRepository.finnAktive(List.of(ProsessTaskStatus.KLAR)).getFirst();
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.lagre(eksisterende))
            .isInstanceOf(IllegalArgumentException.class);

        var ikkeKlar = ProsessTaskData.forTaskType(TASK_TYPE);
        ikkeKlar.setStatus(ProsessTaskStatus.FEILET);
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.lagre(ikkeKlar))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void test_tilstandsoverganger_og_invarianter() {
        var task = ProsessTaskData.forTaskType(TASK_TYPE);
        prosessTaskRepository.lagre(task);
        flushAndClear();

        // KLAR -> VENTER_SVAR -> FEILET (fjerner hendelse, øker feiledeForsøk, setter feilmelding)
        prosessTaskRepository.venterHendelse(task.getId(), "TEST_HENDELSE");
        flushAndClear();
        var ventende = prosessTaskRepository.hent(task.getId());
        Assertions.assertThat(ventende.getStatus()).isEqualTo(ProsessTaskStatus.VENTER_SVAR);
        Assertions.assertThat(ventende.getVentetHendelse()).contains("TEST_HENDELSE");

        prosessTaskRepository.setVentendeTaskFeilet(task.getId(), "Negativ kvittering");
        flushAndClear();
        var feilet = prosessTaskRepository.hent(task.getId());
        Assertions.assertThat(feilet.getStatus()).isEqualTo(ProsessTaskStatus.FEILET);
        Assertions.assertThat(feilet.getVentetHendelse()).isEmpty();
        Assertions.assertThat(feilet.getSisteFeil()).isEqualTo("Negativ kvittering");
        Assertions.assertThat(feilet.getAntallFeiledeForsøk()).isEqualTo(1);

        // FEILET -> KLAR (flaggProsessTaskForRestart)
        prosessTaskRepository.setProsessTaskKlar(task.getId());
        flushAndClear();
        var restartet = prosessTaskRepository.hent(task.getId());
        Assertions.assertThat(restartet.getStatus()).isEqualTo(ProsessTaskStatus.KLAR);
        Assertions.assertThat(restartet.getSisteFeil()).isNull();
        Assertions.assertThat(restartet.getAntallFeiledeForsøk()).isZero();

        // KLAR -> KJOERT (setProsessTaskFerdig), deretter kan den ikke gjenåpnes
        var taskId = task.getId();
        prosessTaskRepository.setProsessTaskFerdig(taskId);
        flushAndClear();
        Assertions.assertThat(prosessTaskRepository.hent(taskId).getStatus()).isEqualTo(ProsessTaskStatus.KJOERT);
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.setProsessTaskKlar(taskId))
            .isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.venterHendelse(taskId, "H"))
            .isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.setVentendeTaskFeilet(taskId, "feil"))
            .isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(() -> prosessTaskRepository.setProsessTaskFerdig(taskId))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void test_sekvens_formatering_og_lesing() {
        var nå = Instant.now().toEpochMilli();
        var liten = ProsessTaskData.forTaskType(TASK_TYPE);
        var stor = ProsessTaskData.forTaskType(TASK_TYPE);
        stor.setGlobalRekkefølge("gruppe");
        prosessTaskRepository.lagre(liten);
        prosessTaskRepository.lagre(stor);
        flushAndClear();

        Assertions.assertThat(hentRawSekvens(liten.getId())).isEqualTo("0000000001");
        Assertions.assertThat(hentRawSekvens(stor.getId())).hasSize(19);

        Assertions.assertThat(prosessTaskRepository.hent(liten.getId()).getSekvens()).isEqualTo(1L);
        Assertions.assertThat(prosessTaskRepository.hent(stor.getId()).getSekvens()).isGreaterThanOrEqualTo(nå);
        Assertions.assertThat(prosessTaskRepository.hent(stor.getId()).getSekvens()).isLessThanOrEqualTo(Instant.now().toEpochMilli());

        // Legacy upaddet rad i DB leses som Long
        Assertions.assertThat(ProsessTaskEntitet.parseSekvens("1")).isEqualTo(1L);
    }

    private String hentRawSekvens(Long id) {
        return (String) getEntityManager().createNativeQuery("SELECT task_sekvens FROM prosess_task WHERE id = :id")
            .setParameter("id", id)
            .getSingleResult();
    }

    @Test
    void test_finn_korrelerte_aktive() {
        var korrelertSingleton = ProsessTaskData.forTaskType(TASK_TYPE);
        korrelertSingleton.setSaksnummer("123");
        korrelertSingleton.setKorrelertGruppeRekkefølge("123");
        prosessTaskRepository.lagre(korrelertSingleton);

        var korrelertGruppe = ProsessTaskGruppe.forKorrelertGruppeRekkefølge("123")
            .addNesteSekvensiell(ProsessTaskData.forTaskType(TASK_TYPE));
        prosessTaskRepository.lagre(korrelertGruppe);

        // Skal IKKE matche: prefiks-overlapp (1234) og ikke-korrelert med samme saksnummer
        var annenSak = ProsessTaskData.forTaskType(TASK_TYPE);
        annenSak.setSaksnummer("1234");
        annenSak.setKorrelertGruppeRekkefølge("1234");
        prosessTaskRepository.lagre(annenSak);

        var ikkeKorrelert = ProsessTaskData.forTaskType(TASK_TYPE);
        ikkeKorrelert.setSaksnummer("123");
        prosessTaskRepository.lagre(ikkeKorrelert);

        flushAndClear();

        var aktive = List.of(ProsessTaskStatus.KLAR, ProsessTaskStatus.FEILET, ProsessTaskStatus.VENTER_SVAR);
        var funnet123 = prosessTaskRepository.finnAktiveKorrelerte("123", aktive);
        Assertions.assertThat(funnet123)
            .extracting(ProsessTaskData::getId)
            .containsExactlyInAnyOrder(korrelertSingleton.getId(), korrelertGruppe.getTasks().getFirst().task().getId());
    }

    @Test
    void test_finn_alle_for_parameter_nøkkel_og_verdi() {
        var match = ProsessTaskData.forTaskType(TASK_TYPE);
        match.setProperty("eksternId", "123");
        prosessTaskRepository.lagre(match);

        var prefiksOverlapp = ProsessTaskData.forTaskType(TASK_TYPE);
        prefiksOverlapp.setProperty("eksternId", "1234");
        prosessTaskRepository.lagre(prefiksOverlapp);

        var annenNøkkel = ProsessTaskData.forTaskType(TASK_TYPE);
        annenNøkkel.setProperty("annenEksternId", "123");
        prosessTaskRepository.lagre(annenNøkkel);

        flushAndClear();

        var aktive = List.of(ProsessTaskStatus.KLAR, ProsessTaskStatus.FEILET, ProsessTaskStatus.VENTER_SVAR);
        var funnet = prosessTaskRepository.finnAktiveForProperty("eksternId", "123", aktive);
        Assertions.assertThat(funnet)
            .extracting(ProsessTaskData::getId)
            .containsExactly(match.getId());
    }

}
