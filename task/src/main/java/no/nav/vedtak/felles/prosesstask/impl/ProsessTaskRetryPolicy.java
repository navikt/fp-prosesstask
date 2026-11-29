package no.nav.vedtak.felles.prosesstask.impl;

public final class ProsessTaskRetryPolicy {

    private final int maxFailedRuns;
    private final int firstDelay;
    private final int thenDelay;

    public ProsessTaskRetryPolicy(int maxFailedRuns, int firstDelay, int thenDelay) {
        this.maxFailedRuns = Math.max(maxFailedRuns, 1); // Initial run failed
        this.firstDelay = Math.max(firstDelay, 0);
        this.thenDelay = Math.max(thenDelay, 0);
    }

    public boolean retryTask(int numFailedRuns) {
        return numFailedRuns < maxFailedRuns;
    }

    public int secondsToNextRun(int numFailedRuns) {
        if (numFailedRuns >= maxFailedRuns) {
            throw new IllegalArgumentException("Max number of runs exceeded");
        }
        if (numFailedRuns < 1) {
            return 0;
        } else if (numFailedRuns == 1) {
            return firstDelay;
        } else {
            return (numFailedRuns - 1) * thenDelay;
        }
    }

}
