package com.smsforwarder

import android.content.Context

object AppStrings {
    fun isPersian(context: Context): Boolean =
        context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(MainActivity.KEY_LANGUAGE, "fa") != "en"

    fun get(context: Context, key: String): String {
        val fa = isPersian(context)
        val values = if (fa) persian else english
        return values[key] ?: english[key] ?: key
    }

    private val persian = mapOf(
        "app_title" to "انتقال خودکار پیامک",
        "description" to "ارسال خودکار پیامک‌های فرستنده مشخص به شماره مقصد",
        "sender_label" to "شماره یا نام فرستنده",
        "sender_hint" to "مثلاً 0912... یا BANK",
        "destination_label" to "شماره مقصد",
        "destination_hint" to "شماره دریافت‌کننده پیامک",
        "extra_label" to "متن اضافه‌شونده به پیامک",
        "extra_hint" to "متنی که در صورت فعال بودن، قبل از متن اصلی قرار می‌گیرد",
        "extra_switch" to "افزودن متن بالا به پیامک ارسالی",
        "sim_label" to "ارسال با سیم‌کارت",
        "sim" to "سیم‌کارت",
        "forward_switch" to "فعال‌سازی فوروارد خودکار",
        "save" to "ذخیره تنظیمات",
        "permissions" to "بررسی و درخواست مجوزها",
        "view_logs" to "مشاهده گزارش فورواردها",
        "grant_phone_permission" to "برای انتخاب سیم‌کارت مجوز تلفن را بدهید",
        "no_sim" to "سیم‌کارت فعالی شناسایی نشد",
        "sim_error" to "خواندن اطلاعات سیم‌کارت ممکن نیست",
        "sender_required" to "شماره یا نام فرستنده را وارد کنید",
        "destination_required" to "شماره مقصد را وارد کنید",
        "numbers_different" to "فرستنده و مقصد باید متفاوت باشند",
        "no_sim_insert" to "سیم‌کارت فعالی وجود ندارد. سیم‌کارت را فعال کنید.",
        "select_sim" to "یک سیم‌کارت فعال انتخاب کنید",
        "settings_saved" to "تنظیمات ذخیره شد",
        "permissions_missing" to "مجوزهای پیامک یا تلفن داده نشده‌اند",
        "notification_permission_missing" to "مجوز اعلان داده نشده؛ گزارش ثبت می‌شود اما اعلان نمایش داده نمی‌شود",
        "permissions_ok" to "مجوزهای موردنیاز بررسی شدند",
        "enabled_error" to "فوروارد فعال است. آخرین خطا:",
        "enabled" to "فوروارد خودکار فعال است",
        "disabled" to "فوروارد خودکار غیرفعال است",
        "logs_title" to "گزارش فورواردها",
        "no_logs" to "هنوز گزارشی ثبت نشده است.",
        "clear_logs" to "پاک کردن گزارش‌ها",
        "logs_cleared" to "گزارش‌ها پاک شدند",
        "close" to "بستن",
        "log_time" to "زمان",
        "log_sender" to "فرستنده",
        "log_destination" to "مقصد",
        "log_success" to "ارسال به اپراتور با موفقیت ثبت شد",
        "log_failed" to "ارسال ناموفق بود",
        "notification_title" to "فوروارد پیامک",
        "notification_success" to "پیامک از",
        "notification_to" to "به",
        "notification_failed" to "ارسال پیامک ناموفق بود"
    )

    private val english = mapOf(
        "app_title" to "SMS Forwarder ToOfan",
        "description" to "Automatically forward messages from a selected sender",
        "sender_label" to "Sender number or name",
        "sender_hint" to "For example 0912... or BANK",
        "destination_label" to "Destination number",
        "destination_hint" to "SMS recipient number",
        "extra_label" to "Text to add to the forwarded SMS",
        "extra_hint" to "When enabled, this text is placed before the original message",
        "extra_switch" to "Add the text above to outgoing SMS",
        "sim_label" to "Send using",
        "sim" to "SIM",
        "forward_switch" to "Enable automatic forwarding",
        "save" to "Save settings",
        "permissions" to "Check and request permissions",
        "view_logs" to "View forwarding log",
        "grant_phone_permission" to "Grant phone permission to select a SIM",
        "no_sim" to "No active SIM detected",
        "sim_error" to "Unable to read SIM information",
        "sender_required" to "Enter the sender number or name",
        "destination_required" to "Enter the destination number",
        "numbers_different" to "Sender and destination must be different",
        "no_sim_insert" to "No active SIM is available. Insert/enable a SIM.",
        "select_sim" to "Select an active SIM card",
        "settings_saved" to "Settings saved",
        "permissions_missing" to "SMS or phone permissions were not granted",
        "notification_permission_missing" to "Notification permission is missing; logs will still be saved",
        "permissions_ok" to "Required permissions checked",
        "enabled_error" to "Forwarding is enabled. Last error:",
        "enabled" to "Automatic forwarding is enabled",
        "disabled" to "Automatic forwarding is disabled",
        "logs_title" to "Forwarding log",
        "no_logs" to "No forwarding records yet.",
        "clear_logs" to "Clear logs",
        "logs_cleared" to "Logs cleared",
        "close" to "Close",
        "log_time" to "Time",
        "log_sender" to "Sender",
        "log_destination" to "Destination",
        "log_success" to "Submitted to carrier successfully",
        "log_failed" to "Sending failed",
        "notification_title" to "SMS forwarded",
        "notification_success" to "Message from",
        "notification_to" to "to",
        "notification_failed" to "SMS sending failed"
    )
}
