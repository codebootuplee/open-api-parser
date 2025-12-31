package org.example

import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import java.io.File
import java.net.URI

/**
 * OpenAPI YAML loader using SnakeYAML Engine 2.x
 * - Safely casts SnakeYAML Any? to Map/List
 * - Preserves $ref and x-* extensions
 */
object OpenApiYamlLoader {

    /** Load an OpenAPI YAML file into OpenApiDocument */
    fun load(file: File): OpenApiDocument {
        val loader = createYamlEngine()
        val root = loader.loadFromReader(file.reader()) as? Map<String, Any?>
            ?: error("OpenAPI YAML root must be a map")
        return parseDocument(root)
    }

    /** SnakeYAML Engine loader */
    private fun createYamlEngine(): Load {
        val settings: LoadSettings = LoadSettings.builder()
            .setMaxAliasesForCollections(50)
            .build()
        return Load(settings)
    }

    /* ========================
       Document Parsing
       ======================== */
    private fun parseDocument(root: Map<String, Any?>): OpenApiDocument {
        val versionString = root.requiredString("openapi")
        val version = when {
            versionString.startsWith("3.0") -> OpenApiVersion.V3_0
            versionString.startsWith("3.1") -> OpenApiVersion.V3_1
            else -> error("Unsupported OpenAPI version: $versionString")
        }

        val serversList = root["servers"].asList() ?: emptyList()

        return OpenApiDocument(
            version = version,
            info = parseInfo(root.requiredMap("info")),
            servers = serversList.mapNotNull { it.asMap()?.let(::parseServer) },
            paths = root["paths"].asMap()?.mapValues { (_, v) ->
                parsePathItem(v.asMap()!!)
            } ?: emptyMap(),
            components = root["components"].asMap()?.let(::parseComponents),
            security = root["security"].asList()?.mapNotNull { parseSecurityRequirement(it.asMap()!!) } ?: emptyList(),
            tags = root["tags"].asList()?.mapNotNull { parseTag(it.asMap()!!) } ?: emptyList(),
            externalDocs = root["externalDocs"].asMap()?.let(::parseExternalDocs),
            extensions = root.extensions()
        )
    }

    /* ========================
       Info / Contact / License
       ======================== */
    private fun parseInfo(map: Map<String, Any?>) = Info(
        title = map.requiredString("title"),
        version = map.requiredString("version"),
        description = map.string("description"),
        termsOfService = map.uri("termsOfService"),
        contact = map["contact"].asMap()?.let(::parseContact),
        license = map["license"].asMap()?.let(::parseLicense),
        extensions = map.extensions()
    )

    private fun parseContact(map: Map<String, Any?>) = Contact(
        name = map.string("name"),
        url = map.uri("url"),
        email = map.string("email"),
        extensions = map.extensions()
    )

    private fun parseLicense(map: Map<String, Any?>) = License(
        name = map.requiredString("name"),
        url = map.uri("url"),
        extensions = map.extensions()
    )

    /* ========================
       Servers / Variables
       ======================== */
    private fun parseServer(map: Map<String, Any?>) = Server(
        url = map.requiredString("url"),
        description = map.string("description"),
        variables = map["variables"].asMap()?.mapValues { (_, v) ->
            parseServerVariable(v.asMap()!!)
        } ?: emptyMap(),
        extensions = map.extensions()
    )

    private fun parseServerVariable(map: Map<String, Any?>) = ServerVariable(
        default = map.requiredString("default"),
        enum = map["enum"].asList()?.map { it as String } ?: emptyList(),
        description = map.string("description"),
        extensions = map.extensions()
    )

    /* ========================
       Paths & Operations
       ======================== */
    private fun parsePathItem(map: Map<String, Any?>) = PathItem(
        operations = map
            .filterKeys { HttpMethod.entries.map { h -> h.toString() }.contains(it.uppercase()) }
            .mapKeys { HttpMethod.valueOf(it.key.uppercase()) }
            .mapValues { parseOperation(it.value.asMap()!!) },
        parameters = map["parameters"].asList()?.mapNotNull { parseParameterOrRef(it) } ?: emptyList(),
        servers = map["servers"].asList()?.mapNotNull { it.asMap()?.let(::parseServer) } ?: emptyList(),
        extensions = map.extensions()
    )

