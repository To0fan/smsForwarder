package com.smsforwarder

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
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
    private lateinit var simSpinner: Spinner
    private lateinit var forwardingSwitch: Switch
    private lateinit var statusView: TextView

    private var simOptions: List<SimOption> = emptyList()

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    private val requiredPermissions = arrayOf(
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.SEND_SMS,
        Manifest.permission.READ_PHONE_STATE
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshSimOptions()
        loadSettings()
    }

    override fun onResume() {
        super.onResume()
        if (::simSpinner.isInitialized) {
            refreshSimOptions()
        }
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
            setBackgroundColor(Color.rgb(246, 248, 251))
        }

        val scrollView = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val title = TextView(this).apply {
            text = "SMS Forwarder"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(32, 45, 65))
            typeface = Typeface.DEFAULT_BOLD
        }

        val description = TextView(this).apply {
            text = "Automatically forward messages from one selected sender"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
        }

        senderInput = createPhoneInput("Sender phone number")
        destinationInput = createPhoneInput("Destination phone number")

        simSpinner = Spinner(this)

        forwardingSwitch = Switch(this).apply {
            text = "Enable automatic forwarding"
            textSize = 16f
        }

        val saveButton = Button(this).apply {
            text = "Save settings"
            setOnClickListener { saveSettings() }
        }

        val permissionButton = Button(this).apply {
            text = "Grant SMS and phone permissions"
            setOnClickListener { requestSmsPermissions() }
        }

        statusView = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(18), dp(12), dp(18))
        }

        content.addView(title)
        content.addView(description)
        addSpace(content, 28)
        addLabel(content, "Sender number")
        content.addView(senderInput)
        addSpace(content, 16)
        addLabel(content, "Destination number")
        content.addView(destinationInput)
        addSpace(content, 20)
        addLabel(content, "Send using")
        content.addView(simSpinner)
        addSpace(content, 20)
        content.addView(forwardingSwitch)
        addSpace(content, 16)
        content.addView(saveButton)
        content.addView(permissionButton)
        addSpace(content, 12)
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

    private fun createPhoneInput(hintText: String): EditText {
        return EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_PHONE
            textSize = 16f
            setSingleLine(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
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
            setSimSpinnerItems(
                listOf("Grant phone permission to select a SIM"),
                INVALID_SUBSCRIPTION_ID
            )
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
                        "SIM $simNumber — $carrier"
                    } else {
                        "SIM $simNumber"
                    }
                    SimOption(info.subscriptionId, label)
                }

            if (simOptions.isEmpty()) {
                setSimSpinnerItems(
                    listOf("No active SIM detected"),
                    INVALID_SUBSCRIPTION_ID
                )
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
            setSimSpinnerItems(
                listOf("Unable to read SIM information"),
                INVALID_SUBSCRIPTION_ID
            )
        }
    }

    private fun setSimSpinnerItems(labels: List<String>, selectedSubscriptionId: Int) {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        simSpinner.adapter = adapter

        val selectedIndex = simOptions.indexOfFirst {
            it.subscriptionId == selectedSubscriptionId
        }

        if (selectedIndex >= 0) {
            simSpinner.setSelection(selectedIndex)
        } else if (labels.isNotEmpty()) {
            simSpinner.setSelection(0)
        }
    }

    private fun loadSettings() {
        senderInput.setText(preferences.getString(KEY_SENDER, ""))
        destinationInput.setText(preferences.getString(KEY_DESTINATION, ""))
        forwardingSwitch.isChecked = preferences.getBoolean(KEY_ENABLED, false)
        updateStatus()
    }

    private fun saveSettings() {
        val sender = senderInput.text.toString().trim()
        val destination = destinationInput.text.toString().trim()

        if (sender.isBlank()) {
            senderInput.error = "Enter the sender number"
            return
        }

        if (destination.isBlank()) {
            destinationInput.error = "Enter the destination number"
            return
        }

        if (digitsOnly(sender) == digitsOnly(destination)) {
            destinationInput.error = "Sender and destination must be different"
            return
        }

        val phonePermissionGranted =
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED

        if (!phonePermissionGranted ||
            (forwardingSwitch.isChecked && !hasSmsPermissions())
        ) {
            requestSmsPermissions()
            return
        }

        if (simOptions.isEmpty()) {
            refreshSimOptions()
        }

        if (simOptions.isEmpty()) {
            updateStatus("No active SIM is available. Insert/enable a SIM and try again.")
            return
        }

        val selectedIndex = simSpinner.selectedItemPosition
        val selectedSim = simOptions.getOrNull(selectedIndex)

        if (selectedSim == null || selectedSim.subscriptionId < 0) {
            updateStatus("Select an active SIM card.")
            return
        }

        preferences.edit()
            .putString(KEY_SENDER, sender)
            .putString(KEY_DESTINATION, destination)
            .putInt(KEY_SIM_SUBSCRIPTION_ID, selectedSim.subscriptionId)
            .putBoolean(KEY_ENABLED, forwardingSwitch.isChecked)
            .remove(KEY_LAST_ERROR)
            .apply()

        updateStatus()
        Toast.makeText(
            this,
            "Settings saved. Sending with ${selectedSim.label}",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun hasSmsPermissions(): Boolean {
        return arrayOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS
        ).all { permission ->
            checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestSmsPermissions() {
        requestPermissions(requiredPermissions, REQUEST_SMS_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == REQUEST_SMS_PERMISSIONS) {
            refreshSimOptions()

            val phonePermissionGranted =
                checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                    PackageManager.PERMISSION_GRANTED

            if (phonePermissionGranted &&
                (!forwardingSwitch.isChecked || hasSmsPermissions())
            ) {
                saveSettings()
            } else {
                forwardingSwitch.isChecked = false
                updateStatus("Required permissions were not granted.")
            }
        }
    }

    private fun updateStatus(overrideMessage: String? = null) {
        val enabled = preferences.getBoolean(KEY_ENABLED, false)
        val lastError = preferences.getString(KEY_LAST_ERROR, null)

        statusView.text = overrideMessage ?: when {
            enabled && lastError != null -> "Forwarding is enabled. Last error: $lastError"
            enabled -> "Forwarding is enabled"
            else -> "Forwarding is disabled"
        }

        statusView.setTextColor(
            if (enabled) Color.rgb(20, 125, 75) else Color.GRAY
        )
    }

    private fun digitsOnly(value: String): String = value.filter(Char::isDigit)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private data class SimOption(
        val subscriptionId: Int,
        val label: String
    )

    companion object {
        const val PREFERENCES_NAME = "forward_settings"
        const val KEY_SENDER = "source"
        const val KEY_DESTINATION = "destination"
        const val KEY_ENABLED = "enabled"
        const val KEY_LAST_ERROR = "last_error"
        const val KEY_SIM_SUBSCRIPTION_ID = "sim_subscription_id"
        const val INVALID_SUBSCRIPTION_ID = -1
        const val REQUEST_SMS_PERMISSIONS = 100
    }
}
