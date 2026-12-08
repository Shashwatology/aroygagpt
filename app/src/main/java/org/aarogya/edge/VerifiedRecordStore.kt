package org.aarogya.edge

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VerifiedLabEntry(
    val name: String,
    val value: String,
    val unit: String,
    val range: String,
)

data class VerifiedRecord(
    val id: String,
    val timestampMs: Long,
    val title: String,
    val rawText: String,
    val labRows: List<VerifiedLabEntry>,
)

data class UnitComparisonPoint(
    val recordId: String,
    val timestampMs: Long,
    val recordTitle: String,
    val value: String,
    val unit: String,
    val range: String,
)

/**
 * Pure JSON serialization and same-unit chronological comparison for user-verified local health records.
 * Strictly forbids predictive disease curves or autonomous medical conclusions.
 */
object VerifiedRecordCodec {
    fun toJson(records: List<VerifiedRecord>): String {
        val arr = JSONArray()
        records.takeLast(50).forEach { rec ->
            val labsArr = JSONArray()
            rec.labRows.forEach { r ->
                labsArr.put(
                    JSONObject()
                        .put("name", r.name)
                        .put("value", r.value)
                        .put("unit", r.unit)
                        .put("range", r.range)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", rec.id)
                    .put("timestampMs", rec.timestampMs)
                    .put("title", rec.title)
                    .put("rawText", rec.rawText.take(12000))
                    .put("labRows", labsArr)
            )
        }
        return arr.toString()
    }

    fun fromJson(json: String): List<VerifiedRecord> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val labsArr = o.optJSONArray("labRows") ?: JSONArray()
            val labs = List(labsArr.length()) { j ->
                val l = labsArr.getJSONObject(j)
                VerifiedLabEntry(
                    name = l.optString("name"),
                    value = l.optString("value"),
                    unit = l.optString("unit"),
                    range = l.optString("range"),
                )
            }
            VerifiedRecord(
                id = o.optString("id"),
                timestampMs = o.optLong("timestampMs", 0L),
                title = o.optString("title"),
                rawText = o.optString("rawText"),
                labRows = labs,
            )
        }.sortedByDescending { it.timestampMs }
    }

    /**
     * Groups verified lab measurements across timestamps ONLY when normalized biomarker name
     * AND exact measurement unit match, preventing invalid cross-unit comparisons.
     */
    fun compareMatchingUnits(records: List<VerifiedRecord>): Map<String, List<UnitComparisonPoint>> {
        val grouped = linkedMapOf<String, MutableList<UnitComparisonPoint>>()
        for (rec in records.sortedBy { it.timestampMs }) {
            for (row in rec.labRows) {
                if (row.name.isBlank() || row.unit.isBlank()) continue
                val key = "${row.name.trim().lowercase()} (${row.unit.trim()})"
                grouped.getOrPut(key) { mutableListOf() }.add(
                    UnitComparisonPoint(
                        recordId = rec.id,
                        timestampMs = rec.timestampMs,
                        recordTitle = rec.title,
                        value = row.value,
                        unit = row.unit,
                        range = row.range,
                    )
                )
            }
        }
        return grouped.filterValues { it.size >= 2 }
    }
}

/**
 * Private offline Keystore AES-256-GCM encrypted store for explicitly verified user health records.
 */
class VerifiedRecordStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "verified-timeline"))
    private val alias = "aarogya.verified.timeline.v1"
    val exists get() = file.baseFile.exists()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun saveAll(records: List<VerifiedRecord>) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(VerifiedRecordCodec.toJson(records).toByteArray(Charsets.UTF_8))
        val stream = file.startWrite()
        try {
            stream.write(cipher.iv.size)
            stream.write(cipher.iv)
            stream.write(encrypted)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun readAll(): List<VerifiedRecord> {
        if (!exists) return emptyList()
        val bytes = file.readFully()
        val size = bytes.first().toInt()
        if (size != 12 || bytes.size <= size + 1) return emptyList()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 1, size))
        val json = cipher.doFinal(bytes, 1 + size, bytes.size - 1 - size).toString(Charsets.UTF_8)
        return VerifiedRecordCodec.fromJson(json)
    }

    fun deleteAll() {
        file.delete()
    }
}