    private fun parseOperation(map: Map<String, Any?>) = Operation(
        operationId = map.string("operationId"),
        summary = map.string("summary"),
        description = map.string("description"),
        parameters = map["parameters"].asList()?.mapNotNull { parseParameterOrRef(it) } ?: emptyList(),
        requestBody = map["requestBody"].asMap()?.let(::parseRequestBodyOrRef),
        responses = map.requiredMap("responses").mapValues { parseResponseOrRef(it.value) },
        deprecated = map.boolean("deprecated") ?: false,
        security = map["security"].asList()?.mapNotNull { parseSecurityRequirement(it.asMap()!!) },
        tags = map["tags"].asList()?.map { it as String } ?: emptyList(),
        servers = map["servers"].asList()?.mapNotNull { it.asMap()?.let(::parseServer) } ?: emptyList(),
        extensions = map.extensions()
    )

    /* ========================
       Components
       ======================== */
    private fun parseComponents(map: Map<String, Any?>) = Components(
        schemas = map["schemas"].asMap()?.mapValues { parseSchema(it.value.asMap()!!) } ?: emptyMap(),
        parameters = map["parameters"].asMap()?.mapValues { parseParameter(it.value.asMap()!!) } ?: emptyMap(),
        requestBodies = map["requestBodies"].asMap()?.mapValues {
            parseRequestBodyOrRef(it.value.asMap()!!) as RequestBody
        } ?: emptyMap(),
        responses = map["responses"].asMap()?.mapValues { parseResponseOrRef(it.value) as Response } ?: emptyMap(),
        headers = map["headers"].asMap()?.mapValues { parseHeader(it.value.asMap()!!) } ?: emptyMap(),
        securitySchemes = map["securitySchemes"].asMap()?.mapValues { parseSecurityScheme(it.value.asMap()!!) } ?: emptyMap(),
        examples = map["examples"].asMap()?.mapValues { parseExample(it.value.asMap()!!) } ?: emptyMap(),
        extensions = map.extensions()
    )

    /* ========================
       Parameters / Requests / Responses
       ======================== */
    private fun parseParameterOrRef(any: Any?): ParameterOrRef =
        (any.asMap()?.let { if ("\$ref" in it) ParameterRef(parseRef(it)) else parseParameter(it) }
            ?: error("Invalid parameter"))

    private fun parseParameter(map: Map<String, Any?>) = Parameter(
        name = map.requiredString("name"),
        `in` = ParameterLocation.valueOf(map.requiredString("in").uppercase()),
        required = map.boolean("required") ?: false,
        deprecated = map.boolean("deprecated") ?: false,
        description = map.string("description"),
        schema = map["schema"].asMap()?.let(::parseSchemaOrRef),
        content = map["content"].asMap()?.mapValues { parseMediaType(it.value.asMap()!!) } ?: emptyMap(),
        extensions = map.extensions()
    )

    private fun parseRequestBodyOrRef(map: Map<String, Any?>): RequestBodyOrRef =
        if ("\$ref" in map) RequestBodyRef(parseRef(map))
        else RequestBody(
            description = map.string("description"),
            content = map.requiredMap("content").mapValues { parseMediaType(it.value.asMap()!!) },
            required = map.boolean("required") ?: false,
            extensions = map.extensions()
        )

    private fun parseResponseOrRef(any: Any?): ResponseOrRef {
        val map = any.asMap() ?: error("Response must be a map")
        return if ("\$ref" in map) ResponseRef(parseRef(map))
        else Response(
            description = map.requiredString("description"),
            headers = map["headers"].asMap()?.mapValues { parseHeader(it.value.asMap()!!) } ?: emptyMap(),
            content = map["content"].asMap()?.mapValues { parseMediaType(it.value.asMap()!!) } ?: emptyMap(),
            extensions = map.extensions()
        )
    }

