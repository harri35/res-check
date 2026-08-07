package com.harrikirik.rescheck.dto

/**
 * Base InfoItem class
 * Harri Kirik, harri35@gmail.com
 */
open class InfoItem(val key: String, val value: String?, override var category: InfoCategory?, val isPlaceholder: Boolean = false) :
    BaseInfoObject(),
    CategorisedInfoItem {

    var description: String? = null
    var versionCode: Int = VERSION_CODE_UNKNOWN

    val hasDetails: Boolean
        get() = versionCode > 0 && !description.isNullOrEmpty()

    override fun toPrintableString(): String? = "$key: $value"

    override fun toString(): String = "${super.toString()} with key: $key, value: $value"

    companion object {
        private const val VERSION_CODE_UNKNOWN = -1
        private const val serialVersionUID = 6766729117231253812L
    }
}
