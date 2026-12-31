package com.jafar.jarviscore7

import android.Manifest
import android.graphics.Color
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.util.Log

import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat


import org.json.JSONArray
import org.json.JSONObject

import java.net.URLEncoder
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var jarvisView: WebView
    private lateinit var rootLayout: FrameLayout

    private var speechRecognizer: SpeechRecognizer? = null

    private var pendingNativeStart = false
    private var pendingWebPermission: PermissionRequest? = null

    private var pendingContactSearch: String? = null
    private var pendingContactCall: String? = null

    private var recognitionActive = false

    companion object {
        private const val MICROPHONE_PERMISSION_CODE = 1001
        private const val CONTACTS_PERMISSION_CODE = 1002

        private const val TAG = "JARVIS_CORE"
    }

    // ACTIVITY INITIALIZATION

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )

        initializeJarvis()
    }

    // WEBVIEW INITIALIZATION

    private fun initializeJarvis() {

        rootLayout = FrameLayout(this)
        jarvisView = WebView(this)

        jarvisView.apply {

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true

                allowFileAccess = true
                allowContentAccess = false

                mediaPlaybackRequiresUserGesture = false
            }

            addJavascriptInterface(
                VoiceBridge(),
                "AndroidVoice"
            )

            webViewClient = WebViewClient()

            webChromeClient = object : WebChromeClient() {

                override fun onPermissionRequest(
                    request: PermissionRequest
                ) {
                    runOnUiThread {

                        val audioRequested =
                            request.resources.contains(
                                PermissionRequest.RESOURCE_AUDIO_CAPTURE
                            )

                        if (!audioRequested) {
                            request.deny()
                            return@runOnUiThread
                        }

                        if (
                            checkSelfPermission(
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            request.grant(
                                arrayOf(
                                    PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                )
                            )
                        } else {

                            pendingWebPermission = request

                            requestPermissions(
                                arrayOf(
                                    Manifest.permission.RECORD_AUDIO
                                ),
                                MICROPHONE_PERMISSION_CODE
                            )
                        }
                    }
                }
            }

            setBackgroundColor(
                Color.rgb(1, 5, 16)
            )
        }

        rootLayout.addView(
            jarvisView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(rootLayout)

        jarvisView.loadUrl(
            "file:///android_asset/index.html"
        )
    }

    // ANDROID JAVASCRIPT BRIDGE

    inner class VoiceBridge {

        @JavascriptInterface
        fun startListening() {
            runOnUiThread {

                if (
                    checkSelfPermission(
                        Manifest.permission.RECORD_AUDIO
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    pendingNativeStart = true

                    requestPermissions(
                        arrayOf(
                            Manifest.permission.RECORD_AUDIO
                        ),
                        MICROPHONE_PERMISSION_CODE
                    )
                } else {
                    startNativeRecognition()
                }
            }
        }

        @JavascriptInterface
        fun stopListening() {
            runOnUiThread {
                stopNativeRecognition()
            }
        }

        // APPLICATION NAME NORMALIZATION

        private fun normalizeAppName(value: String): String {
            return value
                .lowercase(Locale.ROOT)
                .filter {
                    Character.isLetterOrDigit(it)
                }
        }

        // APPLICATION LAUNCHER

        @JavascriptInterface
        fun openApp(appName: String) {
            runOnUiThread {

                val requestedName = appName.trim()

                if (requestedName.isEmpty()) {
                    notifyDeviceError(
                        "Please specify an application name."
                    )
                    return@runOnUiThread
                }

                try {

                    val launcherIntent = Intent(
                        Intent.ACTION_MAIN
                    ).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                    }

                    val activities =
                        packageManager.queryIntentActivities(
                            launcherIntent,
                            PackageManager.MATCH_DEFAULT_ONLY
                        )

                    val applications = activities
                        .mapNotNull { info ->

                            val activityInfo =
                                info.activityInfo
                                    ?: return@mapNotNull null

                            val label = info
                                .loadLabel(packageManager)
                                .toString()
                                .trim()

                            if (label.isBlank()) {
                                return@mapNotNull null
                            }

                            Triple(
                                label,
                                activityInfo.packageName,
                                activityInfo.name
                            )
                        }
                        .distinctBy { it.second }
                        .sortedBy {
                            it.first.lowercase(Locale.ROOT)
                        }

                    val requested =
                        normalizeAppName(requestedName)

                    val exactMatches = applications.filter {
                        normalizeAppName(it.first) == requested
                    }

                    val prefixMatches = applications.filter {
                        normalizeAppName(it.first)
                            .startsWith(requested)
                    }

                    val containsMatches = applications.filter {

                        val label = normalizeAppName(it.first)

                        requested.length >= 3 &&
                            label.contains(requested)
                    }

                    val matches = when {

                        exactMatches.isNotEmpty() ->
                            exactMatches

                        prefixMatches.isNotEmpty() ->
                            prefixMatches

                        else ->
                            containsMatches
                    }

                    if (matches.isEmpty()) {
                        notifyDeviceError(
                            "I couldn't find an installed application named $requestedName."
                        )
                        return@runOnUiThread
                    }

                    if (matches.size > 1) {

                        val choices = matches
                            .take(8)
                            .joinToString(", ") {
                                it.first
                            }

                        notifyDeviceError(
                            "Several applications match. Please specify one: $choices"
                        )
                        return@runOnUiThread
                    }

                    val selected = matches.first()

                    val launchIntent = Intent(
                        Intent.ACTION_MAIN
                    ).apply {

                        addCategory(Intent.CATEGORY_LAUNCHER)

                        setClassName(
                            selected.second,
                            selected.third
                        )

                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK
                        )
                    }

                    startActivity(launchIntent)

                    notifyDeviceResult(
                        "${selected.first} opened successfully."
                    )

                } catch (error: Exception) {

                    Log.e(
                        TAG,
                        "Application launch failed",
                        error
                    )

                    notifyDeviceError(
                        "Unable to open $requestedName."
                    )
                }
            }
        }
        // GET INSTALLED APPLICATIONS

        @JavascriptInterface
        fun getInstalledApps() {
            runOnUiThread {
                try {

                    val apps = packageManager.queryIntentActivities(
                        Intent(Intent.ACTION_MAIN).addCategory(
                            Intent.CATEGORY_LAUNCHER
                        ),
                        0
                    )

                    val result = JSONArray()

                    apps.distinctBy {
                        it.activityInfo.packageName
                    }
                        .sortedBy {
                            it.loadLabel(packageManager)
                                .toString()
                                .lowercase(Locale.ROOT)
                        }
                        .forEach { app ->

                            result.put(
                                JSONObject().apply {
                                    put(
                                        "name",
                                        app.loadLabel(packageManager).toString()
                                    )

                                    put(
                                        "packageName",
                                        app.activityInfo.packageName
                                    )
                                }
                            )
                        }

                    jarvisView.evaluateJavascript(
                        "window.onInstalledAppsResult && " +
                            "window.onInstalledAppsResult($result);",
                        null
                    )

                } catch (e: Exception) {
                    Log.e(TAG, "App discovery error", e)
                }
            }
        }

        // YOUTUBE SEARCH

        @JavascriptInterface
        fun searchYouTube(query: String) {
            runOnUiThread {
                try {

                    val url =
                        "https://www.youtube.com/results?search_query=" +
                            URLEncoder.encode(query, "UTF-8")

                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(url)
                        )
                    )

                } catch (e: Exception) {
                    notifyDeviceError(
                        "Unable to open YouTube."
                    )
                }
            }
        }

        // GOOGLE SEARCH

        @JavascriptInterface
        fun searchGoogle(query: String) {
            runOnUiThread {
                try {

                    val url =
                        "https://www.google.com/search?q=" +
                            URLEncoder.encode(query, "UTF-8")

                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(url)
                        )
                    )

                } catch (e: Exception) {
                    notifyDeviceError(
                        "Unable to open Google Search."
                    )
                }
            }
        }

        // OPEN WEBSITE

        @JavascriptInterface
        fun openWebsite(address: String) {
            runOnUiThread {
                try {

                    var url = address.trim()

                    if (
                        !url.startsWith("https://") &&
                        !url.startsWith("http://")
                    ) {
                        url = "https://$url"
                    }

                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(url)
                        )
                    )

                } catch (e: Exception) {
                    notifyDeviceError(
                        "Unable to open that website."
                    )
                }
            }
        }

        // ANDROID SETTINGS

        @JavascriptInterface
        fun openSettings(setting: String) {
            runOnUiThread {
                try {

                    val action = when (
                        setting.lowercase(Locale.ROOT)
                    ) {

                        "wifi", "wi-fi", "internet" ->
                            Settings.ACTION_WIFI_SETTINGS

                        "bluetooth" ->
                            Settings.ACTION_BLUETOOTH_SETTINGS

                        "sound", "audio" ->
                            Settings.ACTION_SOUND_SETTINGS

                        "display", "screen" ->
                            Settings.ACTION_DISPLAY_SETTINGS

                        "apps", "applications" ->
                            Settings.ACTION_APPLICATION_SETTINGS

                        "security" ->
                            Settings.ACTION_SECURITY_SETTINGS

                        "location" ->
                            Settings.ACTION_LOCATION_SOURCE_SETTINGS

                        else ->
                            Settings.ACTION_SETTINGS
                    }

                    startActivity(Intent(action))

                } catch (e: Exception) {
                    notifyDeviceError(
                        "Unable to open Android settings."
                    )
                }
            }
        }

        // CONTACT SEARCH

        @JavascriptInterface
        fun searchContacts(query: String) {
            runOnUiThread {

                if (
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.READ_CONTACTS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {

                    pendingContactSearch = query

                    requestPermissions(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS
                        ),
                        CONTACTS_PERMISSION_CODE
                    )

                } else {
                    performContactSearch(query)
                }
            }
        }

        // CONTACT CALL

        @JavascriptInterface
        fun callContact(query: String) {
            runOnUiThread {

                if (
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.READ_CONTACTS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {

                    pendingContactCall = query

                    requestPermissions(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS
                        ),
                        CONTACTS_PERMISSION_CODE
                    )

                } else {
                    performContactCall(query)
                }
            }
        }
    }

    // ==========================================
    // CONTACT SEARCH AND CALL
    // ==========================================

    private fun performContactSearch(query: String) {

        try {

            val contacts = findContacts(query)
            val result = JSONArray()

            contacts.forEach { contact ->

                result.put(
                    JSONObject().apply {
                        put("name", contact.first)
                        put("number", contact.second)
                    }
                )
            }

            if (::jarvisView.isInitialized) {

                jarvisView.evaluateJavascript(
                    "window.onDeviceContactsResult && " +
                        "window.onDeviceContactsResult($result);",
                    null
                )
            }

        } catch (e: Exception) {

            Log.e(
                TAG,
                "Contact search failed",
                e
            )

            notifyDeviceError(
                "Unable to search contacts."
            )
        }
    }

    private fun performContactCall(query: String) {

        try {

            val contacts = findContacts(query)

            if (contacts.isEmpty()) {

                notifyDeviceError(
                    "No matching contact was found."
                )

                return
            }

            if (contacts.size > 1) {

                val result = JSONArray()

                contacts.forEach { contact ->

                    result.put(
                        JSONObject().apply {
                            put("name", contact.first)
                            put("number", contact.second)
                        }
                    )
                }

                jarvisView.evaluateJavascript(
                    "window.onDeviceContactsResult && " +
                        "window.onDeviceContactsResult($result);",
                    null
                )

                return
            }

            val number = contacts.first().second

            // Opens the dialler.
            // The user confirms whether to place the call.

            startActivity(
                Intent(
                    Intent.ACTION_DIAL,
                    Uri.parse("tel:${Uri.encode(number)}")
                )
            )

        } catch (e: Exception) {

            Log.e(
                TAG,
                "Contact call request failed",
                e
            )

            notifyDeviceError(
                "Unable to open the phone dialler."
            )
        }
    }

    private fun findContacts(
        query: String
    ): List<Pair<String, String>> {

        val matches = mutableListOf<Pair<String, String>>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"

        val selectionArgs = arrayOf("%$query%")

        contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->

            val nameIndex = cursor.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )

            val numberIndex = cursor.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            while (cursor.moveToNext()) {

                if (nameIndex < 0 || numberIndex < 0) {
                    continue
                }

                val name = cursor.getString(nameIndex) ?: continue
                val number = cursor.getString(numberIndex) ?: continue

                val contact = name to number

                if (!matches.contains(contact)) {
                    matches.add(contact)
                }
            }
        }

        return matches
    }
    // ==========================================
    // DEVICE CALLBACKS
    // ==========================================

    private fun notifyDeviceResult(message: String) {

        runOnUiThread {

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            val safeMessage = JSONObject.quote(message)

            jarvisView.evaluateJavascript(
                "window.onDeviceResult && " +
                    "window.onDeviceResult($safeMessage);",
                null
            )
        }
    }

    private fun notifyDeviceError(message: String) {

        runOnUiThread {

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            val safeMessage = JSONObject.quote(message)

            jarvisView.evaluateJavascript(
                "window.onDeviceError && " +
                    "window.onDeviceError($safeMessage);",
                null
            )
        }
    }

    // ==========================================
    // NATIVE SPEECH RECOGNITION
    // ==========================================

    private fun startNativeRecognition() {

        if (recognitionActive) return

        if (
            checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            pendingNativeStart = true

            requestPermissions(
                arrayOf(
                    Manifest.permission.RECORD_AUDIO
                ),
                MICROPHONE_PERMISSION_CODE
            )

            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {

            notifySpeechError(
                "Speech recognition is unavailable on this device."
            )

            return
        }

        try {

            if (speechRecognizer == null) {

                speechRecognizer =
                    SpeechRecognizer.createSpeechRecognizer(this)

                speechRecognizer?.setRecognitionListener(

                    object : RecognitionListener {

                        override fun onReadyForSpeech(
                            params: Bundle?
                        ) {
                            notifySpeechStatus("Listening...")
                        }

                        override fun onBeginningOfSpeech() {
                            notifySpeechStatus(
                                "Hearing your voice..."
                            )
                        }

                        override fun onRmsChanged(rmsdB: Float) {}

                        override fun onBufferReceived(
                            buffer: ByteArray?
                        ) {}

                        override fun onEndOfSpeech() {
                            notifySpeechStatus(
                                "Processing speech..."
                            )
                        }

                        override fun onError(error: Int) {

                            // Ignore callbacks caused by an intentional stop/cancel.
                            if (!recognitionActive) return

                            recognitionActive = false

                            notifySpeechError(
                                when (error) {

                                    SpeechRecognizer.ERROR_AUDIO ->
                                        "Audio recording error."

                                    SpeechRecognizer.ERROR_CLIENT ->
                                        "Speech recognition was interrupted."

                                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                        "Microphone permission is required."

                                    SpeechRecognizer.ERROR_NETWORK ->
                                        "Speech recognition network error."

                                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                        "Speech recognition timed out."

                                    SpeechRecognizer.ERROR_NO_MATCH ->
                                        "I couldn't understand that. Please try again."

                                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                        "Speech recognizer is busy."

                                    SpeechRecognizer.ERROR_SERVER ->
                                        "Speech recognition server error."

                                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                        "I didn't hear anything."

                                    else ->
                                        "Speech recognition error: $error"
                                }
                            )
                        }

                        override fun onResults(results: Bundle?) {

                            recognitionActive = false

                            val matches =
                                results?.getStringArrayList(
                                    SpeechRecognizer.RESULTS_RECOGNITION
                                )

                            val spokenText =
                                matches?.firstOrNull()

                            if (!spokenText.isNullOrBlank()) {

                                val safeText =
                                    JSONObject.quote(spokenText)

                                runOnUiThread {

                                    if (!::jarvisView.isInitialized) {
                                        return@runOnUiThread
                                    }

                                    jarvisView.evaluateJavascript(
                                        "window.onNativeSpeechResult && " +
                                            "window.onNativeSpeechResult($safeText);",
                                        null
                                    )
                                }

                            } else {

                                notifySpeechError(
                                    "No speech was recognized."
                                )
                            }
                        }

                        override fun onPartialResults(
                            partialResults: Bundle?
                        ) {

                            val matches =
                                partialResults?.getStringArrayList(
                                    SpeechRecognizer.RESULTS_RECOGNITION
                                )

                            val partialText =
                                matches?.firstOrNull()

                            if (!partialText.isNullOrBlank()) {

                                val safeText =
                                    JSONObject.quote(partialText)

                                runOnUiThread {

                                    if (!::jarvisView.isInitialized) {
                                        return@runOnUiThread
                                    }

                                    jarvisView.evaluateJavascript(
                                        "window.onNativeSpeechPartial && " +
                                            "window.onNativeSpeechPartial($safeText);",
                                        null
                                    )
                                }
                            }
                        }

                        override fun onEvent(
                            eventType: Int,
                            params: Bundle?
                        ) {}
                    }
                )
            }

            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                // Prefer the device's installed offline speech model. This avoids
                // depending on a remote recognition service when one is available.
                putExtra(
                    RecognizerIntent.EXTRA_PREFER_OFFLINE,
                    true
                )

                // Use the phone's configured language instead of forcing en-US.
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    Locale.getDefault().toLanguageTag()
                )

                putExtra(
                    RecognizerIntent.EXTRA_CALLING_PACKAGE,
                    packageName
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    true
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    5
                )
            }

            // Set active before startListening so immediate callbacks are not lost.
            recognitionActive = true
            speechRecognizer?.startListening(intent)

        } catch (e: Exception) {

            recognitionActive = false

            Log.e(
                "JARVIS_VOICE",
                "Speech startup failed",
                e
            )

            notifySpeechError(
                "Unable to start speech recognition."
            )
        }
    }

    // STOP NATIVE SPEECH RECOGNITION

    private fun stopNativeRecognition() {

        // Mark inactive before cancel so Android's expected ERROR_CLIENT callback
        // is ignored by the listener above.
        recognitionActive = false

        try {

            speechRecognizer?.cancel()

            notifySpeechStatus(
                "Speech recognition stopped."
            )

        } catch (e: Exception) {

            Log.e(
                "JARVIS_VOICE",
                "Speech stop error",
                e
            )
        }
    }

    // SPEECH STATUS CALLBACK

    private fun notifySpeechStatus(message: String) {

        runOnUiThread {

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            val safeMessage = JSONObject.quote(message)

            jarvisView.evaluateJavascript(
                "window.onNativeSpeechStatus && " +
                    "window.onNativeSpeechStatus($safeMessage);",
                null
            )
        }
    }

    // SPEECH ERROR CALLBACK

    private fun notifySpeechError(message: String) {

        runOnUiThread {

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            val safeMessage = JSONObject.quote(message)

            jarvisView.evaluateJavascript(
                "window.onNativeSpeechError && " +
                    "window.onNativeSpeechError($safeMessage);",
                null
            )
        }
    }
    // ==========================================
    // ANDROID PERMISSION RESULTS
    // ==========================================

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        val granted =
            grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED

        when (requestCode) {

            // MICROPHONE PERMISSION

            MICROPHONE_PERMISSION_CODE -> {

                val webRequest = pendingWebPermission
                pendingWebPermission = null

                if (granted) {

                    webRequest?.grant(
                        arrayOf(
                            PermissionRequest.RESOURCE_AUDIO_CAPTURE
                        )
                    )

                    if (pendingNativeStart) {

                        pendingNativeStart = false

                        startNativeRecognition()
                    }

                } else {

                    webRequest?.deny()

                    if (pendingNativeStart) {

                        pendingNativeStart = false

                        notifySpeechError(
                            "Microphone permission was denied."
                        )
                    }
                }
            }

            // CONTACTS PERMISSION

            CONTACTS_PERMISSION_CODE -> {

                if (granted) {

                    pendingContactSearch?.let {
                        performContactSearch(it)
                    }

                    pendingContactCall?.let {
                        performContactCall(it)
                    }

                } else {

                    notifyDeviceError(
                        "Contacts permission was denied."
                    )
                }

                pendingContactSearch = null
                pendingContactCall = null
            }

        }
    }

    // ==========================================
    // ACTIVITY CLEANUP
    // ==========================================

    override fun onDestroy() {

        try {

            speechRecognizer?.cancel()
            speechRecognizer?.destroy()

            speechRecognizer = null



            if (::jarvisView.isInitialized) {

                jarvisView.stopLoading()

                jarvisView.removeJavascriptInterface(
                    "AndroidVoice"
                )

                jarvisView.destroy()
            }

        } catch (e: Exception) {

            Log.e(
                TAG,
                "Activity cleanup error",
                e
            )
        }

        super.onDestroy()
    }
}