package no.nav.vedtak.felles.prosesstask.api;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

public interface ProsessTaskTjeneste {

    /*
      * Lagrer tasks (lages gruppe for enkeltTask) med tilstand KLAR og returnerer gruppe-id.
      * Det er ikke tillatt å oppdatere eksisterende tasks gjennom lagre.
      */
    String lagre(ProsessTaskGruppe tasks);
    String lagre(ProsessTaskData enkeltTask);

    // Validerer at tasktypen har en implementasjon, eller kastes en VLException.
    void valider(TaskType taskType);

    /*
     * Oppslag på taskId, gruppe, status, eller property-tekst
     * Søk på gruppe vil ikke inkludere tasks med status FERDIG
     * Det er ikke tillatt å kalle finnAlle med status FERDIG
     * Søk etter en tekststreng innen tidsintervall kan ta lang tid - fortrinnsvis interaktiv bruk
     */
    Optional<ProsessTaskData> finn(Long prosessTaskId);
    ProsessTaskData hent(Long prosessTaskId); // Exception hvis ikke funnet

    // Søk på tasks som ikke er kjørt ferdig (FERDIG/KJOERT)
    List<ProsessTaskData> finnAktive();
    List<ProsessTaskData> finnAktive(ProsessTaskStatus... status);
    List<ProsessTaskData> finnAktiveForGruppe(String gruppe);
    List<ProsessTaskData> finnAktiveForTaskType(TaskType taskType);
    List<ProsessTaskData> finnAktiveForTaskType(TaskType taskType, ProsessTaskStatus... status);
    List<ProsessTaskData> finnAktiveForProperty(String nøkkel, String verdi);
    List<ProsessTaskData> finnAktiveForProperty(String nøkkel, String verdi, ProsessTaskStatus... status);
    List<ProsessTaskData> finnAktiveKorrelerte(String nøkkel);
    List<ProsessTaskData> finnAktiveKorrelerte(String nøkkel, ProsessTaskStatus... status);

    // Søk på tasks uansett status, men med property-tekst og tidsintervall. Bør kun brukes interaktivt.
    List<ProsessTaskData> finnAlleMedParameterTekst(String tekst, LocalDate fom, LocalDate tom);

    /*
     * Metoder for status-tilstandshåndtering
     * - Sett en prosesstask uansett tilstand til FERDIG
     * - Setter task på vent på angitt hendelse (KLAR -> VENTER_SVAR)
     * - Tar task av vent ved mottatt hendelse og setter eventuelle properties (VENTER_SVAR -> KLAR)
     * - Marker en ventende task som feilet og fjerner hendelse-property så ny full kjøring mulig (VENTER_SVAR -> FEILET)
     * - Sett en task med tilstand FEILET klar til kjøring
     */
    void setProsessTaskFerdig(Long prosessTaskId);
    void venterHendelse(Long prosessTaskId, String hendelse);
    void mottaHendelse(Long prosessTaskId, String hendelse, Properties properties);
    void setVentendeTaskFeilet(Long prosessTaskId, String feilmelding);
    void setProsessTaskKlar(Long prosessTaskId);

    /*
     * Setter alle feilete tasks til KLAR for nytt forsøk
     */
    int restartAlleFeiledeTasks();

    /*
     * Slett ett år gamle tasks for hhv Oracle (slettÅrsgamleFerdige) og Postgres (tømNestePartisjon - antatt partisjoner)
     */
    void slettÅrsgamleFerdige();
    void slettFerdigeEldreEnn(LocalDateTime opprettetFør);
    void tømNestePartisjon();

}
