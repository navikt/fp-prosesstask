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

public class ProsessTaskGruppe {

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

    // For tilfelle med ordning over en nøkkel som fx saksnummer, behandlingUuid, etc.
    public static ProsessTaskGruppe forGlobalRekkefølge(String nøkkel) {
        Objects.requireNonNull(nøkkel, "nøkkel");
        var gruppe = new ProsessTaskGruppe(nøkkel);
        gruppe.sekvensNr = Instant.now().toEpochMilli();
        return gruppe;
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
        this.getTasks().forEach(e -> e.task().setBehandling(saksnummer, behandlingId));
    }

    public void setBehandling(String saksnummer, UUID behandlingUuid, Long behandlingId) {
        this.getTasks().forEach(e -> e.task().setBehandling(saksnummer, behandlingUuid, behandlingId));
    }

    public void setFagsak(String saksnummer) {
        this.getTasks().forEach(e -> e.task().setFagsak(saksnummer));
    }

    // For bruk der FagsakProsessTask ikke er aktuell
    public void setBehandlingUuid(UUID behandlingUuid) {
        this.getTasks().forEach(e -> e.task().setBehandlingUuid(behandlingUuid));
    }

    public void setSaksnummer(String saksnummer) {
        this.getTasks().forEach(e -> e.task().setSaksnummer(saksnummer));
    }

    public void setCallId(String callId) {
        setProperty(CallId.CALL_ID, callId);
    }

    public boolean harCallId() {
        return tasks.isEmpty() || tasks.stream().map(Entry::task).allMatch(ProsessTaskData::harCallId);
    }

    public void setProperty(String key, String value) {
        props.put(key, value);
        for (Entry pt : tasks) {
            // skriv til tidligere lagt til (overskriver evt. tidligere verdier.)
            pt.task.setProperty(key, value);
        }
    }

}
