package com.harrikirik.rescheck.dto

import java.io.Serializable

/**
 * Base object
 * Harri Kirik, harri35@gmail.com
 */
abstract class BaseInfoObject : Serializable {
    abstract fun toPrintableString(): String?

    override fun toString(): String = this.javaClass.simpleName

    companion object {
        private const val serialVersionUID = -5538484609028649299L
    }
}
