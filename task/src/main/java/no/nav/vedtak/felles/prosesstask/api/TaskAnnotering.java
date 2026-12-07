package no.nav.vedtak.felles.prosesstask.api;

import java.util.Optional;

public record TaskAnnotering(TaskType taskType, int prioritet) {

    public static TaskAnnotering forProsessTask(Class<? extends ProsessTaskHandler> clazz) {
        var annotering = Optional.ofNullable(clazz.getAnnotation(ProsessTask.class))
            .orElseThrow(() -> new IllegalArgumentException("Mangler @ProsessTask på " + clazz.getName()));
        return new TaskAnnotering(new TaskType(annotering.value()), annotering.prioritet());
    }
}
