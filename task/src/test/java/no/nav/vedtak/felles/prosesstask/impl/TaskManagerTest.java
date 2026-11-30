package no.nav.vedtak.felles.prosesstask.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import no.nav.vedtak.felles.prosesstask.JpaPostgresTestcontainerExtension;
import no.nav.vedtak.felles.testutilities.db.EntityManagerAwareTest;

@ExtendWith(JpaPostgresTestcontainerExtension.class)
class TaskManagerTest extends EntityManagerAwareTest {

    private TaskManagerRepositoryImpl taskManagerRepository;

    @BeforeEach
    void setUp() {
        taskManagerRepository = new TaskManagerRepositoryImpl(getEntityManager());
    }

    @Test
    void sjekk_startup() {
        taskManagerRepository.verifyStartup();
    }

    @Test
    void skal_fullfore_paagaende_task_ved_preStop_og_taale_nytt_stopp_ved_contextDestroyed() throws Exception {
        var taskManager = new TaskManager(taskManagerRepository, null, null, null);
        taskManager.configureTaskThreads(1, 2);
        taskManager.setDelayBetweenPolling((int) TimeUnit.MINUTES.toMillis(10));
        taskManager.start();

        var started = new CountDownLatch(1);
        var finish = new CountDownLatch(1);
        var queuedRan = new AtomicBoolean(false);
        var workers = taskManager.getRunTaskService();
        try {
            var running = taskManager.submitTask(new IdentRunnableTask(1L, () -> {
                started.countDown();
                try {
                    finish.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Pågående task ble avbrutt", e);
                }
            }, LocalDateTime.now()));
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            taskManager.submitTask(new IdentRunnableTask(2L, () -> queuedRan.set(true), LocalDateTime.now()));

            var preStop = CompletableFuture.runAsync(taskManager::stop);
            var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!workers.getTaskIds().isEmpty() && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
            assertThat(workers.getTaskIds()).isEmpty();
            assertThat(preStop).isNotDone();
            finish.countDown();
            preStop.get(5, TimeUnit.SECONDS);
            assertThat(running.get(5, TimeUnit.SECONDS)).isTrue();

            taskManager.stop(); // contextDestroyed etter preStop
            assertThat(queuedRan).isFalse();
            assertThat(taskManager.getRunTaskService()).isNull();
        } finally {
            finish.countDown();
            taskManager.stop();
        }
    }
}
