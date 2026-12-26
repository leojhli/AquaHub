package app.swimclub.times;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import app.swimclub.web.InvalidInputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SwimClockTest {

    @ParameterizedTest
    @CsvSource({"28.31, 2831, 28.31", "1:02.45, 6245, 1:02.45", "28.3, 2830, 28.30", "62.45, 6245, 1:02.45",
        "17:05, 102500, 17:05.00", "1:02.05, 6205, 1:02.05"})
    void readsAndWritesTimes(String written, int cs, String formatted) {
        assertEquals(cs, SwimClock.parse(written));
        assertEquals(formatted, SwimClock.format(cs));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "1:75.00", "1:02.456", "-28.31", "1:02:45", "28,31"})
    void refusesAnythingElse(String written) {
        assertThrows(InvalidInputException.class, () -> SwimClock.parse(written));
    }

    @Test
    void refusesTimesFasterThanAnyoneHasSwum() {
        assertThrows(InvalidInputException.class, () -> SwimClock.checkPlausible(1245, 100));
        assertDoesNotThrow(() -> SwimClock.checkPlausible(1990, 50));
    }
}
