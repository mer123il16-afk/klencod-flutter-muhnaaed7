package com.hind.aicontrol

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.provider.Settings.Secure
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 10, 24)
    private val panel = Color.rgb(20, 24, 48)
    private val purple = Color.rgb(137, 83, 255)
    private val cyan = Color.rgb(42, 190, 255)
    private val muted = Color.rgb(166, 177, 205)
    private lateinit var appSpinner: Spinner
    private lateinit var command: EditText
    private lateinit var status: TextView
    private lateinit var planBox: LinearLayout
    private lateinit var historyBox: LinearLayout
    private var currentPlan: List<String> = emptyList()
    private var currentPrompt: String = ""
    private var selectedPackage: String? = null
    private var selectedLabel: String? = null

    data class AppEntry(val label: String, val packageName: String, val icon: android.graphics.drawable.Drawable) {
        override fun toString() = label
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        renderHistory()
        updatePermissionStatus()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(14)); setBackgroundColor(bg); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val hero = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(15), dp(14), dp(15)); background = rounded(panel, 20) }
        val logo = ImageView(this).apply { setImageResource(R.mipmap.ic_launcher); scaleType = ImageView.ScaleType.CENTER_CROP }
        hero.addView(logo, LinearLayout.LayoutParams(dp(62), dp(62)))
        val heroText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        heroText.addView(label("HIND", 27f, true))
        heroText.addView(label("SMART ACTION ASSISTANT", 10f, true).apply { setTextColor(cyan) })
        heroText.addView(label("مساعد تنفيذ ذكي لتطبيقاتك", 13f).apply { setTextColor(muted) })
        hero.addView(heroText, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(hero)
        content.addView(section("١. اختر التطبيق"))
        appSpinner = Spinner(this)
        refreshApps(false)
        content.addView(card(appSpinner))
        content.addView(button("تحديث التطبيقات", false) { refreshApps(true) })
        content.addView(section("٢. صلاحية التحكم"))
        val permissionRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(10), dp(12), dp(10)); background = rounded(panel, 16) }
        permissionRow.addView(label("خدمة إمكانية الوصول", 15f, true))
        status = label("جارٍ فحص الصلاحية…", 12f).apply { setTextColor(muted) }
        permissionRow.addView(status)
        permissionRow.addView(label("طريقة التفعيل: افتح صفحة HIND في إعدادات إمكانية الوصول، ثم فعّل استخدام الخدمة ووافق على رسالة النظام. ارجع إلى HIND؛ ستتحدث الحالة تلقائياً.", 12f).apply { setTextColor(muted) })
        content.addView(permissionRow)
        content.addView(button("تفعيل صلاحية HIND", true) { openPermissionSettings() })
        content.addView(button("فحص الصلاحية الآن", false) { updatePermissionStatus(); toast(if (isServiceEnabled()) "الصلاحية مفعّلة" else "الصلاحية غير مفعّلة بعد") })
        content.addView(section("٣. اكتب أمرك"))
        command = EditText(this).apply {
            hint = "مثال: افتح ChatGPT واكتب: صمّم لي لعبة كرة قدم ثلاثية الأبعاد"
            setTextColor(Color.WHITE); setHintTextColor(muted); textSize = 15f; minLines = 4; gravity = Gravity.TOP or Gravity.RIGHT
            setPadding(dp(14), dp(14), dp(14), dp(14)); background = rounded(panel, 14)
        }
        content.addView(command, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        content.addView(button("حلّل الأمر", true) { createPlan() })
        content.addView(section("خطة التنفيذ"))
        planBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(label("اكتب أمراً ثم اضغط تحليل الأمر.", 13f).apply { setTextColor(muted) }) }
        content.addView(card(planBox))
        content.addView(button("ابدأ التنفيذ وافتح التطبيق", true) { startWorkflow() })
        content.addView(button("إعادة المحاولة داخل التطبيق المحدد", false) { startWorkflow() })
        content.addView(section("سجل النشاط"))
        historyBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(card(historyBox))
        content.addView(button("مسح السجل", false) { getSharedPreferences("hind_tasks", MODE_PRIVATE).edit().remove("history").apply(); renderHistory(); toast("تم مسح السجل") })
        content.addView(section("ماذا يستطيع HIND؟"))
        content.addView(label("يفتح التطبيق الذي تختاره، ويحلل صياغة الأمر محلياً، ثم يحاول إدخال النص في خانة كتابة ظاهرة بعد تأكيدك. لا يرسل الرسالة ولا يضغط موافق أو ينفّذ عمليات حساسة تلقائياً. قد تختلف واجهات التطبيقات، لذلك قد تحتاج إلى اختيار خانة الكتابة بنفسك.", 12f).apply { setTextColor(muted) })
        content.addView(label("تنبيه: التحليل الحالي محلي بقواعد ذكية بسيطة، وليس نموذج ذكاء اصطناعي متقدماً أو غير محدود. لا يحتاج مفتاح API.", 12f).apply { setTextColor(cyan) })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun refreshApps(showMessage: Boolean) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val previous = selectedPackage ?: (if (::appSpinner.isInitialized) appSpinner.selectedItem as? AppEntry else null)?.packageName
        val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info -> try { AppEntry(info.loadLabel(packageManager).toString(), info.activityInfo.packageName, info.loadIcon(packageManager)) } catch (_: Exception) { null } }
            .distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
        appSpinner.adapter = AppIconAdapter(apps)
        val restore = apps.indexOfFirst { it.packageName == previous }
        if (restore >= 0) appSpinner.setSelection(restore)
        if (showMessage) toast("تم تحديث القائمة: ${apps.size} تطبيق")
        if (apps.isEmpty()) statusIfReady("لم تظهر تطبيقات قابلة للفتح. جرّب تحديث القائمة.")
    }

    private fun createPlan() {
        val typed = command.text.toString().trim()
        if (typed.isBlank()) return toast("اكتب الأمر أولاً")
        currentPrompt = LocalPlanner.extractPrompt(typed)
        val detected = detectApp(typed)
        val app = detected ?: (appSpinner.selectedItem as? AppEntry)
        if (app != null) {
            selectedPackage = app.packageName
            selectedLabel = app.label
            val index = (0 until appSpinner.count).firstOrNull { (appSpinner.getItemAtPosition(it) as? AppEntry)?.packageName == app.packageName }
            if (index != null) appSpinner.setSelection(index)
        }
        val target = app?.label ?: "التطبيق المحدد"
        currentPlan = LocalPlanner.plan(target, typed, currentPrompt)
        planBox.removeAllViews()
        planBox.addView(label("الوجهة: $target", 15f, true))
        planBox.addView(label("النص المقترح: $currentPrompt", 13f).apply { setTextColor(cyan) })
        currentPlan.forEachIndexed { i, step -> planBox.addView(label("${i + 1}. $step", 13f).apply { setTextColor(Color.WHITE) }) }
        status.text = "تم تحليل الأمر. راجع الخطوات ثم ابدأ التنفيذ."
        saveHistory("$target — $typed")
    }

    private fun detectApp(text: String): AppEntry? {
        val q = text.lowercase()
        val candidates = (0 until appSpinner.count).mapNotNull { appSpinner.getItemAtPosition(it) as? AppEntry }
        val aliases = listOf("chatgpt" to listOf("chatgpt", "شات جي بي تي", "شات جي بيتي"), "youtube" to listOf("youtube", "يوتيوب", "يوتيب"), "capcut" to listOf("capcut", "كاب كت"), "chrome" to listOf("chrome", "كروم"))
        val alias = aliases.firstOrNull { (_, words) -> words.any { q.contains(it) } }
        if (alias != null) candidates.firstOrNull { it.packageName.contains(alias.first) }?.let { return it }
        return candidates.firstOrNull { q.contains(it.label.lowercase()) }
    }

    private fun startWorkflow() {
        if (currentPlan.isEmpty()) { createPlan(); if (currentPlan.isEmpty()) return }
        val app = (appSpinner.selectedItem as? AppEntry) ?: return toast("اختر تطبيقاً أولاً")
        selectedPackage = app.packageName; selectedLabel = app.label
        if (!isServiceEnabled() || HindAccessibilityService.instance == null) {
            status.text = "فعّل صلاحية HIND أولاً، ثم ارجع واضغط بدء التنفيذ."
            openPermissionSettings()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("بدء تنفيذ الأمر")
            .setMessage("سيفتح HIND تطبيق ${app.label}، ثم يحاول كتابة النص التالي في أول خانة إدخال ظاهرة خلال فترة قصيرة. لن يضغط إرسال أو موافق.\n\n$currentPrompt")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("موافق، ابدأ") { _, _ ->
                val armed = HindAccessibilityService.instance?.armTextEntry(app.packageName, currentPrompt) == true
                if (!armed) {
                    status.text = "تعذر تجهيز خدمة الكتابة. افحص الصلاحية ثم حاول مجدداً."
                    return@setPositiveButton
                }
                val launch = packageManager.getLaunchIntentForPackage(app.packageName)
                if (launch == null) {
                    HindAccessibilityService.instance?.cancelPendingText()
                    status.text = "تعذر فتح ${app.label}."
                    return@setPositiveButton
                }
                status.text = "جارٍ فتح ${app.label}… جارٍ انتظار خانة الكتابة…"
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    startActivity(launch)
                    getSharedPreferences("hind_tasks", MODE_PRIVATE).edit()
                        .putString("last_result", "جارٍ الوصول إلى ${app.label}… جارٍ محاولة العثور على خانة كتابة…")
                        .apply()
                    toast("جارٍ الوصول إلى ${app.label}… افتح المحادثة أو خانة البحث وانتظر محاولة الكتابة.")
                } catch (e: Exception) {
                    HindAccessibilityService.instance?.cancelPendingText()
                    status.text = "تعذر فتح التطبيق: ${e.message ?: "خطأ غير معروف"}"
                }
            }
            .show()
    }

    private fun openPermissionSettings() {
        // Android SDKs do not consistently expose a public details-settings action
        // or its component extra. Open the standard Accessibility settings page.
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            toast("افتح إعدادات الهاتف ثم إمكانية الوصول وابحث عن HIND")
        }
    }

    private fun isServiceEnabled(): Boolean {
        val component = ComponentName(this, HindAccessibilityService::class.java)
        val expected = setOf(component.flattenToString(), component.flattenToShortString())
        val enabled = Secure.getString(contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.trim() in expected }
    }

    private fun updatePermissionStatus() {
        if (!::status.isInitialized) return
        val enabled = isServiceEnabled()
        val lastResult = getSharedPreferences("hind_tasks", MODE_PRIVATE).getString("last_result", null)
        val permissionText = if (enabled) "● الصلاحية مفعّلة — يمكنك استخدام الكتابة المساعدة." else "○ الصلاحية غير مفعّلة — اضغط فتح إعدادات الصلاحيات ثم اختر HIND وفعّله."
        status.text = if (lastResult != null) "$permissionText\nآخر نتيجة: $lastResult" else permissionText
        status.setTextColor(if (enabled) Color.rgb(70, 220, 160) else Color.rgb(255, 190, 90))
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) updatePermissionStatus() }
    private fun statusIfReady(message: String) { if (::status.isInitialized) status.text = message }
    private fun saveHistory(value: String) {
        val prefs = getSharedPreferences("hind_tasks", MODE_PRIVATE)
        val old = prefs.getString("history", "") ?: ""
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        prefs.edit().putString("history", ("[$stamp] $value" + "\n" + old).lines().take(12).joinToString("\n")).apply()
        renderHistory()
    }
    private fun renderHistory() {
        if (!::historyBox.isInitialized) return
        historyBox.removeAllViews()
        val items = (getSharedPreferences("hind_tasks", MODE_PRIVATE).getString("history", "") ?: "").lines().filter { it.isNotBlank() }
        if (items.isEmpty()) historyBox.addView(label("لا يوجد نشاط محفوظ.", 12f).apply { setTextColor(muted) })
        items.forEach { historyBox.addView(label("• $it", 12f)) }
    }
    private fun section(s: String) = label(s, 17f, true)
    private fun label(s: String, size: Float, bold: Boolean = false) = TextView(this).apply { text = s; textSize = size; setTextColor(Color.WHITE); setPadding(dp(3), dp(11), dp(3), dp(7)); if (bold) setTypeface(null, Typeface.BOLD) }
    private fun card(v: View) = LinearLayout(this).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); background = rounded(panel, 16); addView(v) }
    private fun button(s: String, primary: Boolean, action: () -> Unit) = Button(this).apply { text = s; isAllCaps = false; setTextColor(Color.WHITE); background = rounded(if (primary) purple else panel, 12); setPadding(dp(8), dp(8), dp(8), dp(8)); setOnClickListener { action() } }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private inner class AppIconAdapter(private val items: List<AppEntry>) : android.widget.BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View = makeRow(position, convertView)
        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup?): View = makeRow(position, convertView)
        private fun makeRow(position: Int, old: View?): View {
            val row = old as? LinearLayout ?: LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(8)) }
            row.removeAllViews()
            val icon = ImageView(this@MainActivity).apply { setImageDrawable(items[position].icon); scaleType = ImageView.ScaleType.FIT_CENTER }
            row.addView(icon, LinearLayout.LayoutParams(dp(34), dp(34)))
            row.addView(TextView(this@MainActivity).apply { text = items[position].label; textSize = 15f; setTextColor(Color.WHITE); setPadding(dp(12), 0, 0, 0) })
            return row
        }
    }
}

