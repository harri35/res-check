package com.harrikirik.rescheck.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.harrikirik.rescheck.R
import timber.log.Timber
import java.util.Locale

object Util {

    @JvmStatic
    fun copyToClipboard(context: Context, content: String?, showToast: Boolean) {
        val success = copyToClipboardWithContentClipboardManager(context, content)

        if (showToast && success) {
            Toast.makeText(context, context.getString(R.string.text_copied_to_clipboard), Toast.LENGTH_SHORT).show()
        } else if (showToast) {
            Toast.makeText(context, context.getString(R.string.err_unexpected_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun copyToClipboardWithContentClipboardManager(context: Context, content: String?): Boolean {
        Timber.d("copyToClipboardWithContentClipboardManager - content: %s", content)
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard == null) {
                false
            } else {
                val clip = ClipData.newPlainText(context.getText(R.string.app_name), content)
                clipboard.setPrimaryClip(clip)
                true
            }
        } catch (e: Exception) {
            Timber.e(e, "copyToClipboardWithContentClipboardManager")
            false
        }
    }

    @JvmStatic
    fun shareText(context: Context, chooserTitle: String, text: String?) {
        Timber.d("shareText: %s", text)
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            Timber.e(e, "shareText")
        }
    }

    @JvmStatic
    fun containsIgnoreCase(needle: String?, haystack: String?): Boolean {
        if (needle.isNullOrEmpty() || haystack.isNullOrEmpty()) {
            return false
        }
        return haystack.lowercase(Locale.ENGLISH).contains(needle.lowercase(Locale.ENGLISH))
    }
}
