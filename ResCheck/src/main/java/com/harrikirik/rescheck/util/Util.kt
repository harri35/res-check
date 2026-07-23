package com.harrikirik.rescheck.util

import android.app.Activity
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.Menu
import android.view.MenuItem
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.widget.SearchView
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
        if (needle.isNullOrEmpty() || haystack.isNullOrEmpty()) return false
        return haystack.lowercase(Locale.ENGLISH).contains(needle.lowercase(Locale.ENGLISH))
    }

    @JvmStatic
    fun setupActionBarSearch(activity: Activity, menu: Menu, initialValue: String?, queryTextListener: SearchView.OnQueryTextListener?) {
        val searchManager = activity.getSystemService(Context.SEARCH_SERVICE) as SearchManager
        val menuItem = menu.findItem(R.id.menu_filter)
        val searchView = menuItem.actionView as SearchView
        searchView.inputType = InputType.TYPE_TEXT_FLAG_CAP_WORDS
        searchView.isSubmitButtonEnabled = false
        searchView.imeOptions = EditorInfo.IME_ACTION_NONE
        searchView.setSearchableInfo(searchManager.getSearchableInfo(activity.componentName))

        if (!initialValue.isNullOrEmpty()) {
            menuItem.expandActionView()
            searchView.setQuery(initialValue, false)
        } else {
            searchView.setQuery("", false)
        }
        searchView.clearFocus()
        searchView.setOnQueryTextListener(queryTextListener)
        menuItem.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean = true
            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                searchView.setQuery("", false)
                return true
            }
        })

        if (!initialValue.isNullOrEmpty() && queryTextListener != null) {
            queryTextListener.onQueryTextChange(initialValue)
        }
    }
}
