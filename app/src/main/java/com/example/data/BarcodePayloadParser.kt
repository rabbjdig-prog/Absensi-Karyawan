package com.example.data

import org.json.JSONObject

data class ParsedBarcodeData(
  val nik: String,
  val nama: String? = null,
)

object BarcodePayloadParser {
  fun parse(rawValue: String): ParsedBarcodeData {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) return ParsedBarcodeData(nik = "")

    // 1. Format JSON: {"nik":"2024010042","nama":"Budi Santoso"}
    if (trimmed.startsWith("{")) {
      val json = runCatching { JSONObject(trimmed) }.getOrNull()
      if (json != null) {
        val nik = json.optString("nik").ifBlank { json.optString("id") }.trim()
        val nama = json.optString("nama").ifBlank { json.optString("name") }.trim().ifBlank { null }
        if (nik.isNotEmpty()) {
          return ParsedBarcodeData(nik = nik, nama = nama)
        }
      }
    }

    // 2. Format delimiter: "2024010042|Budi Santoso" atau "2024010042;Budi Santoso"
    val delimiter = listOf('|', ';').firstOrNull { trimmed.contains(it) }
    if (delimiter != null) {
      val parts = trimmed.split(delimiter, limit = 2).map { it.trim() }
      if (parts.size == 2 && parts[0].isNotEmpty()) {
        return ParsedBarcodeData(
          nik = parts[0],
          nama = parts[1].ifBlank { null },
        )
      }
    }

    // 3. Plain NIK string
    return ParsedBarcodeData(nik = trimmed, nama = null)
  }
}
