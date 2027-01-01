package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class MedicineRepository(private val context: Context) {

    @Volatile
    private var cachedMedicines: List<Medicine>? = null

    fun loadMedicines(): List<Medicine> {
        cachedMedicines?.let { return it }
        val jsonText = context.applicationContext.assets
            .open("medicines_db.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val parsed = parseMedicinesJson(jsonText)
        cachedMedicines = parsed
        return parsed
    }

    fun findById(id: String): Medicine? = loadMedicines().firstOrNull { it.id == id }

    private fun parseMedicinesJson(raw: String): List<Medicine> {
        val array = JSONArray(raw)
        val result = ArrayList<Medicine>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(parseMedicineObject(obj))
        }
        return result
    }

    private fun parseMedicineObject(obj: JSONObject): Medicine {
        val strengthsArr = obj.getJSONArray("availableStrengths")
        val strengths = buildList {
            for (i in 0 until strengthsArr.length()) {
                add(strengthsArr.getInt(i))
            }
        }
        val excArr = obj.getJSONArray("excipients")
        val excipients = buildList {
            for (i in 0 until excArr.length()) {
                val e = excArr.getJSONObject(i)
                add(
                    ExcipientSpec(
                        role = e.getString("role"),
                        name = e.getString("name"),
                        standardPercent = e.getDouble("standardPercent"),
                        minPercent = e.getDouble("minPercent"),
                        maxPercent = e.getDouble("maxPercent"),
                        colorHex = e.getString("colorHex"),
                        description = e.getString("description")
                    )
                )
            }
        }
        return Medicine(
            id = obj.getString("id"),
            brandExample = obj.getString("brandExample"),
            saltName = obj.getString("saltName"),
            category = obj.getString("category"),
            availableStrengths = strengths,
            manufacturingMethod = obj.getString("manufacturingMethod"),
            excipients = excipients,
            minEffectiveDoseMg = obj.getDouble("minEffectiveDoseMg"),
            maxSafeSingleDoseMg = obj.getDouble("maxSafeSingleDoseMg"),
            toxicLimitMg = obj.getDouble("toxicLimitMg"),
            disintegrationTargetMin = obj.optDouble("disintegrationTargetMin", 12.0),
            hardnessTargetKgCm2 = obj.optDouble("hardnessTargetKgCm2", 5.5),
            therapeuticUses = obj.getString("therapeuticUses"),
            precautions = obj.getString("precautions")
        )
    }
}
