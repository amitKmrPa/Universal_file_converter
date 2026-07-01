package com.example

import com.example.utils.FileParser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleUnitTest {
    
    @Test
    fun test_csv_parser_with_quotes() {
        val csvLine = "\"Smith, John\",30,\"Software Engineer, Mobile\""
        val parsed = FileParser.parseCsvLine(csvLine)
        
        assertEquals(3, parsed.size)
        assertEquals("Smith, John", parsed[0])
        assertEquals("30", parsed[1])
        assertEquals("Software Engineer, Mobile", parsed[2])
    }

    @Test
    fun test_csv_multiline_parsing() {
        val csvText = """
            Name,Age,Role
            "Doe, Jane",25,Designer
            "Bob",28,"Product, Manager"
        """.trimIndent()
        
        val grid = FileParser.parseCsv(csvText)
        
        assertEquals(3, grid.size)
        assertEquals(listOf("Name", "Age", "Role"), grid[0])
        assertEquals(listOf("Doe, Jane", "25", "Designer"), grid[1])
        assertEquals(listOf("Bob", "28", "Product, Manager"), grid[2])
    }

    @Test
    fun test_json_object_parsing() {
        val jsonText = """
            {
                "Name": "Alice",
                "Age": "30",
                "City": "New York"
            }
        """.trimIndent()
        
        val grid = FileParser.parseJsonText(jsonText)
        
        assertEquals(4, grid.size)
        assertEquals(listOf("Field", "Value"), grid[0])
        assertEquals(listOf("Name", "Alice"), grid[1])
        assertEquals(listOf("Age", "30"), grid[2])
        assertEquals(listOf("City", "New York"), grid[3])
    }

    @Test
    fun test_json_array_of_objects_parsing() {
        val jsonText = """
            [
                {"Name": "Alice", "Role": "Dev"},
                {"Name": "Bob", "Age": "25", "Role": "PM"}
            ]
        """.trimIndent()
        
        val grid = FileParser.parseJsonText(jsonText)
        
        assertEquals(3, grid.size)
        // Header contains all distinct fields (keys) across all objects
        assertEquals(listOf("Name", "Role", "Age"), grid[0])
        assertEquals(listOf("Alice", "Dev", ""), grid[1])
        assertEquals(listOf("Bob", "PM", "25"), grid[2])
    }
}
