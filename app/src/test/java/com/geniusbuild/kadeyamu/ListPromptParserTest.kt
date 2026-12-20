package com.geniusbuild.kadeyamu

import com.geniusbuild.kadeyamu.utils.ListPromptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListPromptParserTest {

    @Test
    fun `parses a leading list name and both items`() {
        val parsed = ListPromptParser.parse("today list, sugar 1kg and milk 1l")

        assertEquals("today list", parsed.listName)
        assertEquals(listOf("sugar", "milk"), parsed.items.map { it.itemName })
        assertEquals(listOf("kg", "l"), parsed.items.map { it.scaleUnit })
        assertEquals(listOf(1.0, 1.0), parsed.items.map { it.quantity })
    }

    @Test
    fun `takes a colon as an explicit list name`() {
        val parsed = ListPromptParser.parse("Keells: rice 2kg, dhal 500g, eggs 10")

        assertEquals("Keells", parsed.listName)
        assertEquals(listOf("rice", "dhal", "eggs"), parsed.items.map { it.itemName })
        assertEquals(listOf("kg", "g", "pcs"), parsed.items.map { it.scaleUnit })
        assertEquals(listOf(2.0, 500.0, 10.0), parsed.items.map { it.quantity })
    }

    @Test
    fun `a first segment carrying a quantity is an item, not a name`() {
        val parsed = ListPromptParser.parse("sugar 1kg, milk 1l")

        assertEquals("", parsed.listName)
        assertEquals(2, parsed.items.size)
    }

    @Test
    fun `a bare count defaults to pieces`() {
        val item = ListPromptParser.parse("eggs 10").items.single()

        assertEquals("eggs", item.itemName)
        assertEquals(10.0, item.quantity, 0.0)
        assertEquals("pcs", item.scaleUnit)
    }

    @Test
    fun `an item with no quantity at all defaults to one piece`() {
        val item = ListPromptParser.parse("bread").items.single()

        assertEquals("bread", item.itemName)
        assertEquals(1.0, item.quantity, 0.0)
        assertEquals("pcs", item.scaleUnit)
    }

    @Test
    fun `digits inside a brand name are kept out of the quantity`() {
        val item = ListPromptParser.parse("7up 2").items.single()

        assertEquals("7up", item.itemName)
        assertEquals(2.0, item.quantity, 0.0)
        assertEquals("pcs", item.scaleUnit)
    }

    @Test
    fun `recognises unit spellings and drops filler words`() {
        val parsed = ListPromptParser.parse("2 kilos of rice, 500 ml milk, 3 pieces bread")

        assertEquals(listOf("rice", "milk", "bread"), parsed.items.map { it.itemName })
        assertEquals(listOf("kg", "ml", "pcs"), parsed.items.map { it.scaleUnit })
        assertEquals(listOf(2.0, 500.0, 3.0), parsed.items.map { it.quantity })
    }

    @Test
    fun `a trailing word that is not a unit is dropped from the name`() {
        val item = ListPromptParser.parse("milk 2 bottles").items.single()

        assertEquals("milk", item.itemName)
        assertEquals(2.0, item.quantity, 0.0)
        assertEquals("pcs", item.scaleUnit)
    }

    @Test
    fun `splits on the Sinhala word for and`() {
        val parsed = ListPromptParser.parse("සීනි 1kg සහ කිරි 1l")

        assertEquals(listOf("සීනි", "කිරි"), parsed.items.map { it.itemName })
        assertEquals(listOf("kg", "l"), parsed.items.map { it.scaleUnit })
    }

    @Test
    fun `assigns an emoji from the existing suggester in both languages`() {
        assertEquals("🥛", ListPromptParser.parse("milk 1l").items.single().emoji)
        assertEquals("🥛", ListPromptParser.parse("කිරි 1l").items.single().emoji)
    }

    @Test
    fun `quantities are clamped to the bounds the rest of the app uses`() {
        assertEquals(9999.0, ListPromptParser.parse("rice 50000kg").items.single().quantity, 0.0)
    }

    @Test
    fun `every item gets its own id`() {
        val ids = ListPromptParser.parse("sugar 1kg, sugar 1kg").items.map { it.itemId }

        assertEquals(2, ids.distinct().size)
        assertTrue(ids.none { it.isEmpty() })
    }

    @Test
    fun `blank input yields nothing`() {
        val parsed = ListPromptParser.parse("   ")

        assertEquals("", parsed.listName)
        assertTrue(parsed.items.isEmpty())
    }

    @Test
    fun `a name on its own is kept so the user can fill in the items`() {
        val parsed = ListPromptParser.parse("weekend shopping:")

        assertEquals("weekend shopping", parsed.listName)
        assertTrue(parsed.items.isEmpty())
    }
}
