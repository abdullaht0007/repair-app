package com.calllog.data.cache

import com.calllog.data.db.Customer
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory phone-number index.
 *
 * Key  = last 9 digits of a phone number as a Long integer
 *        (e.g. "+966 501 234 567" → 501_234_567L)
 * Value = the matching Customer
 *
 * This gives O(1) lookup on every incoming call instead of a full
 * table scan with string LIKE + REPLACE in SQLite.
 *
 * Lifecycle: loaded lazily on the first findCustomerByPhone() call,
 * then kept in sync by every add / update / delete in CustomerRepository.
 */
object CustomerPhoneIndex {

    private val map = ConcurrentHashMap<Long, Customer>(256)

    @Volatile
    var loaded = false
        private set

    // ── Phone → Long key ────────────────────────────────────────────────────

    fun phoneToKey(phone: String): Long {
        val digits = phone.replace(Regex("[^0-9]"), "")
        if (digits.isEmpty()) return -1L
        val last9 = if (digits.length >= 9) digits.takeLast(9) else digits
        return last9.toLongOrNull() ?: -1L
    }

    // ── Index management ─────────────────────────────────────────────────────

    /** Bulk-load all customers. Called once at cold start. */
    fun loadAll(customers: List<Customer>) {
        map.clear()
        customers.forEach { c ->
            if (c.phoneLong > 0L) map[c.phoneLong] = c
        }
        loaded = true
    }

    /** Add or replace one entry (call after INSERT or UPDATE). */
    fun put(customer: Customer) {
        if (customer.phoneLong > 0L) map[customer.phoneLong] = customer
    }

    /** Remove one entry (call after DELETE). */
    fun remove(customer: Customer) {
        if (customer.phoneLong > 0L) map.remove(customer.phoneLong)
    }

    // ── Lookup ───────────────────────────────────────────────────────────────

    /**
     * Returns the matching customer or null.
     * Returns null (not-loaded signal) if the index has not been populated yet.
     */
    fun find(phone: String): Customer? {
        if (!loaded) return null
        val key = phoneToKey(phone)
        return if (key > 0L) map[key] else null
    }

    /** Full reset — used in tests or if the DB is wiped. */
    fun reset() {
        map.clear()
        loaded = false
    }
}
