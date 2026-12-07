package no.nav.vedtak.felles.prosesstask.api;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public class ProsessTaskGruppe {

    private static final String KORRELASJON_SKILLETEGN = "Z";
    private static final Pattern VALID_KORRELASJON_NØKKEL = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9-]*$");

    private long sekvensNr;
    private final List<Entry> tasks = new ArrayList<>();

    private final String gruppeNavn;
    private final Map<String, String> props = new HashMap<>();

    private ProsessTaskGruppe(String gruppeNavn) {
        Objects.requireNonNull(gruppeNavn, "gruppeNavn");
        this.gruppeNavn = gruppeNavn;
    }

    public ProsessTaskGruppe() {
        this(UUID.randomUUID().toString());
    }

    public ProsessTaskGruppe(ProsessTaskData data) {
        this(data.getGruppe() != null ? data.getGruppe() : UUID.randomUUID().toString());
        // behold sekvens hvis satt fra før, ellers sett til 1
        sekvensNr = data.getSekvens() != null ? data.getSekvens() : ++sekvensNr;
        leggTil(data);
    }

    // For eksplisitt oppretting av korrelert gruppe med oppgitt nøkkel (f.eks. saksnummer)
    public static ProsessTaskGruppe forKorrelertGruppeRekkefølge(String nøkkel) {
        return new ProsessTaskGruppe(korrelertGruppeNavn(nøkkel));
    }

    // For tilfelle med ordning over en nøkkel som fx saksnummer, behandlingUuid, etc.
    public static ProsessTaskGruppe forGlobalRekkefølge(String nøkkel) {
        Objects.requireNonNull(nøkkel, "nøkkel");
        var gruppe = new ProsessTaskGruppe(nøkkel);
        gruppe.sekvensNr = Instant.now().toEpochMilli();
        return gruppe;
    }

    static String korrelertGruppeNavn(String nøkkel) {
        return korrelasjonsPrefix(nøkkel) + UUID.randomUUID();
    }

    public static String korrelasjonsPrefix(String nøkkel) {
        if (nøkkel == null || nøkkel.isBlank() || !VALID_KORRELASJON_NØKKEL.matcher(nøkkel).matches()) {
            throw new IllegalArgumentException("Ugyldig korrelasjonsnøkkel: " + nøkkel);
        }
        return KORRELASJON_SKILLETEGN + nøkkel + KORRELASJON_SKILLETEGN;
    }

    public List<Entry> getTasks() {
        return Collections.unmodifiableList(tasks);
    }

    /**
     * Legger til ny {@link ProsessTaskData}. Vil kjøres når foregående er ferdig kjørt. Hvis foregående feiler, vil
     * prosessen stoppe opp til det er løst.
     */
    public ProsessTaskGruppe addNesteSekvensiell(ProsessTaskData prosessTask) {
        sekvensNr++;
        leggTil(prosessTask);
        return this;
    }

    /**
     * støtter p.t. bare enkle fork-join (ikke multiple branch / sekvensielle steg sammensatt).
     */
    public ProsessTaskGruppe addNesteParallell(ProsessTaskData... prosessTasks) {
        sekvensNr++;
        for (ProsessTaskData pt : prosessTasks) {
            // alle får samme sekvensnr
            leggTil(pt);
        }
        return this;
    }

    private void leggTil(ProsessTaskData pt) {
        // kopier ned props til tasks siden de lagrer dette.
        props.forEach(pt::setProperty);
        pt.setGruppe(gruppeNavn);
        pt.setSekvens(sekvensNr);

        tasks.add(new Entry(sekvensNr, pt));
    }

    public ProsessTaskGruppe addNesteParallell(Collection<ProsessTaskData> prosessTasks) {
        sekvensNr++;
        for (ProsessTaskData pt : prosessTasks) {
            leggTil(pt);
        }
        return this;
    }

    public static record Entry(Long sekvens, ProsessTaskData task) {}

    // FagsakId med inntil videre pga FagsakProsessTask i enkelte apps
    public void setBehandling(String saksnummer, Long behandlingId) {
        this.setSaksnummer(saksnummer);
        this.setBehandlingId(behandlingId);
    }

    public void setBehandling(String saksnummer, UUID behandlingUuid, Long behandlingId) {
        this.setSaksnummer(saksnummer);
        this.setBehandlingUuid(behandlingUuid);
        this.setBehandlingId(behandlingId);
    }

    public void setFagsak(String saksnummer) {
        this.setSaksnummer(saksnummer);
    }

    public void setBehandlingUuid(UUID behandlingUuid) {
        Objects.requireNonNull(behandlingUuid, CommonTaskProperties.BEHANDLING_UUID);
        this.setProperty(CommonTaskProperties.BEHANDLING_UUID, behandlingUuid.toString());
    }

    public void setBehandlingId(Long behandlingId) {
        Objects.requireNonNull(behandlingId, CommonTaskProperties.BEHANDLING_ID);
        this.setProperty(CommonTaskProperties.BEHANDLING_ID, behandlingId.toString());
    }

    public void setSaksnummer(String saksnummer) {
        Objects.requireNonNull(saksnummer, CommonTaskProperties.SAKSNUMMER);
        if (!CommonTaskProperties.VALID_SAKSNUMMER.matcher(saksnummer).matches()) {
            throw new IllegalArgumentException("Ugyldig saksnummer: " + saksnummer);
        }
        this.setProperty(CommonTaskProperties.SAKSNUMMER, saksnummer);
    }

    public void setCallId(String callId) {
        setProperty(CallId.CALL_ID, callId);
    }

    public boolean harCallId() {
        return tasks.isEmpty() || tasks.stream().map(Entry::task).allMatch(ProsessTaskData::harCallId);
    }

    public void setProperty(String key, String value) {
        if (ProsessTaskData.isInvalidKey(key)) {
            throw new IllegalArgumentException("Invalid key:" + key);
        }
        props.put(key, value);
        for (Entry pt : tasks) {
            // skriv til tidligere lagt til (overskriver evt. tidligere verdier.)
            pt.task.setProperty(key, value);
        }
    }

}