    private fun parseMediaType(map: Map<String, Any?>) = MediaType(
        schema = map["schema"].asMap()?.let(::parseSchemaOrRef),
        example = map["example"],
        examples = map["examples"].asMap()?.mapValues { parseExampleOrRef(it.value) } ?: emptyMap(),
        encoding = emptyMap(),
        extensions = map.extensions()
    )

    private fun parseSchemaOrRef(map: Map<String, Any?>): SchemaOrRef =
        if ("\$ref" in map) SchemaRef(parseRef(map))
        else parseSchema(map)

    private fun parseSchema(map: Map<String, Any?>): Schema =
        when (map["type"]) {
            "object" -> ObjectSchema(
                properties = map["properties"].asMap()?.mapValues { parseSchemaOrRef(it.value.asMap()!!) } ?: emptyMap(),
                required = map["required"].asList()?.map { it as String }?.toSet() ?: emptySet(),
                additionalProperties = map["additionalProperties"].asMap()?.let(::parseSchemaOrRef),
                allOf = map["allOf"].asList()?.map { parseSchemaOrRef(it.asMap()!!) } ?: emptyList(),
                oneOf = map["oneOf"].asList()?.map { parseSchemaOrRef(it.asMap()!!) } ?: emptyList(),
                anyOf = map["anyOf"].asList()?.map { parseSchemaOrRef(it.asMap()!!) } ?: emptyList(),
                discriminator = null,
                title = map.string("title"),
                description = map.string("description"),
                nullable = map.boolean("nullable"),
                readOnly = map.boolean("readOnly"),
                writeOnly = map.boolean("writeOnly"),
                deprecated = map.boolean("deprecated"),
                default = map["default"],
                examples = map["examples"].asList(),
                extensions = map.extensions()
            )
            "array" -> ArraySchema(
                items = parseSchemaOrRef(map.requiredMap("items")),
                minItems = map.int("minItems"),
                maxItems = map.int("maxItems"),
                uniqueItems = map.boolean("uniqueItems"),
                title = map.string("title"),
                description = map.string("description"),
                nullable = map.boolean("nullable"),
                readOnly = map.boolean("readOnly"),
                writeOnly = map.boolean("writeOnly"),
                deprecated = map.boolean("deprecated"),
                default = map["default"],
                examples = map["examples"].asList(),
                extensions = map.extensions()
            )
            else -> PrimitiveSchema(
                type = PrimitiveType.valueOf(map.requiredString("type").uppercase()),
                format = map.string("format"),
                title = map.string("title"),
                description = map.string("description"),
                nullable = map.boolean("nullable"),
                readOnly = map.boolean("readOnly"),
                writeOnly = map.boolean("writeOnly"),
                deprecated = map.boolean("deprecated"),
                default = map["default"],
                examples = map["examples"].asList(),
                extensions = map.extensions()
            )
        }

    /* ========================
       Header / Example / $ref
       ======================== */
    private fun parseHeaderOrRef(any: Any?): HeaderOrRef {
        val map = any.asMap() ?: error("Header must be a map")
        return if ("\$ref" in map) HeaderRef(parseRef(map))
        else parseHeader(map)
    }

    private fun parseHeader(map: Map<String, Any?>) = Header(
        description = map.string("description"),
        required = map.boolean("required") ?: false,
        deprecated = map.boolean("deprecated") ?: false,
        schema = map["schema"].asMap()?.let(::parseSchemaOrRef),
        extensions = map.extensions()
    )

    private fun parseExampleOrRef(any: Any?): ExampleOrRef {
        val map = any.asMap() ?: error("Example must be a map")
        return if ("\$ref" in map) ExampleRef(parseRef(map))
        else parseExample(map)
    }

    private fun parseExample(map: Map<String, Any?>) = Example(
        summary = map.string("summary"),
        description = map.string("description"),
        value = map["value"],
        externalValue = map.uri("externalValue"),
        extensions = map.extensions()
    )

