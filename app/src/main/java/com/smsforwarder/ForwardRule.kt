package com.smsforwarder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ForwardRule(
    val id: String = UUID.randomUUID().toString(),
    val sender: String,
    val destination: String,
    val enabled: Boolean = true,
    val subscriptionId: Int,
    val addTextEnabled: Boolean = false,
    val extraText: String = "",
    val extraTextAtEnd: Boolean = false
)

object ForwardRuleStore {
    const val KEY_RULES = "forward_rules_json"
    private const val MAX_RULES = 20

    fun get(context: Context): MutableList<ForwardRule> {
        val prefs = context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RULES, null) ?: return migrateLegacy(context)
        return try {
            val array = JSONArray(raw)
            MutableList(array.length()) { index ->
                val item = array.getJSONObject(index)
                ForwardRule(
                    id = item.optString("id", UUID.randomUUID().toString()),
                    sender = item.optString("sender"),
                    destination = item.optString("destination"),
                    enabled = item.optBoolean("enabled", true),
                    subscriptionId = item.optInt("subscriptionId", -1),
                    addTextEnabled = item.optBoolean("addTextEnabled", false),
                    extraText = item.optString("extraText", ""),
                    extraTextAtEnd = item.optBoolean("extraTextAtEnd", false)
                )
            }
        } catch (_: Exception) { mutableListOf() }
    }

    fun save(context: Context, rules: List<ForwardRule>) {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(JSONObject().apply {
                put("id", rule.id)
                put("sender", rule.sender)
                put("destination", rule.destination)
                put("enabled", rule.enabled)
                put("subscriptionId", rule.subscriptionId)
                put("addTextEnabled", rule.addTextEnabled)
                put("extraText", rule.extraText)
                put("extraTextAtEnd", rule.extraTextAtEnd)
            })
        }
        context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RULES, array.toString()).apply()
    }

    fun migrateLegacy(context: Context): MutableList<ForwardRule> {
        val p = context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val sender = p.getString(MainActivity.KEY_SENDER, "").orEmpty().trim()
        val destination = p.getString(MainActivity.KEY_DESTINATION, "").orEmpty().trim()
        val rules = mutableListOf<ForwardRule>()
        if (sender.isNotBlank() && destination.isNotBlank()) {
            rules.add(ForwardRule(
                sender = sender,
                destination = destination,
                enabled = p.getBoolean(MainActivity.KEY_ENABLED, false),
                subscriptionId = p.getInt(MainActivity.KEY_SIM_SUBSCRIPTION_ID, -1),
                addTextEnabled = p.getBoolean(MainActivity.KEY_EXTRA_TEXT_ENABLED, false),
                extraText = p.getString(MainActivity.KEY_EXTRA_TEXT, "").orEmpty(),
                extraTextAtEnd = p.getBoolean(MainActivity.KEY_EXTRA_TEXT_AT_END, false)
            ))
        }
        save(context, rules)
        return rules
    }

    fun hasDuplicateSender(rules: List<ForwardRule>, sender: String, exceptId: String? = null): Boolean {
        val normalized = SmsAddress.normalize(sender)
        return rules.any { it.id != exceptId && SmsAddress.normalize(it.sender) == normalized }
    }

    const val LIMIT = MAX_RULES
}
