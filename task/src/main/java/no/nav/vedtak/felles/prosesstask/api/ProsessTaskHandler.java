package no.nav.vedtak.felles.prosesstask.api;

/**
 * Implementerer en ProsessTask. Klasser som implementerer må også annoteres med {@link ProsessTask} for å angi type.
 */
@FunctionalInterface
public interface ProsessTaskHandler {
    /*
     * Kalles fra rammeverket med ActiveRequestContext, Transactional og MDC satt.
     */
    void doTask(ProsessTaskData prosessTaskData);
}
