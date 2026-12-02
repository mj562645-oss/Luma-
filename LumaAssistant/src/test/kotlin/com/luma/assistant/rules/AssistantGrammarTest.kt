package com.luma.assistant.rules

import com.luma.core.actions.SettingsDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantGrammarTest {

    private fun parse(text: String) = AssistantGrammar.parse(text)

    @Test
    fun `flashlight on and off in the ways people type it`() {
        listOf("flashlight on", "Flashlight", "torch on", "flashlight turn on", "flashlight switch on").forEach {
            assertEquals(it, ParsedCommand.Flashlight(true), parse(it))
        }
        listOf("flashlight off", "torch off", "flashlight turn off", "flashlight switch off").forEach {
            assertEquals(it, ParsedCommand.Flashlight(false), parse(it))
        }
        assertEquals(ParsedCommand.Unknown("flashlight banana"), parse("flashlight banana"))
    }

    @Test
    fun `alarm times in 24h and 12h with an optional label`() {
        assertEquals(ParsedCommand.Alarm(7, 30, null), parse("set alarm for 7:30"))
        assertEquals(ParsedCommand.Alarm(7, 30, null), parse("Set alarm 7:30"))
        assertEquals(ParsedCommand.Alarm(7, 0, null), parse("alarm at 7"))
        assertEquals(ParsedCommand.Alarm(19, 15, "gym"), parse("alarm 7:15 pm gym"))
        assertEquals(ParsedCommand.Alarm(0, 5, null), parse("wake me at 12:05 am"))
        assertEquals(ParsedCommand.Alarm(12, 0, null), parse("wake me at 12 pm"))
        assertEquals(ParsedCommand.Alarm(6, 45, "walk the dog"), parse("alarm 06:45 labelled walk the dog"))
    }

    @Test
    fun `impossible times and unsupported requests are unknown, never guessed`() {
        assertTrue(parse("alarm 25:00") is ParsedCommand.Unknown)
        assertTrue(parse("alarm 7:75") is ParsedCommand.Unknown)
        assertTrue(parse("timer 10 minutes") is ParsedCommand.Unknown)
        assertTrue(parse("open control center settings") is ParsedCommand.Unknown)
        assertTrue(parse("hello there") is ParsedCommand.Unknown)
        assertTrue(parse("") is ParsedCommand.Unknown)
    }

    @Test
    fun `settings only for screens the assistant can open itself`() {
        assertEquals(ParsedCommand.OpenSettings(SettingsDestination.SYSTEM_DISPLAY), parse("open display settings"))
        assertEquals(ParsedCommand.OpenSettings(SettingsDestination.SYSTEM_SOUND), parse("open volume settings"))
        assertEquals(ParsedCommand.OpenSettings(SettingsDestination.SYSTEM_BATTERY), parse("open battery settings"))
        assertEquals(ParsedCommand.OpenSettings(SettingsDestination.SYSTEM_SETTINGS), parse("open settings"))
        assertEquals(ParsedCommand.OpenSettings(SettingsDestination.ABOUT), parse("open about settings"))
    }

    @Test
    fun `calls keep digits and a leading plus only, apps are launched by the rest of the line`() {
        assertEquals(ParsedCommand.Dial("0777123456"), parse("call 0777 123 456"))
        assertEquals(ParsedCommand.Dial("+263777123456"), parse("dial +263 77 712 3456"))
        assertTrue(parse("call me maybe") is ParsedCommand.Unknown)
        assertEquals(ParsedCommand.LaunchApp("WhatsApp"), parse("open WhatsApp"))
        assertEquals(ParsedCommand.LaunchApp("Google Maps"), parse("launch Google Maps"))
        assertTrue(parse("open ") is ParsedCommand.Unknown)
    }

    @Test
    fun `help is a command`() {
        assertEquals(ParsedCommand.Help, parse("help"))
        assertEquals(ParsedCommand.Help, parse("What can you do?"))
        assertTrue(AssistantGrammar.helpText().contains("flashlight"))
    }
}
