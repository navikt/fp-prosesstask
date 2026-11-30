package no.nav.vedtak.felles.prosesstask.api;

/**
 * Status for en prosesstask. Enum-navnene lagres direkte i databasen (PROSESS_TASK.STATUS) og må ikke endres.
 */
public enum ProsessTaskStatus {

    KLAR,
    KJOERT,
    FERDIG,
    VENTER_SVAR,
    FEILET
    ;

    public String getDbKode() {
        return this.name();
    }


    public boolean erKjørt() {
        return this == FERDIG || this == KJOERT;
    }

    public boolean erIkkeFerdig() {
        return this != FERDIG;
    }

    public boolean erIkkeKjørt() {
        return this != FERDIG && this != KJOERT;
    }
}
