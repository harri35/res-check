package com.harrikirik.rescheck.dto

/**
 * Info item containing density details for dynamic rendering
 * Harri Kirik, harri35@gmail.com
 */
class InfoDensityItem(key: String, val densityDpi: Int, val bucketName: String, category: InfoCategory?) :
    InfoItem(key, "$densityDpi dpi ($bucketName)", category) {

    override fun toPrintableString(): String = "$key: $densityDpi dpi ($bucketName)"

    override fun toString(): String = "${super.toString()} with key: $key, densityDpi: $densityDpi, bucketName: $bucketName"

    companion object {
        private const val serialVersionUID = 1L
    }
}
