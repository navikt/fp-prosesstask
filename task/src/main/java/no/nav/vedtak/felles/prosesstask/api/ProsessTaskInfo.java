package no.nav.vedtak.felles.prosesstask.api;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

/**
 * Representerer read-only data om en {@link ProsessTask}.
 */
public interface ProsessTaskInfo {

    /*
     * Generell informasjon og domenedata
     */
    TaskType taskType();

    ProsessTaskStatus getStatus();

    String getPayloadAsString();

    Properties getProperties();

    String getPropertyValue(String key);

    /*
     * Kjøretidsinformasjon
     */
    String getGruppe();

    Long getSekvens();

    int getPrioritet();

    LocalDateTime getNesteKjøringEtter();

    LocalDateTime getSistKjørt();

    String getSisteKjøringServerProsess();

    /*
     * Failrelatert informasjon
     */
    String getSisteFeil();

    String getSisteFeilKode();

    int getAntallFeiledeForsøk();

    /*
     * Internt
     */
    Long getId();

    LocalDateTime getOpprettetTid();

    /*
     * Disse er @Deprecated bør flyttes til applikasjon der de kan mappes til aktuelle valuetypes
     */
    default String getAktørId() {
        return getPropertyValue(CommonTaskProperties.AKTØR_ID);
    }

    default String getSaksnummer() {
        return getPropertyValue(CommonTaskProperties.SAKSNUMMER);
    }

    default Long getBehandlingIdAsLong() {
        return Optional.ofNullable(getPropertyValue(CommonTaskProperties.BEHANDLING_ID)).map(Long::valueOf).orElse(null);
    }

    default UUID getBehandlingUuid() {
        return Optional.ofNullable(getPropertyValue(CommonTaskProperties.BEHANDLING_UUID)).map(UUID::fromString).orElse(null);
    }

    default Optional<String> getVentetHendelse() {
        return Optional.ofNullable(getPropertyValue(CommonTaskProperties.HENDELSE));
    }
}
