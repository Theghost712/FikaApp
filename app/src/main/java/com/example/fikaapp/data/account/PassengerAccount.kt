package com.example.fikaapp.data.account

import android.content.Context
import org.json.JSONObject

/** The passenger registered on this device. */
data class PassengerAccount(val id: String, val name: String, val phone: String)

/** Remembers the registered account on this device, so registration happens only once. */
class PassengerAccountStore(context: Context) {

    private val prefs = context.getSharedPreferences("passenger_account", Context.MODE_PRIVATE)

    fun load(): PassengerAccount? {
        val raw = prefs.getString(KEY, null) ?: return null
        val o = JSONObject(raw)
        return PassengerAccount(o.getString("id"), o.getString("name"), o.getString("phone"))
    }

    fun save(account: PassengerAccount) {
        val o = JSONObject()
            .put("id", account.id)
            .put("name", account.name)
            .put("phone", account.phone)
        prefs.edit().putString(KEY, o.toString()).apply()
    }

    private companion object {
        const val KEY = "account"
    }
}
