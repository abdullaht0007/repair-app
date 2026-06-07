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

    /** Opens a WhatsApp chat for [phone]. Falls back to wa.me in browser if WhatsApp isn't installed. */
    fun openChat(context: Context, phone: String) {
        if (phone.isBlank()) return
        val number = normalizePhone(phone)
        val url    = "https://wa.me/$number"
        // Try direct WhatsApp app first
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { setPackage("com.whatsapp") }
            )
        } catch (e: Exception) {
            // WhatsApp not installed — open wa.me in browser as fallback
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e2: Exception) {
                Toast.makeText(context, "Cannot open WhatsApp", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Opens WhatsApp with a pre-filled [message] for [phone]. */
    fun openChatWithMessage(context: Context, phone: String, message: String) {
        if (phone.isBlank()) return
        val number = normalizePhone(phone)
        val encodedMsg = java.net.URLEncoder.encode(message, "UTF-8")
        val url = "https://wa.me/$number?text=$encodedMsg"
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { setPackage("com.whatsapp") }
            )
        } catch (e: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e2: Exception) {
                Toast.makeText(context, "Cannot open WhatsApp", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
