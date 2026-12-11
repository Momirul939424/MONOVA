package com.monova.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface ParseResult {
    data class Ok(val theme: ThemePackage) : ParseResult
    data class Fail(val errors: List<String>) : ParseResult
}

object ThemeCodec {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun parse(text: String): ParseResult {
        if (text.toByteArray().size > ThemeConstants.MAX_JSON_BYTES) return ParseResult.Fail(listOf("File too large"))
        val theme = try { json.decodeFromString<ThemePackage>(text) }
        catch (e: Exception) { return ParseResult.Fail(listOf("Malformed theme JSON: ${e.message?.take(120)}")) }
        val errors = ThemeValidator.validate(theme)
        return if (errors.isEmpty()) ParseResult.Ok(theme) else ParseResult.Fail(errors)
    }

    fun export(theme: ThemePackage): String = json.encodeToString(theme)
}