private object LocalPlanner {
    fun extractPrompt(raw: String): String {
        val markers = listOf("اكتب:", "اكتب ", "اكتبلي ", "اكتب لي ", "اكتب داخل", "اكتب في", "ابحث عن ", "ابحث في يوتيوب عن ", "اسأل شات جي بي تي ", "قل لشات جي بي تي ")
        val lower = raw.lowercase()
        val index = markers.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (index != null) {
            val marker = markers.firstOrNull { lower.startsWith(it, index) } ?: ""
            val tail = raw.substring(index + marker.length).trim().trim('"', '،', ':', ' ')
            if (tail.isNotBlank() && !tail.startsWith("داخل") && !tail.startsWith("في ")) return tail
        }
        val appWords = listOf("شات جي بي تي", "شات جي بيتي", "chatgpt", "يوتيوب", "youtube", "capcut", "كاب كت")
        var cleaned = raw
        appWords.forEach { cleaned = cleaned.replace(Regex(Regex.escape(it), RegexOption.IGNORE_CASE), "") }
        cleaned = cleaned.replace(Regex("(?i)^(افتح( لي)?|ادخل( إلى)?|روح( إلى)?|اذهب( إلى)?)\\s*"), "").trim(' ', '،', ':')
        return cleaned.ifBlank { raw }
    }
    fun plan(app: String, request: String, prompt: String): List<String> {
        val q = request.lowercase()
        val steps = mutableListOf("تحديد تطبيق $app وفتح واجهته.", "انتظار ظهور الشاشة الرئيسية أو المحادثة.")
        if (listOf("chatgpt", "شات جي بي تي").any { q.contains(it) }) steps += listOf("الوصول إلى خانة كتابة الرسالة إذا كانت ظاهرة.", "طلب تأكيدك قبل إدخال النص: $prompt", "ترك الإرسال والموافقة النهائية لك.")
        else if (listOf("youtube", "يوتيوب").any { q.contains(it) }) steps += listOf("فتح YouTube.", "محاولة إدخال عبارة البحث في خانة البحث بعد تأكيدك.", "تترك اختيار النتيجة وتشغيلها لك.")
        else steps += listOf("البحث عن خانة إدخال ظاهرة.", "إدخال النص بعد تأكيدك.", "تراجع النتيجة وتكمل الإجراء يدوياً.")
        return steps
    }
}
