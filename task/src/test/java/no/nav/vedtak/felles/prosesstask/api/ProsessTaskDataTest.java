package no.nav.vedtak.felles.prosesstask.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProsessTaskDataTest {

    private static final TaskType ORIGINALTYPE = new TaskType("ORIGINALTYPE");

    private ProsessTaskData original;

    @BeforeEach
    void oppsett() {
        original = new ProsessTaskData(ORIGINALTYPE);
    }

    @Test
    void testVenterIkkePåHendelse() {
        // Arrange
        // Act
        // Assert
        var venterPå = original.getVentetHendelse();
        assertThat(venterPå).isEmpty();
    }

}
