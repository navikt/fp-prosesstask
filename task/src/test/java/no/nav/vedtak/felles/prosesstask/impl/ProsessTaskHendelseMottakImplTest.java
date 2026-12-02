package no.nav.vedtak.felles.prosesstask.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Properties;

import org.assertj.core.api.Assertions;
import org.hibernate.exception.JDBCConnectionException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import no.nav.vedtak.felles.prosesstask.JpaPostgresTestcontainerExtension;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.felles.testutilities.db.EntityManagerAwareTest;
import no.nav.vedtak.log.util.MemoryAppender;

@ExtendWith(JpaPostgresTestcontainerExtension.class)
class ProsessTaskHendelseMottakImplTest extends EntityManagerAwareTest {

    private static final String HENDELSE_KEY = "ØKONOMI_OPPDRAG_KVITTERING";
    private static final TaskType TASK_TYPE = new TaskType("hendelse.test");

    private MemoryAppender logSniffer = MemoryAppender.sniff(TaskManager.class);

    private ProsessTaskTjeneste prosessTaskTjeneste;
    private ProsessTaskRepository repo;
    private TaskManagerRepositoryImpl taskManagerRepo;
    private Long ventendeTaskId;
    private Long klarTaskId;

    @AfterEach
    void afterEach() {
        var logger = (Logger) LoggerFactory.getLogger(TaskManager.class);
        logger.detachAppender(logSniffer.getName());
    }

    @BeforeEach
    void setUp() {
        repo = new ProsessTaskRepository(getEntityManager(), null);
        taskManagerRepo = new TaskManagerRepositoryImpl(getEntityManager());
        prosessTaskTjeneste = new ProsessTaskTjenesteImpl(repo);

        var ventendeTask = ProsessTaskData.forTaskType(TASK_TYPE);
        repo.lagre(ventendeTask);
        prosessTaskTjeneste.venterHendelse(ventendeTask.getId(), HENDELSE_KEY);
        ventendeTaskId = ventendeTask.getId();

        var klarTask = ProsessTaskData.forTaskType(TASK_TYPE);
        repo.lagre(klarTask);
        klarTaskId = klarTask.getId();
        repo.flushAndClear();
    }

    @Test
    void testMottaHendelseHappyDay() {
        var props = new Properties();
        props.setProperty("ekstra", "verdi");

        prosessTaskTjeneste.mottaHendelse(ventendeTaskId, HENDELSE_KEY, props);
        repo.flushAndClear();

        var oppdatert = prosessTaskTjeneste.hent(ventendeTaskId);
        assertThat(oppdatert.getStatus()).isEqualTo(ProsessTaskStatus.KLAR);
        assertThat(oppdatert.getVentetHendelse()).contains(HENDELSE_KEY);
        assertThat(oppdatert.getPropertyValue("ekstra")).isEqualTo("verdi");
    }

    @Test
    void testMottaHendelseUkjentTask() {
        assertThrows(NullPointerException.class, () -> prosessTaskTjeneste.mottaHendelse(null, HENDELSE_KEY, null));
    }

    @Test
    void testMottaUventetHendelse() {
        assertThrows(IllegalStateException.class, () -> prosessTaskTjeneste.mottaHendelse(ventendeTaskId, "UKJENT", null));
    }

    @Test
    void testMottaHendelseITaskSomIkkeVenter() {
        assertThrows(IllegalStateException.class, () -> prosessTaskTjeneste.mottaHendelse(klarTaskId, HENDELSE_KEY, null));
    }

    @Test
    void skal_logge_transient_feil_under_polling() {
        var taskManager = new TaskManager(taskManagerRepo, null, null, null) {
            @Override
            protected List<IdentRunnable> pollForAvailableTasks() {
                throw new JDBCConnectionException("NOT AVAILABLE!", null);
            }
        };

        taskManager.new PollAvailableTasks().run();

        Assertions.assertThat(logSniffer.search("PT-739415", ch.qos.logback.classic.Level.WARN)).isNotEmpty();

    }

    @Test
    void skal_logge_annen_feil_under_polling() {
        var taskManager = new TaskManager(taskManagerRepo, null, null, null) {
            @Override
            protected List<IdentRunnable> pollForAvailableTasks() {
                throw new RuntimeException("HERE BE DRAGONS!");
            }
        };

        taskManager.new PollAvailableTasks().run();

        Assertions.assertThat(logSniffer.search("PT-996896", ch.qos.logback.classic.Level.WARN)).isNotEmpty();

    }
}
