package com.peerless.shop

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.webkit.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var prefs: SharedPreferences
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    // ওয়েবসাইটের লিংক
    private val TARGET_URL = "https://index-81u.pages.dev"

    // Preferences keys
    private val PREF_NAME = "peerless_shop_prefs"
    private val KEY_NIGHT_MODE = "night_mode"
    private val KEY_LOCK_ENABLED = "lock_enabled"
    private val KEY_APP_PASSWORD = "app_password"

    // লক ট্র্যাকিং ভেরিয়েবল
    private var isUnlocked = false
    private var isLockDialogShowing = false
    private var isPageLoaded = false

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (filePathCallback == null) return@registerForActivityResult
            var results: Array<Uri>? = null
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val dataString = result.data?.dataString
                val clipData = result.data?.clipData
                if (clipData != null) {
                    results = Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
                } else if (dataString != null) {
                    results = arrayOf(Uri.parse(dataString))
                }
            }
            filePathCallback?.onReceiveValue(results)
            filePathCallback = null
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        // নাইট মোড সেটিংস অনুযায়ী থিম সেট করা
        if (prefs.getBoolean(KEY_NIGHT_MODE, false)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }

        super.onCreate(savedInstanceState)

        // রুট লেআউট (WebView + সেটিংস বাটন একসাথে দেখানোর জন্য)
        val rootLayout = FrameLayout(this)

        webView = WebView(this)
        val webSettings = webView.settings
        webSettings.javaScriptEnabled = true
        webSettings.domStorageEnabled = true
        webSettings.allowFileAccess = true
        webSettings.allowContentAccess = true
        webSettings.loadWithOverviewMode = true
        webSettings.useWideViewPort = true
        webSettings.cacheMode = WebSettings.LOAD_DEFAULT

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("https://wa.me") ||
                    url.startsWith("whatsapp:") ||
                    url.startsWith("https://t.me") ||
                    url.startsWith("tg:") ||
                    url.startsWith("tel:") ||
                    url.startsWith("mailto:")
                ) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                applyWebViewNightMode()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (e: Exception) {
                    this@MainActivity.filePathCallback = null
                    false
                }
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("নিশ্চিত করুন")
                    .setMessage(message)
                    .setPositiveButton("হ্যাঁ") { _, _ -> result?.confirm() }
                    .setNegativeButton("না") { _, _ -> result?.cancel() }
                    .setOnCancelListener { result?.cancel() }
                    .show()
                return true
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage(message)
                    .setPositiveButton("ঠিক আছে") { _, _ -> result?.confirm() }
                    .setOnCancelListener { result?.confirm() }
                    .show()
                return true
            }
        }

        rootLayout.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // ভাসমান সেটিংস বাটন (⚙️) তৈরি
        val settingsButton = Button(this).apply {
            text = "⚙️"
            textSize = 20f
            setPadding(0, 0, 0, 0)
            val shape = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#DD1E1E1E"))
            }
            background = shape
            elevation = 10f
            setOnClickListener {
                showSettingsDialog()
            }
        }

        val btnSize = (50 * resources.displayMetrics.density).toInt()
        val btnMargin = (16 * resources.displayMetrics.density).toInt()
        val btnParams = FrameLayout.LayoutParams(btnSize, btnSize).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(btnMargin, btnMargin, btnMargin, btnMargin + (56 * resources.displayMetrics.density).toInt())
        }
        rootLayout.addView(settingsButton, btnParams)

        setContentView(rootLayout)
    }

    override fun onResume() {
        super.onResume()
        val isLockEnabled = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        val savedPassword = prefs.getString(KEY_APP_PASSWORD, "") ?: ""

        if (isLockEnabled && savedPassword.isNotEmpty() && !isUnlocked && !isLockDialogShowing) {
            webView.visibility = View.INVISIBLE
            showLockScreen(savedPassword)
        } else {
            webView.visibility = View.VISIBLE
            if (!isPageLoaded) {
                webView.loadUrl(TARGET_URL)
                isPageLoaded = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // অ্যাপ থেকে বের হয়ে গেলে বা স্ক্রিন অফ হলে আবার লক হয়ে যাবে
        isUnlocked = false
    }

    // পেজ লোড হলে নাইট মোড ফিল্টার অ্যাপ্লাই করা
    private fun applyWebViewNightMode() {
        val isNight = prefs.getBoolean(KEY_NIGHT_MODE, false)
        val js = if (isNight) {
            """
            (function() {
                document.documentElement.style.filter = 'invert(1) hue-rotate(180deg)';
                var imgs = document.querySelectorAll('img');
                imgs.forEach(function(img) { img.style.filter = 'invert(1) hue-rotate(180deg)'; });
            })();
            """.trimIndent()
        } else {
            """
            (function() {
                document.documentElement.style.filter = 'none';
                var imgs = document.querySelectorAll('img');
                imgs.forEach(function(img) { img.style.filter = 'none'; });
            })();
            """.trimIndent()
        }
        webView.evaluateJavascript(js, null)
    }

    // অ্যাপ ওপেন করার সময় নিজস্ব পাসওয়ার্ড লক স্ক্রিন
    private fun showLockScreen(savedPassword: String) {
        isLockDialogShowing = true
        val input = EditText(this).apply {
            hint = "পাসওয়ার্ড লিখুন"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(40, 30, 40, 30)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("🔒 Peerless Shop লকড")
            .setMessage("অ্যাপে প্রবেশ করতে আপনার পাসওয়ার্ড দিন:")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("আনলক", null)
            .setNegativeButton("বের হয়ে যান") { _, _ ->
                isLockDialogShowing = false
                finish()
            }
            .create()

        dialog.setOnShowListener {
            val unlockBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            unlockBtn.setOnClickListener {
                if (input.text.toString() == savedPassword) {
                    isUnlocked = true
                    isLockDialogShowing = false
                    dialog.dismiss()
                    webView.visibility = View.VISIBLE
                    if (!isPageLoaded) {
                        webView.loadUrl(TARGET_URL)
                        isPageLoaded = true
                    }
                } else {
                    input.error = "ভুল পাসওয়ার্ড!"
                }
            }
        }
        dialog.show()
    }

    // সেটিংস মেনু ডায়ালগ
    private fun showSettingsDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 20)
        }

        // ১. নাইট মোড সুইচ
        val nightSwitch = Switch(this).apply {
            text = "🌙 নাইট মোড (Night Mode)"
            textSize = 16f
            isChecked = prefs.getBoolean(KEY_NIGHT_MODE, false)
            setPadding(0, 15, 0, 25)
        }

        // ২. পাসওয়ার্ড প্রোটেকশন সুইচ
        val lockSwitch = Switch(this).apply {
            text = "🔒 পাসওয়ার্ড প্রোটেকশন"
            textSize = 16f
            isChecked = prefs.getBoolean(KEY_LOCK_ENABLED, false)
            setPadding(0, 15, 0, 15)
        }

        // ৩. পাসওয়ার্ড পরিবর্তন বা সেট করার বাটন
        val changePassBtn = Button(this).apply {
            text = "পাসওয়ার্ড সেট / পরিবর্তন করুন"
            setOnClickListener {
                showSetPasswordDialog()
            }
        }

        nightSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_NIGHT_MODE, isChecked).apply()
            applyWebViewNightMode()
        }

        lockSwitch.setOnCheckedChangeListener { _, isChecked ->
            val currentPass = prefs.getString(KEY_APP_PASSWORD, "") ?: ""
            if (isChecked && currentPass.isEmpty()) {
                Toast.makeText(this, "প্রথমে একটি পাসওয়ার্ড সেট করুন", Toast.LENGTH_SHORT).show()
                lockSwitch.isChecked = false
                showSetPasswordDialog(enableAfterSave = true)
            } else {
                prefs.edit().putBoolean(KEY_LOCK_ENABLED, isChecked).apply()
                val msg = if (isChecked) "পাসওয়ার্ড লক চালু হয়েছে" else "পাসওয়ার্ড লক বন্ধ করা হয়েছে"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(nightSwitch)
        layout.addView(lockSwitch)
        layout.addView(changePassBtn)

        AlertDialog.Builder(this)
            .setTitle("⚙️ সেটিংস")
            .setView(layout)
            .setPositiveButton("বন্ধ করুন", null)
            .show()
    }

    // নতুন পাসওয়ার্ড সেট বা আপডেট করার ডায়ালগ
    private fun showSetPasswordDialog(enableAfterSave: Boolean = false) {
        val input = EditText(this).apply {
            hint = "নতুন পাসওয়ার্ড লিখুন"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(40, 30, 40, 30)
        }

        AlertDialog.Builder(this)
            .setTitle("নতুন পাসওয়ার্ড সেট করুন")
            .setView(input)
            .setPositiveButton("সেভ করুন") { _, _ ->
                val newPass = input.text.toString().trim()
                if (newPass.isNotEmpty()) {
                    val editor = prefs.edit().putString(KEY_APP_PASSWORD, newPass)
                    if (enableAfterSave) {
                        editor.putBoolean(KEY_LOCK_ENABLED, true)
                    }
                    editor.apply()
                    Toast.makeText(this, "পাসওয়ার্ড সেভ হয়েছে!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "পাসওয়ার্ড ফাঁকা রাখা যাবে না", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
