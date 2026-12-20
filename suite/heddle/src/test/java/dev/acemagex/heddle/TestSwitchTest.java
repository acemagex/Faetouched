package dev.acemagex.heddle;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.TestSwitch;
import org.junit.jupiter.api.Test;

/** 0.14.0 (B-183): the test switch's file, read only as on when it plainly says so, and what /heddle test says. */
class TestSwitchTest {

    @Test
    void theFileIsOnOnlyWhenItSaysOnTrue() {
        assertTrue(TestSwitch.fileOn("{\"on\": true}"));
        assertTrue(TestSwitch.fileOn(TestSwitch.fileText(true, "Dev", "2026-12-14T07:00:00Z")), "what the command writes reads back on");
        assertFalse(TestSwitch.fileOn(TestSwitch.fileText(false, "Dev", "2026-12-14T07:00:00Z")), "and off");
        assertFalse(TestSwitch.fileOn(null), "no file: off");
        assertFalse(TestSwitch.fileOn(""));
        assertFalse(TestSwitch.fileOn("{\"on\": \"true\"}"), "a string is not a yes");
        assertFalse(TestSwitch.fileOn("{\"on\": 1}"));
        assertFalse(TestSwitch.fileOn("[true]"));
        assertFalse(TestSwitch.fileOn("{\"on\": tru"), "a broken file: off, never a throw");
        assertFalse(TestSwitch.fileOn("{}"));
    }

    @Test
    void theCommandSaysWhenARestartIsNeeded() {
        final String turnedOn = TestSwitchCommand.line(false, false, true);
        assertTrue(turnedOn.contains("off in this launch") && turnedOn.contains("on at the next launch") && turnedOn.contains("Restart"), turnedOn);
        final String same = TestSwitchCommand.line(true, false, true);
        assertFalse(same.contains("Restart"), "nothing to restart for: " + same);
        final String property = TestSwitchCommand.line(true, true, false);
        assertTrue(property.contains("cannot turn off") && property.contains("on at the next launch") && !property.contains("Restart"), property);
    }

    @Test
    void theSwitchIsOffInThePlainTests() {
        // no property and no file in the test run's folder: the plain tests see Heddle as a player's game does
        assertFalse(Boolean.getBoolean(TestSwitch.PROPERTY));
    }
}
