package net.faetouched.fixes.fix.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class FlightNumbersTest {

    /** Every number other than it ships, so that none can stand for another. */
    private static final FlightNumbers OTHER = FlightNumbers.of(15, 21, 31, 9, 0.5, 0.06, 7, 1.3);

    @Test
    void theyArriveAsTheyWereSent() {
        for (FlightNumber n : FlightNumber.values()) assertFalse(OTHER.get(n) == n.shipped(), n + " is as it ships, so this test says nothing about it");
        final ByteBuf wire = Unpooled.buffer();
        FlightMessage.CODEC.encode(wire, new FlightMessage(OTHER));
        assertEquals(OTHER, FlightMessage.CODEC.decode(wire).numbers());
        assertEquals(0, wire.readableBytes());
    }

    /** A server's message is never trusted further than the file is. */
    @Test
    void whatIsNotAllowedIsAsItShips() {
        assertEquals(FlightNumbers.SHIPPED, FlightNumbers.of(0, -1, Double.NaN, Double.POSITIVE_INFINITY, 1, 0, 0, 0));
        assertEquals(FlightNumbers.SHIPPED, FlightNumbers.of());
        assertThrows(IllegalArgumentException.class, () -> OTHER.with(FlightNumber.CLIMB, 0));
    }

    @Test
    void backIsForWhatTheCommandChanges() {
        assertEquals(FlightNumbers.of(12.6, 20, 30, 8, 0.5, 0.06, 7, 1.3), OTHER.back());
    }

    @Test
    void theCommandSaysWhatIsAndWhatShips() {
        assertEquals("speed 12.6: wings holding their height, and 20 gliding straight ahead (ships as 12.6; 1 to 25.2)",
                FlightCommand.line(FlightNumber.SPEED, FlightNumbers.SHIPPED));
        assertEquals("speed 10: wings holding their height, and 15.9 gliding straight ahead (ships as 12.6; 1 to 25.2)",
                FlightCommand.line(FlightNumber.SPEED, FlightNumbers.SHIPPED.with(FlightNumber.SPEED, 10)));
        assertEquals("Flight on open wings, in blocks a second:\n" + FlightCommand.line(FlightNumber.SPEED, OTHER) + "\n"
                + "level 21: the most ahead (ships as 20; 1 to 1000)\n"
                + "dive 31: the most straight down (ships as 30; 1 to 1000)\n"
                + "climb 9: the most straight up (ships as 8; 1 to 1000)", FlightCommand.all(OTHER));
    }
}
