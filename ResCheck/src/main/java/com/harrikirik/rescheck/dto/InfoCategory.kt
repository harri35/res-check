package com.harrikirik.rescheck.dto

/**
 * Category of an InfoItem
 * Harri Kirik, harri35@gmail.com
 */
class InfoCategory(val name: String) : BaseInfoObject() {

    override fun toPrintableString(): String = name

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InfoCategory) return false
        return name == other.name
    }

    override fun hashCode(): Int = name.hashCode()

    override fun toString(): String = "${super.toString()} with name: $name"

    companion object {
        private const val serialVersionUID = -9173790106163356722L
    }
}
