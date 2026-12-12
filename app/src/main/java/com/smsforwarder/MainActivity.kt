package com.smsforwarder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.res.ColorStateList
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
import android.widget.ListView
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
    private lateinit var extraPositionSpinner: Spinner
    private lateinit var forwardingSwitch: Switch
    private lateinit var extraTextSwitch: Switch
    private lateinit var statusView: TextView
    private lateinit var selectedRuleView: TextView
    private lateinit var mainScrollView: ScrollView

    private var selectedRuleId: String? = null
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
        if (::simSpinner.isInitialized) {
            refreshSimOptions()
            selectedRuleId?.let { id ->
                ForwardRuleStore.get(this).firstOrNull { it.id == id }?.let { rule ->
                    val index = simOptions.indexOfFirst { it.subscriptionId == rule.subscriptionId }
                    if (index >= 0) simSpinner.setSelection(index)
                }
            }
        }
    }

    private fun buildScreen() {
        val rtl = AppStrings.isPersian(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(22))
            setBackgroundColor(CANVAS)
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        mainScrollView = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = gradient(
                intArrayOf(PRIMARY_DARK, PRIMARY), dp(24), null
            )
            elevation = dp(3).toFloat()
        }
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = t("app_title")
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val menuButton = Button(this).apply {
            text = "☰"
            textSize = 23f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = gradient(intArrayOf(0x33FFFFFF, 0x22FFFFFF), dp(18), 0x66FFFFFF.toInt())
            setPadding(dp(15), dp(2), dp(15), dp(2))
            minWidth = dp(48)
            minHeight = dp(44)
            stateListAnimator = null
            contentDescription = t("menu")
            setOnClickListener { showMainMenu(this) }
        }
        topRow.addView(title)
        topRow.addView(menuButton)
        hero.addView(topRow)
        val description = TextView(this).apply {
            text = t("description")
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFE5EEFF.toInt())
            setPadding(dp(8), dp(10), dp(8), 0)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        hero.addView(description)
        content.addView(hero, marginParams(bottom = 12))

        val rulesButton = createActionButton(t("manage_rules"), PRIMARY) {
            showRulesManager()
        }
        content.addView(rulesButton, marginParams(bottom = 8))
        selectedRuleView = TextView(this).apply {
            text = t("new_rule")
            textSize = 16f
            setTextColor(TEXT_SECONDARY)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = gradient(intArrayOf(0xFFEAF1FF.toInt(), 0xFFF2F6FF.toInt()), dp(12), null)
        }
        content.addView(selectedRuleView, marginParams(bottom = 14))

        val detailsCard = createCard()
        addSectionHeading(detailsCard, if (rtl) "تنظیمات پیامک" else "MESSAGE SETTINGS")
        senderInput = createSenderInput(t("sender_hint"))
        destinationInput = createPhoneInput(t("destination_hint"))
        extraTextInput = EditText(this).apply {
            hint = t("extra_hint")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            textSize = 15f
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setTextColor(TEXT_PRIMARY)
            setHintTextColor(TEXT_MUTED)
            background = inputBackground()
        }
        addField(detailsCard, t("sender_label"), senderInput)
        addField(detailsCard, t("destination_label"), destinationInput)
        addField(detailsCard, t("extra_label"), extraTextInput, bottom = 8)
        extraTextSwitch = Switch(this).apply {
            text = t("extra_switch")
            textSize = 14f
            setTextColor(TEXT_PRIMARY)
            buttonTintList = ColorStateList.valueOf(PRIMARY)
            thumbTintList = switchThumbColors()
            trackTintList = switchTrackColors()
            setPadding(0, dp(4), 0, dp(4))
        }
        detailsCard.addView(extraTextSwitch, marginParams(top = 2, bottom = 8))
        addLabel(detailsCard, t("extra_position_label"))
        extraPositionSpinner = Spinner(this).apply {
            background = inputBackground()
            setPadding(dp(10), dp(3), dp(10), dp(3))
            adapter = createSpinnerAdapter(listOf(t("extra_position_start"), t("extra_position_end")))
        }
        detailsCard.addView(extraPositionSpinner, marginParams(top = 6, bottom = 2))
        content.addView(detailsCard, marginParams(bottom = 14))

        val deliveryCard = createCard()
        addSectionHeading(deliveryCard, if (rtl) "ارسال و وضعیت" else "DELIVERY & STATUS")
        addLabel(deliveryCard, t("sim_label"))
        simSpinner = Spinner(this).apply {
            background = inputBackground()
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }
        deliveryCard.addView(simSpinner, marginParams(top = 7, bottom = 12))
        forwardingSwitch = Switch(this).apply {
            text = t("forward_switch")
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(TEXT_PRIMARY)
            thumbTintList = switchThumbColors()
            trackTintList = switchTrackColors()
            setPadding(0, dp(5), 0, dp(5))
        }
        deliveryCard.addView(forwardingSwitch, marginParams(top = 2, bottom = 10))
        statusView = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = gradient(intArrayOf(0xFFEAF1FF.toInt(), 0xFFF2F6FF.toInt()), dp(14), null)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        deliveryCard.addView(statusView, marginParams(top = 2))
        content.addView(deliveryCard, marginParams(bottom = 14))

        val saveButton = createActionButton(t("save_rule"), PRIMARY) { saveSettings() }
        content.addView(saveButton, marginParams(top = 4, bottom = 10))

        mainScrollView.addView(content)
        page.addView(mainScrollView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        setContentView(page)
        if (rtl) applyPersianFont(page)
    }

    private fun showRulesManager() {
        val rules = ForwardRuleStore.get(this)
        val rows = if (rules.isEmpty()) listOf(t("no_rules")) else rules.mapIndexed { index, rule ->
            val state = if (rule.enabled) t("rule_on") else t("rule_off")
            "${index + 1}. ${rule.sender}  →  ${rule.destination}\n$state"
        }
        val list = ListView(this).apply {
            adapter = createTextListAdapter(rows)
            dividerHeight = dp(1)
            setOnItemClickListener { _, _, which, _ ->
                if (rules.isNotEmpty()) {
                    loadRuleToMain(rules[which])
                    managerDialog?.dismiss()
                }
            }
            setOnItemLongClickListener { _, _, which, _ ->
                if (rules.isNotEmpty()) confirmDeleteRule(rules[which])
                true
            }
        }
        val managerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = t("rules_hint")
                textSize = 16f
                setTextColor(TEXT_SECONDARY)
                setPadding(dp(18), dp(12), dp(18), dp(8))
            })
            addView(list, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(360)
            ))
        }
        managerDialog = AlertDialog.Builder(this)
            .setTitle("${t("rules_title")} (${rules.size}/${ForwardRuleStore.LIMIT})")
            .setView(managerContent)
            .setPositiveButton(t("add_rule")) { dialog, _ ->
                dialog.dismiss()
                prepareNewRule()
            }
            .setNegativeButton(t("close"), null)
            .create()
        managerDialog?.show()
        if (AppStrings.isPersian(this)) applyPersianFont(managerDialog!!.window?.decorView)
    }

    private var managerDialog: AlertDialog? = null

    private fun confirmDeleteRule(rule: ForwardRule) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(t("delete_rule"))
            .setMessage(t("confirm_delete_rule"))
            .setNegativeButton(t("close"), null)
            .setPositiveButton(t("delete_rule")) { _, _ ->
                val updated = ForwardRuleStore.get(this).filterNot { it.id == rule.id }
                ForwardRuleStore.save(this, updated)
                if (selectedRuleId == rule.id) prepareNewRule()
                managerDialog?.dismiss()
                showRulesManager()
            }
            .create()
        dialog.show()
        if (AppStrings.isPersian(this)) applyPersianFont(dialog.window?.decorView)
    }

    private fun prepareNewRule() {
        selectedRuleId = null
        senderInput.setText("")
        destinationInput.setText("")
        extraTextInput.setText("")
        forwardingSwitch.isChecked = true
        extraTextSwitch.isChecked = false
        extraPositionSpinner.setSelection(0)
        refreshSimOptions()
        selectedRuleView.text = t("new_rule")
        updateStatus()
        mainScrollView.post { mainScrollView.smoothScrollTo(0, 0) }
    }

    private fun loadRuleToMain(rule: ForwardRule) {
        selectedRuleId = rule.id
        senderInput.setText(rule.sender)
        destinationInput.setText(rule.destination)
        extraTextInput.setText(rule.extraText)
        forwardingSwitch.isChecked = rule.enabled
        extraTextSwitch.isChecked = rule.addTextEnabled
        extraPositionSpinner.setSelection(if (rule.extraTextAtEnd) 1 else 0)
        refreshSimOptions()
        val simIndex = simOptions.indexOfFirst { it.subscriptionId == rule.subscriptionId }
        if (simIndex >= 0) simSpinner.setSelection(simIndex)
        val number = ForwardRuleStore.get(this).indexOfFirst { it.id == rule.id } + 1
        selectedRuleView.text = "${t("selected_rule")} $number/20 · ${rule.sender}"
        updateStatus()
        mainScrollView.post { mainScrollView.smoothScrollTo(0, 0) }
    }

    private fun showMainMenu(anchor: View) {
        val options = arrayOf(
            t("change_language"),
            t("permissions"),
            t("view_logs"),
            t("manage_rules")
        )
        val dialog = AlertDialog.Builder(this)
            .setTitle(t("menu"))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val next = if (AppStrings.isPersian(this)) "en" else "fa"
                        preferences.edit().putString(KEY_LANGUAGE, next).apply()
                        recreate()
                    }
                    1 -> requestMissingPermissions()
                    2 -> showLogs()
                    3 -> showRulesManager()
                }
            }
            .setNegativeButton(t("close"), null)
            .create()
        dialog.show()
        if (AppStrings.isPersian(this)) applyPersianFont(dialog.window?.decorView)
    }

    private fun applyPersianFont(view: View?) {
        if (view == null) return
        val font = try {
            Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf")
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        when (view) {
            is TextView -> {
                view.typeface = font
                view.textSize = 16f
            }
            is ViewGroup -> for (index in 0 until view.childCount) applyPersianFont(view.getChildAt(index))
        }
    }

    private fun createCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = if (AppStrings.isPersian(this@MainActivity)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        setPadding(dp(18), dp(17), dp(18), dp(17))
        background = gradient(intArrayOf(Color.WHITE, 0xFFFCFDFF.toInt()), dp(20), 0xFFE7ECF4.toInt())
        elevation = dp(2).toFloat()
    }

    private fun addSectionHeading(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 12f
            letterSpacing = 0.08f
            setTextColor(PRIMARY)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, 0, 0, dp(14))
        })
    }

    private fun addField(parent: LinearLayout, label: String, field: View, bottom: Int = 13) {
        addLabel(parent, label)
        parent.addView(field, marginParams(top = 6, bottom = bottom))
    }

    private fun createActionButton(label: String, color: Int, outlined: Boolean = false, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (outlined) PRIMARY_DARK else Color.WHITE)
            background = if (outlined) {
                gradient(intArrayOf(Color.WHITE, Color.WHITE), dp(14), 0xFFCBD8EB.toInt())
            } else {
                gradient(intArrayOf(color, if (color == PRIMARY) PRIMARY_DARK else 0xFF536985.toInt()), dp(14), null)
            }
            minHeight = dp(50)
            setPadding(dp(14), dp(5), dp(14), dp(5))
            elevation = if (outlined) 0f else dp(2).toFloat()
            stateListAnimator = null
            setOnClickListener { action() }
        }

    private fun createSenderInput(hintText: String): EditText =
        EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            textSize = 15f
            setSingleLine(true)
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setTextColor(TEXT_PRIMARY)
            setHintTextColor(TEXT_MUTED)
            background = inputBackground()
        }

    private fun createPhoneInput(hintText: String): EditText =
        EditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_PHONE
            textSize = 15f
            setSingleLine(true)
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setTextColor(TEXT_PRIMARY)
            setHintTextColor(TEXT_MUTED)
            background = inputBackground()
        }

    private fun inputBackground(): GradientDrawable =
        gradient(intArrayOf(0xFFF8FAFD.toInt(), 0xFFF8FAFD.toInt()), dp(12), 0xFFDCE4F0.toInt())

    private fun gradient(colors: IntArray, radius: Int, stroke: Int?): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadius = radius.toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun marginParams(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            if (top != 0 || bottom != 0) setMargins(0, dp(top), 0, dp(bottom))
        }

    private fun addLabel(parent: LinearLayout, label: String) {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(TEXT_SECONDARY)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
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

    private fun createTextListAdapter(items: List<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                super.getView(position, convertView, parent).also { view ->
                    if (AppStrings.isPersian(this@MainActivity) && view is TextView) {
                        view.typeface = try { Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf") } catch (_: Exception) { Typeface.DEFAULT }
                        view.textSize = 16f
                    }
                }
        }

    private fun createSpinnerAdapter(items: List<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                super.getView(position, convertView, parent).also { view ->
                    if (AppStrings.isPersian(this@MainActivity) && view is TextView) {
                        view.typeface = try { Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf") } catch (_: Exception) { Typeface.DEFAULT }
                        view.textSize = 16f
                    }
                }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                super.getDropDownView(position, convertView, parent).also { view ->
                    if (AppStrings.isPersian(this@MainActivity) && view is TextView) {
                        view.typeface = try { Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf") } catch (_: Exception) { Typeface.DEFAULT }
                        view.textSize = 16f
                    }
                }
        }.also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

    private fun setSimSpinnerItems(labels: List<String>, selectedSubscriptionId: Int) {
        val adapter = createSpinnerAdapter(labels)
        simSpinner.adapter = adapter

        val selectedIndex = simOptions.indexOfFirst {
            it.subscriptionId == selectedSubscriptionId
        }
        if (selectedIndex >= 0) simSpinner.setSelection(selectedIndex)
        else if (labels.isNotEmpty()) simSpinner.setSelection(0)
    }

    private fun loadSettings() {
        val rules = ForwardRuleStore.get(this)
        if (rules.isNotEmpty()) {
            loadRuleToMain(rules.first())
        } else {
            senderInput.setText(preferences.getString(KEY_SENDER, ""))
            destinationInput.setText(preferences.getString(KEY_DESTINATION, ""))
            extraTextInput.setText(preferences.getString(KEY_EXTRA_TEXT, ""))
            extraTextSwitch.isChecked = preferences.getBoolean(KEY_EXTRA_TEXT_ENABLED, false)
            extraPositionSpinner.setSelection(if (preferences.getBoolean(KEY_EXTRA_TEXT_AT_END, false)) 1 else 0)
            forwardingSwitch.isChecked = preferences.getBoolean(KEY_ENABLED, false)
            selectedRuleView.text = t("new_rule")
            updateStatus()
        }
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
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        if (!phonePermissionGranted || (forwardingSwitch.isChecked && !hasSmsPermissions())) {
            requestMissingPermissions()
            return
        }

        if (simOptions.isEmpty()) refreshSimOptions()
        val selectedSim = simOptions.getOrNull(simSpinner.selectedItemPosition)
        if (selectedSim == null || selectedSim.subscriptionId < 0) {
            updateStatus(t("select_sim"))
            return
        }

        val latest = ForwardRuleStore.get(this)
        if (ForwardRuleStore.hasDuplicateSender(latest, sender, selectedRuleId)) {
            senderInput.error = t("duplicate_sender")
            return
        }
        if (selectedRuleId == null && latest.size >= ForwardRuleStore.LIMIT) {
            Toast.makeText(this, t("rule_limit"), Toast.LENGTH_LONG).show()
            return
        }
        if (selectedRuleId != null && latest.none { it.id == selectedRuleId }) {
            selectedRuleId = null
        }

        val rule = ForwardRule(
            id = selectedRuleId ?: java.util.UUID.randomUUID().toString(),
            sender = sender,
            destination = destination,
            enabled = forwardingSwitch.isChecked,
            subscriptionId = selectedSim.subscriptionId,
            addTextEnabled = extraTextSwitch.isChecked,
            extraText = extraText,
            extraTextAtEnd = extraPositionSpinner.selectedItemPosition == 1
        )
        val updated = latest.toMutableList()
        val existingIndex = updated.indexOfFirst { it.id == rule.id }
        if (existingIndex >= 0) updated[existingIndex] = rule else updated.add(rule)
        if (updated.size > ForwardRuleStore.LIMIT) {
            Toast.makeText(this, t("rule_limit"), Toast.LENGTH_LONG).show()
            return
        }
        ForwardRuleStore.save(this, updated)
        selectedRuleId = rule.id

        // Keep legacy preferences synchronized for compatibility with older app components.
        preferences.edit()
            .putString(KEY_SENDER, sender)
            .putString(KEY_DESTINATION, destination)
            .putString(KEY_EXTRA_TEXT, extraText)
            .putBoolean(KEY_EXTRA_TEXT_ENABLED, extraTextSwitch.isChecked)
            .putBoolean(KEY_EXTRA_TEXT_AT_END, extraPositionSpinner.selectedItemPosition == 1)
            .putInt(KEY_SIM_SUBSCRIPTION_ID, selectedSim.subscriptionId)
            .putBoolean(KEY_ENABLED, forwardingSwitch.isChecked)
            .remove(KEY_LAST_ERROR)
            .apply()

        loadRuleToMain(rule)
        Toast.makeText(this, t("rule_saved"), Toast.LENGTH_SHORT).show()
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
        val enabled = forwardingSwitch.isChecked
        val lastError = preferences.getString(KEY_LAST_ERROR, null)
        statusView.text = overrideMessage ?: when {
            enabled && lastError != null -> "${t("enabled_error")} $lastError"
            enabled -> t("enabled")
            else -> t("disabled")
        }
        statusView.setTextColor(
            if (enabled) SUCCESS else TEXT_MUTED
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
            .create().also { dialog ->
                dialog.show()
                if (AppStrings.isPersian(this)) applyPersianFont(dialog.window?.decorView)
            }
    }

    private fun switchThumbColors(): ColorStateList = ColorStateList(
        arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf()
        ),
        intArrayOf(PRIMARY, SWITCH_OFF)
    )

    private fun switchTrackColors(): ColorStateList = ColorStateList(
        arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf()
        ),
        intArrayOf(0x667A91B8, 0x669E9E9E)
    )

    private fun t(key: String): String = AppStrings.get(this, key)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private data class SimOption(val subscriptionId: Int, val label: String)

    companion object {
        private val CANVAS = 0xFFF3F6FB.toInt()
        private val PRIMARY = 0xFF246BCE.toInt()
        private val PRIMARY_DARK = 0xFF174A91.toInt()
        private val SECONDARY = 0xFF536985.toInt()
        private val TEXT_PRIMARY = 0xFF1D2939.toInt()
        private val TEXT_SECONDARY = 0xFF46566D.toInt()
        private val TEXT_MUTED = 0xFF7C899B.toInt()
        private val SWITCH_OFF = 0xFF9E9E9E.toInt()
        private val SUCCESS = 0xFF16845B.toInt()
        const val PREFERENCES_NAME = "forward_settings"
        const val KEY_SENDER = "source"
        const val KEY_DESTINATION = "destination"
        const val KEY_ENABLED = "enabled"
        const val KEY_LAST_ERROR = "last_error"
        const val KEY_SIM_SUBSCRIPTION_ID = "sim_subscription_id"
        const val KEY_EXTRA_TEXT = "extra_text"
        const val KEY_EXTRA_TEXT_ENABLED = "extra_text_enabled"
        const val KEY_EXTRA_TEXT_AT_END = "extra_text_at_end"
        const val KEY_LANGUAGE = "language"
        const val INVALID_SUBSCRIPTION_ID = -1
        const val REQUEST_SMS_PERMISSIONS = 100
    }
}