    /* ========================
       Security / Tags / Docs / $ref
       ======================== */
    private fun parseSecurityRequirement(map: Map<String, Any?>) =
        map.mapValues { (_, v) -> (v as? List<*>)?.map { it as String } ?: emptyList() }

    private fun parseTag(map: Map<String, Any?>) = Tag(
        name = map.requiredString("name"),
        description = map.string("description"),
        externalDocs = map["externalDocs"].asMap()?.let(::parseExternalDocs),
        extensions = map.extensions()
    )

    private fun parseExternalDocs(map: Map<String, Any?>) = ExternalDocumentation(
        description = map.string("description"),
        url = map.uri("url"),
        extensions = map.extensions()
    )

    private fun parseRef(map: Map<String, Any?>): Ref {
        val raw = map.requiredString("\$ref")
        val parts = raw.split("#", limit = 2)
        val uri = URI(parts[0])
        val pointer = parts.getOrNull(1)?.removePrefix("/")?.split("/") ?: emptyList()
        return Ref(uri, pointer)
    }

    private fun parseSecurityScheme(map: Map<String, Any?>): SecurityScheme {
        return when (map.requiredString("type")) {
            "apiKey" -> ApiKeyScheme(
                name = map.requiredString("name"),
                `in` = ParameterLocation.valueOf(map.requiredString("in").uppercase()),
                description = map.string("description"),
                extensions = map.extensions()
            )
            "http" -> HttpSecurityScheme(
                scheme = map.requiredString("scheme"),
                bearerFormat = map.string("bearerFormat"),
                description = map.string("description"),
                extensions = map.extensions()
            )
            "oauth2" -> OAuth2SecurityScheme(
                flows = map.requiredMap("flows").let(::parseOAuthFlows),
                description = map.string("description"),
                extensions = map.extensions()
            )
            "openIdConnect" -> OpenIdConnectScheme(
                openIdConnectUrl = map.requiredString("openIdConnectUrl"),
                description = map.string("description"),
                extensions = map.extensions()
            )
            else -> error("Unsupported security scheme type: ${map["type"]}")
        }
    }

    private fun parseOAuthFlows(map: Map<String, Any?>) = OAuthFlows(
        implicit = map["implicit"].asMap()?.let(::parseOAuthFlow),
        password = map["password"].asMap()?.let(::parseOAuthFlow),
        clientCredentials = map["clientCredentials"].asMap()?.let(::parseOAuthFlow),
        authorizationCode = map["authorizationCode"].asMap()?.let(::parseOAuthFlow)
    )

    private fun parseOAuthFlow(map: Map<String, Any?>) = OAuthFlow(
        authorizationUrl = map.uri("authorizationUrl"),
        tokenUrl = map.uri("tokenUrl"),
        refreshUrl = map.uri("refreshUrl"),
        scopes = map.requiredMap("scopes").mapValues { it.value as String },
        extensions = map.extensions()
    )


    /* ========================
       Helper extensions
       ======================== */
    private fun Map<String, Any?>.requiredString(key: String): String =
        this[key] as? String ?: error("Missing '$key'")

    private fun Map<String, Any?>.string(key: String): String? = this[key] as? String
    private fun Map<String, Any?>.boolean(key: String): Boolean? = this[key] as? Boolean
    private fun Map<String, Any?>.int(key: String): Int? = (this[key] as? Number)?.toInt()
    private fun Map<String, Any?>.uri(key: String): URI? = (this[key] as? String)?.let(::URI)
    private fun Map<String, Any?>.requiredMap(key: String): Map<String, Any?> =
        this[key].asMap() ?: error("Missing map '$key'")
    private fun Map<String, Any?>.asMap(): Map<String, Any?>? = this as? Map<String, Any?>
    private fun Any?.asMap(): Map<String, Any?>? = this as? Map<String, Any?>
    private fun Any?.asList(): List<Any?>? = this as? List<Any?>
    private fun Map<String, Any?>.extensions(): Extensions = this.filterKeys { it.startsWith("x-") }
}
