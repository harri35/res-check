package com.harrikirik.rescheck.dto

/**
 * Info item containing an image
 * Harri Kirik, harri35@gmail.com
 */
class InfoImageItem(key: String, val drawableId: Int, category: InfoCategory?) : InfoItem(key, null, category) {

    override fun toPrintableString(): String? = null

    override fun toString(): String = "${super.toString()} with key: $key, drawableId: $drawableId"

    companion object {
        private const val serialVersionUID = 9074927018674588416L
    }
}
