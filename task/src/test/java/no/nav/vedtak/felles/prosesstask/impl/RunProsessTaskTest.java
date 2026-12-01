package no.nav.vedtak.felles.prosesstask.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import no.nav.vedtak.felles.prosesstask.JpaPostgresTestcontainerExtension;
import no.nav.vedtak.felles.prosesstask.api.ProsessTask;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskDataBuilder;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskDispatcher;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskHandler;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskStatus;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.felles.testutilities.cdi.CdiAwareExtension;
import no.nav.vedtak.felles.testutilities.db.NonTransactional;

@NonTransactional
@ExtendWith({JpaPostgresTestcontainerExtension.class, CdiAwareExtension.class})
class RunProsessTaskTest {

    private static final TaskType OPPFØLGING = new TaskType("test.oppfølging");
    private final String gruppe = UUID.randomUUID().toString();

    @Inject
    private TaskManager taskManager;

    @Inject
    private DefaultProsessTaskDispatcher defaultDispatcher;

    private ProsessTaskDispatcher originalDispatcher;
    private EntityManagerFactory emf;
    private Long taskId;

    @BeforeEach
    void setUp(EntityManager em) {
        emf = em.getEntityManagerFactory();
        var task = ProsessTaskDataBuilder.forProsessTask(LokalHandler.class).medGruppe(gruppe)
            .medNesteKjøringEtter(LocalDateTime.now().minusMinutes(1)).build();
        emf.runInTransaction(tx -> new ProsessTaskRepository(tx, null).lagre(task));
        taskId = task.getId();
        originalDispatcher = taskManager.getTaskDispatcher();
        taskManager.setProsessTaskDispatcher(defaultDispatcher);
        taskManager.configureTaskThreads(1, 1);
        taskManager.startTaskThreads();
    }

    @AfterEach
    void tearDown() {
        taskManager.stop();
        taskManager.setProsessTaskDispatcher(originalDispatcher);
        emf.runInTransaction(tx -> tx.createQuery("delete from ProsessTaskEntitet where gruppe = :gruppe")
            .setParameter("gruppe", gruppe).executeUpdate());
    }

    @Test
    void skal_committe_plukk_før_task_sendes_til_worker() throws Exception {
        pollTask();
        emf.runInTransaction(em -> assertThat(em.createNativeQuery("select siste_kjoering_plukk_ts from prosess_task where id = :id")
            .setParameter("id", taskId).getSingleResult()).isNotNull());
    }

    @Test
    void skal_kjøre_task_på_workertråd() throws Exception {
        var tråd = new AtomicReference<Thread>();
        taskManager.setProsessTaskDispatcher(new BasicCdiProsessTaskDispatcher() {
            @Override
            public void dispatch(ProsessTaskData task) {
                tråd.set(Thread.currentThread());
            }
        });
        kjørTask();
        assertThat(tråd.get()).isNotNull().isNotSameAs(Thread.currentThread());
    }

    @Test
    void skal_committe_både_handlers_oppfølgingstask_og_status_på_kjørt_task() throws Exception {
        kjørTask();
        emf.runInTransaction(em -> {
            assertThat(em.find(ProsessTaskEntitet.class, taskId).getStatus()).isEqualTo(ProsessTaskStatus.KJOERT);
            assertThat(em.createQuery("select t.taskType from ProsessTaskEntitet t where t.gruppe = :gruppe and t.id <> :id", String.class)
                .setParameter("gruppe", gruppe).setParameter("id", taskId).getResultList()).containsExactly(OPPFØLGING.value());
        });
    }

    private IdentRunnable pollTask() throws Exception {
        var tasks = CompletableFuture.supplyAsync(taskManager::pollForAvailableTasks).get(10, TimeUnit.SECONDS);
        assertThat(tasks).singleElement().extracting(IdentRunnable::getId).isEqualTo(taskId);
        return tasks.getFirst();
    }

    private void kjørTask() throws Exception {
        taskManager.submitTask(pollTask()).get(10, TimeUnit.SECONDS);
    }

    @ProsessTask("test.lokalHandler")
    static class LokalHandler implements ProsessTaskHandler {
        @Inject
        ProsessTaskRepository repo;

        @Override
        public void doTask(ProsessTaskData data) {
            repo.lagre(ProsessTaskDataBuilder.forTaskType(OPPFØLGING).medGruppe(data.getGruppe()).build());
        }
    }
}
