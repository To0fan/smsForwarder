package com.smsforwarder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var senderInput: EditText
    private lateinit var destinationInput: EditText
    private lateinit var extraTextInput: EditText
    private lateinit var simSpinner: Spinner
    private lateinit var forwardingSwitch: Switch
    private lateinit var extraTextSwitch: Switch
    private lateinit var statusView: TextView

    private var simOptions: List<SimOption> = emptyList()

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshSimOptions()
        loadSettings()
        checkAndRequestInitialPermissions()
    }

    override fun onResume() {
        super.onResume()
        if (::simSpinner.isInitialized) refreshSimOptions()
    }

    private fun buildScreen() {
        val rtl = AppStrings.isPersian(this)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(Color.rgb(246, 248, 251))
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        val scrollView = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = t("app_title")
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(32, 45, 65))
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val languageButton = Button(this).apply {
            text = if (rtl) "English" else "فارسی"
            setOnClickListener {
                val next = if (rtl) "en" else "fa"
                preferences.edit().putString(KEY_LANGUAGE, next).apply()
                recreate()
            }
        }
        topRow.addView(title)
        topRow.addView(languageButton)

        val description = TextView(this).apply {
            text = t("description")
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
        }

        senderInput = createSenderInput(t("sender_hint"))
        destinationInput = createPhoneInput(t("destination_hint"))
        extraTextInput = EditText(this).apply {
            hint = t("extra_hint")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            textSize = 16f
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        simSpinner = Spinner(this)

        extraTextSwitch = Switch(this).apply {
            text = t("extra_switch")
            textSize = 15f
        }

        forwardingSwitch = Switch(this).apply {
            text = t("forward_switch")
            textSize = 16f
        }

        val saveButton = Button(this).apply {
            text = t("save")
            setOnClickListener { saveSettings() }
        }

        val permissionButton = Button(this).apply {
            text = t("permissions")
            setOnClickListener { requestMissingPermissions() }
        }

        val logButton = Button(this).apply {
            text = t("view_logs")
            setOnClickListener { showLogs() }
        }

        statusView = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(18), dp(12), dp(18))
        }

        content.addView(topRow)
        content.addView(description)
        addSpace(content, 22)
        addLabel(content, t("sender_label"))
        content.addView(senderInput)
        addSpace(content, 14)
        addLabel(content, t("destination_label"))
        content.addView(destinationInput)
        addSpace(content, 14)
        addLabel(content, t("extra_label"))
        content.addView(extraTextInput)
        content.addView(extraTextSwitch)
        addSpace(content, 18)
        addLabel(content, t("sim_label"))
        content.addView(simSpinner)
        addSpace(content, 16)
        content.addView(forwardingSwitch)
        addSpace(content, 12)
        content.addView(saveButton)
        content.addView(permissionButton)
        content.addView(logButton)
        addSpace(content, 8)
        content.addView(statusView)

        scrollView.addView(content)
        page.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(page)
    }

    private fun createSenderInput(hintText: String): EditText =
        EditText(this).apply {
            hint = hintText
            // Supports both numeric phone numbers and alphanumeric sender IDs such as BANK.
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            textSize = 16f
            setSingleLine(true)
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

    private fun createPhoneInput(hintText: String): EditText =
        EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_PHONE
            textSize = 16f
            setSingleLine(true)
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

    private fun addLabel(parent: LinearLayout, label: String) {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.rgb(55, 65, 80))
            typeface = Typeface.DEFAULT_BOLD
        })
    }

    private fun addSpace(parent: LinearLayout, heightDp: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(heightDp)))
    }

    private fun refreshSimOptions() {
        val savedSubscriptionId = preferences.getInt(KEY_SIM_SUBSCRIPTION_ID, INVALID_SUBSCRIPTION_ID)

        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            simOptions = emptyList()
            setSimSpinnerItems(listOf(t("grant_phone_permission")), INVALID_SUBSCRIPTION_ID)
            return
        }

        try {
            val subscriptionManager = getSystemService(SubscriptionManager::class.java)
            val activeSubscriptions: List<SubscriptionInfo> =
                subscriptionManager.activeSubscriptionInfoList.orEmpty()

            simOptions = activeSubscriptions
                .sortedBy { it.simSlotIndex }
                .map { info ->
                    val simNumber = info.simSlotIndex + 1
                    val carrier = info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                    val label = if (carrier != null) {
                        "${t("sim")} $simNumber — $carrier"
                    } else {
                        "${t("sim")} $simNumber"
                    }
                    SimOption(info.subscriptionId, label)
                }

            if (simOptions.isEmpty()) {
                setSimSpinnerItems(listOf(t("no_sim")), INVALID_SUBSCRIPTION_ID)
            } else {
                val selectedId = if (simOptions.any { it.subscriptionId == savedSubscriptionId }) {
                    savedSubscriptionId
                } else {
                    simOptions.first().subscriptionId
                }
                setSimSpinnerItems(simOptions.map { it.label }, selectedId)
            }
        } catch (_: SecurityException) {
            simOptions = emptyList()
            setSimSpinnerItems(listOf(t("sim_error")), INVALID_SUBSCRIPTION_ID)
        }
    }

    private fun setSimSpinnerItems(labels: List<String>, selectedSubscriptionId: Int) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        simSpinner.adapter = adapter

        val selectedIndex = simOptions.indexOfFirst {
            it.subscriptionId == selectedSubscriptionId
        }
        if (selectedIndex >= 0) simSpinner.setSelection(selectedIndex)
        else if (labels.isNotEmpty()) simSpinner.setSelection(0)
    }

    private fun loadSettings() {
        senderInput.setText(preferences.getString(KEY_SENDER, ""))
        destinationInput.setText(preferences.getString(KEY_DESTINATION, ""))
        extraTextInput.setText(preferences.getString(KEY_EXTRA_TEXT, ""))
        extraTextSwitch.isChecked = preferences.getBoolean(KEY_EXTRA_TEXT_ENABLED, false)
        forwardingSwitch.isChecked = preferences.getBoolean(KEY_ENABLED, false)
        updateStatus()
    }

    private fun saveSettings() {
        val sender = senderInput.text.toString().trim()
        val destination = destinationInput.text.toString().trim()
        val extraText = extraTextInput.text.toString()

        if (sender.isBlank()) {
            senderInput.error = t("sender_required")
            return
        }
        if (destination.isBlank()) {
            destinationInput.error = t("destination_required")
            return
        }
        if (SmsAddress.normalize(sender) == SmsAddress.normalize(destination)) {
            destinationInput.error = t("numbers_different")
            return
        }

        val phonePermissionGranted =
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED

        if (!phonePermissionGranted ||
            (forwardingSwitch.isChecked && !hasSmsPermissions())
        ) {
            requestMissingPermissions()
            return
        }

        if (simOptions.isEmpty()) refreshSimOptions()
        if (simOptions.isEmpty()) {
            updateStatus(t("no_sim_insert"))
            return
        }

        val selectedSim = simOptions.getOrNull(simSpinner.selectedItemPosition)
        if (selectedSim == null || selectedSim.subscriptionId < 0) {
            updateStatus(t("select_sim"))
            return
        }

        preferences.edit()
            .putString(KEY_SENDER, sender)
            .putString(KEY_DESTINATION, destination)
            .putString(KEY_EXTRA_TEXT, extraText)
            .putBoolean(KEY_EXTRA_TEXT_ENABLED, extraTextSwitch.isChecked)
            .putInt(KEY_SIM_SUBSCRIPTION_ID, selectedSim.subscriptionId)
            .putBoolean(KEY_ENABLED, forwardingSwitch.isChecked)
            .remove(KEY_LAST_ERROR)
            .apply()

        updateStatus()
        Toast.makeText(this, t("settings_saved"), Toast.LENGTH_SHORT).show()
    }

    private fun hasSmsPermissions(): Boolean {
        return arrayOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS
        ).all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun requiredPermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return permissions.toTypedArray()
    }

    private fun checkAndRequestInitialPermissions() {
        requestMissingPermissions()
    }

    private fun requestMissingPermissions() {
        val missing = requiredPermissions().filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_SMS_PERMISSIONS)
        } else {
            refreshSimOptions()
            updateStatus()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_SMS_PERMISSIONS) {
            refreshSimOptions()
            val missingSms = !hasSmsPermissions()
            val missingPhone = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
                PackageManager.PERMISSION_GRANTED
            val notificationMissing = Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED

            val message = when {
                missingSms || missingPhone -> t("permissions_missing")
                notificationMissing -> t("notification_permission_missing")
                else -> t("permissions_ok")
            }
            updateStatus(message)
        }
    }

    private fun updateStatus(overrideMessage: String? = null) {
        val enabled = preferences.getBoolean(KEY_ENABLED, false)
        val lastError = preferences.getString(KEY_LAST_ERROR, null)
        statusView.text = overrideMessage ?: when {
            enabled && lastError != null -> "${t("enabled_error")} $lastError"
            enabled -> t("enabled")
            else -> t("disabled")
        }
        statusView.setTextColor(
            if (enabled) Color.rgb(20, 125, 75) else Color.GRAY
        )
    }

    private fun showLogs() {
        val entries = ForwardLog.getEntries(this)
        val text = if (entries.isEmpty()) t("no_logs") else entries.joinToString("\n\n")
        val textView = TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            textDirection = if (AppStrings.isPersian(this@MainActivity)) {
                View.TEXT_DIRECTION_FIRST_STRONG_RTL
            } else {
                View.TEXT_DIRECTION_FIRST_STRONG_LTR
            }
        }
        val scroll = ScrollView(this).apply { addView(textView) }

        AlertDialog.Builder(this)
            .setTitle(t("logs_title"))
            .setView(scroll)
            .setNeutralButton(t("clear_logs")) { _, _ ->
                ForwardLog.clear(this)
                Toast.makeText(this, t("logs_cleared"), Toast.LENGTH_SHORT).show()
            }
            .setPositiveButton(t("close"), null)
            .show()
    }

    private fun t(key: String): String = AppStrings.get(this, key)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private data class SimOption(val subscriptionId: Int, val label: String)

    companion object {
        const val PREFERENCES_NAME = "forward_settings"
        const val KEY_SENDER = "source"
        const val KEY_DESTINATION = "destination"
        const val KEY_ENABLED = "enabled"
        const val KEY_LAST_ERROR = "last_error"
        const val KEY_SIM_SUBSCRIPTION_ID = "sim_subscription_id"
        const val KEY_EXTRA_TEXT = "extra_text"
        const val KEY_EXTRA_TEXT_ENABLED = "extra_text_enabled"
        const val KEY_LANGUAGE = "language"
        const val INVALID_SUBSCRIPTION_ID = -1
        const val REQUEST_SMS_PERMISSIONS = 100
    }
}
