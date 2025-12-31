package org.example

import java.net.URI

/* ============================================================
 * OpenAPI Document
 * ============================================================ */
enum class OpenApiVersion { V3_0, V3_1 }

data class OpenApiDocument(
    val version: OpenApiVersion,
    val info: Info,
    val servers: List<Server> = emptyList(),
    val paths: Map<String, PathItem> = emptyMap(),
    val components: Components? = null,
    val security: List<SecurityRequirement> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val externalDocs: ExternalDocumentation? = null,
    val extensions: Extensions = emptyMap()
)

/* ============================================================
 * Info
 * ============================================================ */
data class Info(
    val title: String,
    val version: String,
    val description: String? = null,
    val termsOfService: URI? = null,
    val contact: Contact? = null,
    val license: License? = null,
    val extensions: Extensions = emptyMap()
)

data class Contact(val name: String?, val url: URI?, val email: String?, val extensions: Extensions = emptyMap())
data class License(val name: String, val url: URI?, val extensions: Extensions = emptyMap())

/* ============================================================
 * Servers
 * ============================================================ */
data class Server(
    val url: String,
    val description: String? = null,
    val variables: Map<String, ServerVariable> = emptyMap(),
    val extensions: Extensions = emptyMap()
)

data class ServerVariable(
    val default: String,
    val enum: List<String> = emptyList(),
    val description: String? = null,
    val extensions: Extensions = emptyMap()
)

/* ============================================================
 * Paths & Operations
 * ============================================================ */
enum class HttpMethod { GET, POST, PUT, PATCH, DELETE, OPTIONS, HEAD, TRACE }

data class PathItem(
    val operations: Map<HttpMethod, Operation> = emptyMap(),
    val parameters: List<ParameterOrRef> = emptyList(),
    val servers: List<Server> = emptyList(),
    val extensions: Extensions = emptyMap()
)

data class Operation(
    val operationId: String? = null,
    val summary: String? = null,
    val description: String? = null,
    val parameters: List<ParameterOrRef> = emptyList(),
    val requestBody: RequestBodyOrRef? = null,
    val responses: Map<String, ResponseOrRef> = emptyMap(),
    val deprecated: Boolean = false,
    val security: List<SecurityRequirement>? = null,
    val tags: List<String> = emptyList(),
    val servers: List<Server> = emptyList(),
    val extensions: Extensions = emptyMap()
)

/* ============================================================
 * Components
 * ============================================================ */
data class Components(
    val schemas: Map<String, SchemaOrRef> = emptyMap(),
    val parameters: Map<String, Parameter> = emptyMap(),
    val requestBodies: Map<String, RequestBody> = emptyMap(),
    val responses: Map<String, Response> = emptyMap(),
    val headers: Map<String, Header> = emptyMap(),
    val securitySchemes: Map<String, SecurityScheme> = emptyMap(),
    val examples: Map<String, Example> = emptyMap(),
    val extensions: Extensions = emptyMap()
)

/* ============================================================
 * Parameters / Bodies / Responses
 * ============================================================ */
sealed interface ParameterOrRef
data class ParameterRef(val ref: Ref) : ParameterOrRef
data class Parameter(
    val name: String,
    val `in`: ParameterLocation,
    val required: Boolean = false,
    val deprecated: Boolean = false,
    val description: String? = null,
    val schema: SchemaOrRef? = null,
    val content: Map<String, MediaType> = emptyMap(),
    val extensions: Extensions = emptyMap()
) : ParameterOrRef

enum class ParameterLocation { QUERY, HEADER, PATH, COOKIE }

sealed interface RequestBodyOrRef
data class RequestBodyRef(val ref: Ref) : RequestBodyOrRef
data class RequestBody(
    val description: String? = null,
    val content: Map<String, MediaType> = emptyMap(),
    val required: Boolean = false,
    val extensions: Extensions = emptyMap()
) : RequestBodyOrRef

sealed interface ResponseOrRef
data class ResponseRef(val ref: Ref) : ResponseOrRef
data class Response(
    val description: String,
    val headers: Map<String, Header> = emptyMap(),
    val content: Map<String, MediaType> = emptyMap(),
    val extensions: Extensions = emptyMap()
) : ResponseOrRef

data class MediaType(
    val schema: SchemaOrRef? = null,
    val example: Any? = null,
    val examples: Map<String, ExampleOrRef> = emptyMap(),
    val encoding: Map<String, Any> = emptyMap(),
    val extensions: Extensions = emptyMap()
)

/* ============================================================
 * Headers / Examples
 * ============================================================ */
