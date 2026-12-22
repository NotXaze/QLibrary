package com.example.qlibrary.data.local

import androidx.room.TypeConverter
import com.example.qlibrary.data.local.entity.ReadingStatus
import org.json.JSONArray

class Converters {
    @TypeConverter
    fun fromStringList(list: List<String>?): String {
        if (list == null) return "[]"
        val jsonArray = JSONArray()
        list.forEach { jsonArray.put(it) }
        return jsonArray.toString()
    }

    @TypeConverter
    fun toStringList(data: String?): List<String> {
        if (data.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<String>()
        try {
            val jsonArray = JSONArray(data)
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
        } catch (e: Exception) {
            if (data.contains(",")) return data.split(",").map { it.trim() }
        }
        return list
    }

    @TypeConverter
    fun fromReadingStatus(status: ReadingStatus?): String =
        status?.name ?: ReadingStatus.TO_READ.name

    @TypeConverter
    fun toReadingStatus(value: String?): ReadingStatus {
        return try {
            if (value != null) ReadingStatus.valueOf(value) else ReadingStatus.TO_READ
        } catch (e: Exception) {
            ReadingStatus.TO_READ
        }
    }
}
