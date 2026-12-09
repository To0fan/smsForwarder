package com.smsforwarder

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var senderInput: EditText
    private lateinit var destinationInput: EditText
    private lateinit var forwardingSwitch: Switch
    private lateinit var statusView: TextView

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    private val requiredPermissions = arrayOf(
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.SEND_SMS
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        loadSettings()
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

        forwardingSwitch = Switch(this).apply {
            text = "Enable automatic forwarding"
            textSize = 16f
        }

        val saveButton = Button(this).apply {
            text = "Save settings"
            setOnClickListener { saveSettings() }
        }

        val permissionButton = Button(this).apply {
            text = "Grant SMS permissions"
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
            singleLine = true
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

        if (forwardingSwitch.isChecked && !hasSmsPermissions()) {
            requestSmsPermissions()
            return
        }

        preferences.edit()
            .putString(KEY_SENDER, sender)
            .putString(KEY_DESTINATION, destination)
            .putBoolean(KEY_ENABLED, forwardingSwitch.isChecked)
            .remove(KEY_LAST_ERROR)
            .apply()

        updateStatus()
        Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
    }

    private fun hasSmsPermissions(): Boolean {
        return requiredPermissions.all { permission ->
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
            if (hasSmsPermissions()) {
                saveSettings()
            } else {
                forwardingSwitch.isChecked = false
                updateStatus("SMS permissions were not granted.")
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

    companion object {
        const val PREFERENCES_NAME = "forward_settings"
        const val KEY_SENDER = "source"
        const val KEY_DESTINATION = "destination"
        const val KEY_ENABLED = "enabled"
        const val KEY_LAST_ERROR = "last_error"
        const val REQUEST_SMS_PERMISSIONS = 100
    }
}