sealed interface HeaderOrRef
data class HeaderRef(val ref: Ref) : HeaderOrRef
data class Header(
    val description: String? = null,
    val required: Boolean = false,
    val deprecated: Boolean = false,
    val schema: SchemaOrRef? = null,
    val extensions: Extensions = emptyMap()
) : HeaderOrRef

sealed interface ExampleOrRef
data class ExampleRef(val ref: Ref) : ExampleOrRef
data class Example(
    val summary: String? = null,
    val description: String? = null,
    val value: Any? = null,
    val externalValue: URI? = null,
    val extensions: Extensions = emptyMap()
) : ExampleOrRef

/* ============================================================
 * Schemas
 * ============================================================ */
sealed interface SchemaOrRef
data class SchemaRef(val ref: Ref) : SchemaOrRef

sealed interface Schema : SchemaOrRef
data class ObjectSchema(
    val properties: Map<String, SchemaOrRef> = emptyMap(),
    val required: Set<String> = emptySet(),
    val additionalProperties: SchemaOrRef? = null,
    val allOf: List<SchemaOrRef> = emptyList(),
    val oneOf: List<SchemaOrRef> = emptyList(),
    val anyOf: List<SchemaOrRef> = emptyList(),
    val discriminator: Any? = null,
    val title: String? = null,
    val description: String? = null,
    val nullable: Boolean? = null,
    val readOnly: Boolean? = null,
    val writeOnly: Boolean? = null,
    val deprecated: Boolean? = null,
    val default: Any? = null,
    val examples: List<Any?>? = null,
    val extensions: Extensions = emptyMap()
) : Schema

data class ArraySchema(
    val items: SchemaOrRef,
    val minItems: Int? = null,
    val maxItems: Int? = null,
    val uniqueItems: Boolean? = null,
    val title: String? = null,
    val description: String? = null,
    val nullable: Boolean? = null,
    val readOnly: Boolean? = null,
    val writeOnly: Boolean? = null,
    val deprecated: Boolean? = null,
    val default: Any? = null,
    val examples: List<Any?>? = null,
    val extensions: Extensions = emptyMap()
) : Schema

data class PrimitiveSchema(
    val type: PrimitiveType,
    val format: String? = null,
    val title: String? = null,
    val description: String? = null,
    val nullable: Boolean? = null,
    val readOnly: Boolean? = null,
    val writeOnly: Boolean? = null,
    val deprecated: Boolean? = null,
    val default: Any? = null,
    val examples: List<Any?>? = null,
    val extensions: Extensions = emptyMap()
) : Schema

enum class PrimitiveType { STRING, NUMBER, INTEGER, BOOLEAN, NULL }

/* ============================================================
 * Security
 * ============================================================ */
typealias SecurityRequirement = Map<String, List<String>>

sealed interface SecurityScheme {
    val description: String?
    val extensions: Extensions
}

data class ApiKeyScheme(
    val name: String,
    val `in`: ParameterLocation,
    override val description: String?,
    override val extensions: Extensions
) : SecurityScheme

data class HttpSecurityScheme(
    val scheme: String,
    val bearerFormat: String?,
    override val description: String?,
    override val extensions: Extensions
) : SecurityScheme

data class OAuth2SecurityScheme(
    val flows: OAuthFlows,
    override val description: String?,
    override val extensions: Extensions
) : SecurityScheme

data class OpenIdConnectScheme(
    val openIdConnectUrl: String,
    override val description: String?,
    override val extensions: Extensions
) : SecurityScheme

data class OAuthFlows(
    val implicit: OAuthFlow?,
    val password: OAuthFlow?,
    val clientCredentials: OAuthFlow?,
    val authorizationCode: OAuthFlow?
)

data class OAuthFlow(
    val authorizationUrl: URI?,
    val tokenUrl: URI?,
    val refreshUrl: URI?,
    val scopes: Map<String, String>,
    val extensions: Extensions
)


/* ============================================================
 * Tags / Docs
 * ============================================================ */
data class Tag(
    val name: String,
    val description: String? = null,
    val externalDocs: ExternalDocumentation? = null,
    val extensions: Extensions = emptyMap()
)

data class ExternalDocumentation(val description: String? = null, val url: URI?, val extensions: Extensions = emptyMap())

/* ============================================================
 * $ref
 * ============================================================ */
data class Ref(val uri: URI, val pointer: List<String> = emptyList()) : HeaderOrRef

/* ============================================================
 * Extensions
 * ============================================================ */
typealias Extensions = Map<String, Any?>
