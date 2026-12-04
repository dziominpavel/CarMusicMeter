package com.example.carmusicmeter.versioncheck

/**
 * Номер приложения: ровно три числа. Один ведущий `v` снимается.
 */
data class VersionNumber(val major: Int, val minor: Int, val patch: Int) : Comparable<VersionNumber> {

    override fun compareTo(other: VersionNumber): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    fun newerThan(other: VersionNumber): Boolean = this > other

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        fun parse(raw: String): VersionNumber? {
            var text = raw.trim()
            if (text.startsWith("v")) {
                text = text.removePrefix("v")
                if (text.isEmpty() || text.startsWith("v")) return null
            }
            val parts = text.split('.')
            if (parts.size != 3) return null
            val numbers = parts.map { part ->
                if (part.isEmpty() || part.any { it !in '0'..'9' }) return null
                part.toIntOrNull() ?: return null
            }
            return VersionNumber(numbers[0], numbers[1], numbers[2])
        }
    }
}
