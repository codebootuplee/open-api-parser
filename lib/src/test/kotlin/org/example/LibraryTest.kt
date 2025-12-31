package org.example

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import java.nio.file.Files
import java.nio.file.Path

class OpenApiYamlLoaderTest {

    private val minimalYaml = """
        openapi: "3.0"
        info:
          title: Test API
          version: "1.0.0"
        servers:
          - url: https://api.example.com/v1
            description: Production server
        paths:
          /pets:
            get:
              summary: List all pets
              operationId: listPets
              responses:
                '200':
                  description: A paged array of pets
        components:
          schemas:
            Pet:
              type: object
              properties:
                id:
                  type: integer
                name:
                  type: string
    """.trimIndent()

    @Test
    fun `test load minimal OpenAPI YAML`() {
        // Create a temporary YAML file
        val tempFile: Path = Files.createTempFile("openapi", ".yaml")
        tempFile.toFile().writeText(minimalYaml)

        // Load the OpenAPI document
        val document = OpenApiYamlLoader.load(tempFile.toFile())

        // Verify top-level properties
        assertEquals(OpenApiVersion.V3_0, document.version)
        assertEquals("Test API", document.info.title)
        assertEquals("1.0.0", document.info.version)

        // Verify server
        assertEquals(1, document.servers.size)
        val server = document.servers[0]
        assertEquals("https://api.example.com/v1", server.url)
        assertEquals("Production server", server.description)

        // Verify paths
        assertTrue(document.paths.containsKey("/pets"))
        val pathItem = document.paths["/pets"]!!
        assertTrue(pathItem.operations.containsKey(HttpMethod.GET))
        val operation = pathItem.operations[HttpMethod.GET]!!
        assertEquals("List all pets", operation.summary)
        assertEquals("listPets", operation.operationId)

        // Verify components
        assertTrue(document.components?.schemas?.containsKey("Pet") == true)
        val petSchema = document.components!!.schemas["Pet"]!!
        assertTrue(petSchema is ObjectSchema) // instead of checking type property
        assertTrue((petSchema as ObjectSchema).properties.containsKey("id"))
        assertTrue(petSchema.properties.containsKey("name"))
    }
}
