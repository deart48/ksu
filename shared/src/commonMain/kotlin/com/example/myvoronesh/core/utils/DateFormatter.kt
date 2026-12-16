package com.example.myvoronesh.core.utils

private val DD_MM_YYYY_REGEX = Regex("""\d{2}\.\d{2}\.\d{4}""")
private val YYYY_MM_DD_REGEX = Regex("""\d{4}-\d{2}-\d{2}""")

fun formatBirthDate(value: String): String {
    if (value.isBlank()) return "—"

    if (DD_MM_YYYY_REGEX.matches(value)) {
        return value
    }

    if (value.length == 8 && value.all { it.isDigit() }) {
        return "${value.substring(0, 2)}.${value.substring(2, 4)}.${value.substring(4, 8)}"
    }

    return "—"
}

fun normalizeBirthDateFromApi(value: String): String {
    if (value.isBlank()) return ""

    if (YYYY_MM_DD_REGEX.matches(value)) {
        val (y, m, d) = value.split("-")
        return "$d.$m.$y"
    }

    if (DD_MM_YYYY_REGEX.matches(value)) {
        return value
    }

    return ""
}

fun normalizeBirthDateToApi(value: String): String? {
    if (value.isBlank()) return null

    if (DD_MM_YYYY_REGEX.matches(value)) {
        val (d, m, y) = value.split(".")
        return "$y-$m-$d"
    }

    if (YYYY_MM_DD_REGEX.matches(value)) {
        return value
    }

    return null
}

fun isValidBirthDate(ddMmYyyy: String): Boolean {
    if (!DD_MM_YYYY_REGEX.matches(ddMmYyyy)) return false
    val parts = ddMmYyyy.split(".")
    val day = parts[0].toIntOrNull() ?: return false
    val month = parts[1].toIntOrNull() ?: return false
    val year = parts[2].toIntOrNull() ?: return false

    if (year !in 1900..2100 || month !in 1..12) return false
    val isLeap = (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    val maxDay = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeap) 29 else 28
        else -> return false
    }
    return day in 1..maxDay
}
