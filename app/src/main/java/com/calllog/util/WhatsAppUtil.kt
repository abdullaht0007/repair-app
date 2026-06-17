package com.calllog.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object WhatsAppUtil {

    /**
     * Converts any stored phone format to WhatsApp-ready international digits.
     * Defaults to Saudi Arabia (+966) when no country prefix is present.
     */
    fun normalizePhone(phone: String): String {
        val digits = phone.replace(Regex("[^0-9]"), "")
        return when {
            digits.startsWith("966") -> digits            // already international
            digits.startsWith("0")   -> "966${digits.substring(1)}"  // Saudi local 05xx
            digits.length in 9..10   -> "966$digits"     // 9-digit Saudi without leading 0
            else                     -> digits
        }
    }

    /** Opens a WhatsApp chat for [phone]. Prefers Business, falls back to regular, then browser. */
    fun openChat(context: Context, phone: String) {
        if (phone.isBlank()) return
        val number = normalizePhone(phone)
        val url    = "https://wa.me/$number"
        openUrl(context, url)
    }

    /** Opens WhatsApp with a pre-filled [message] for [phone]. Prefers Business, falls back to regular, then browser. */
    fun openChatWithMessage(context: Context, phone: String, message: String) {
        if (phone.isBlank()) return
        val number = normalizePhone(phone)
        val encodedMsg = java.net.URLEncoder.encode(message, "UTF-8")
        val url = "https://wa.me/$number?text=$encodedMsg"
        openUrl(context, url)
    }

    private fun openUrl(context: Context, url: String) {
        val uri = Uri.parse(url)
        // 1. WhatsApp Business
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.whatsapp.w4b") })
            return
        } catch (_: Exception) {}
        // 2. Regular WhatsApp
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.whatsapp") })
            return
        } catch (_: Exception) {}
        // 3. Browser
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(context, "Cannot open WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }
}
