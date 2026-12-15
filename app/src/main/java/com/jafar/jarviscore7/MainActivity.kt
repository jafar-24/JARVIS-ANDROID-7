package com.jafar.jarviscore7

import android.Manifest
import android.app.Activity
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
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var jarvisView: WebView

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

    private fun initializeJarvis() {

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

                        if (
                            audioRequested &&
                            checkSelfPermission(
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {

                            request.grant(
                                arrayOf(
                                    PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                )
                            )

                        } else if (audioRequested) {

                            pendingWebPermission = request

                            requestPermissions(
                                arrayOf(
                                    Manifest.permission.RECORD_AUDIO
                                ),
                                MICROPHONE_PERMISSION_CODE
                            )

                        } else {

                            request.deny()
                        }
                    }
                }
            }

            setBackgroundColor(
                android.graphics.Color.rgb(1, 5, 16)
            )
        }

        setContentView(jarvisView)

        jarvisView.loadUrl(
            "file:///android_asset/index.html"
        )
    }

    // ==========================================
    // ANDROID JAVASCRIPT BRIDGE
    // ==========================================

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

        // ======================================
        // APPLICATION NAME NORMALIZATION
        // ======================================

        private fun normalizeAppName(value: String): String {

            return value
                .lowercase(Locale.ROOT)
                .filter { character ->
                    Character.isLetterOrDigit(character)
                }
        }

        // ======================================
        // APPLICATION LAUNCHER
        // ======================================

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
                        addCategory(
                            Intent.CATEGORY_LAUNCHER
                        )
                    }

                    val activities =
                        packageManager.queryIntentActivities(
                            launcherIntent,
                            PackageManager.MATCH_DEFAULT_ONLY
                        )

                    val applications = activities
                        .mapNotNull { info ->

                            val activityInfo =
                                info.activityInfo ?: return@mapNotNull null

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

                    if (requested.isEmpty()) {

                        notifyDeviceError(
                            "I couldn't understand that application name."
                        )

                        return@runOnUiThread
                    }

                    val exactMatches = applications.filter {
                        normalizeAppName(it.first) == requested
                    }

                    val prefixMatches = applications.filter {
                        val label = normalizeAppName(it.first)

                        label.startsWith(requested)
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

                        addCategory(
                            Intent.CATEGORY_LAUNCHER
                        )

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

        // ======================================
        // INSTALLED APPLICATION DISCOVERY
        // ======================================

        @JavascriptInterface
        fun getInstalledApps() {

            runOnUiThread {

                try {

                    val launcherIntent = Intent(
                        Intent.ACTION_MAIN
                    ).apply {
                        addCategory(
                            Intent.CATEGORY_LAUNCHER
                        )
                    }

                    val activities =
                        packageManager.queryIntentActivities(
                            launcherIntent,
                            PackageManager.MATCH_DEFAULT_ONLY
                        )

                    val apps = JSONArray()

                    activities
                        .distinctBy {
                            it.activityInfo.packageName
                        }
                        .sortedBy {
                            it.loadLabel(packageManager)
                                .toString()
                                .lowercase(Locale.ROOT)
                        }
                        .forEach { info ->

                            val item = JSONObject()

                            item.put(
                                "name",
                                info.loadLabel(packageManager).toString()
                            )

                            item.put(
                                "package",
                                info.activityInfo.packageName
                            )

                            apps.put(item)
                        }

                    notifyJavascriptApps(apps)

                } catch (error: Exception) {

                    Log.e(
                        TAG,
                        "Application discovery failed",
                        error
                    )

                    notifyDeviceError(
                        "Unable to retrieve installed applications."
                    )
                }
            }
        }

        // ======================================
        // YOUTUBE SEARCH
        // ======================================

        @JavascriptInterface
        fun searchYouTube(query: String) {

            runOnUiThread {

                val searchQuery = query.trim()

                if (searchQuery.isEmpty()) {

                    notifyDeviceError(
                        "Please provide a YouTube search."
                    )

                    return@runOnUiThread
                }

                try {

                    val encoded = URLEncoder.encode(
                        searchQuery,
                        "UTF-8"
                    )

                    val url =
                        "https://www.youtube.com/results?search_query=$encoded"

                    val youtubeIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(url)
                    ).apply {
                        setPackage(
                            "com.google.android.youtube"
                        )
                    }

                    try {

                        startActivity(youtubeIntent)

                    } catch (error: Exception) {

                        startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(url)
                            )
                        )
                    }

                    notifyDeviceResult(
                        "Searching YouTube for $searchQuery."
                    )

                } catch (error: Exception) {

                    notifyDeviceError(
                        "YouTube search could not be opened."
                    )
                }
            }
        }

        // ======================================
        // GOOGLE SEARCH
        // ======================================

        @JavascriptInterface
        fun searchGoogle(query: String) {

            runOnUiThread {

                val searchQuery = query.trim()

                if (searchQuery.isEmpty()) {

                    notifyDeviceError(
                        "Please provide a search query."
                    )

                    return@runOnUiThread
                }

                try {

                    val encoded = URLEncoder.encode(
                        searchQuery,
                        "UTF-8"
                    )

                    val url =
                        "https://www.google.com/search?q=$encoded"

                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(url)
                        )
                    )

                    notifyDeviceResult(
                        "Google search opened."
                    )

                } catch (error: Exception) {

                    notifyDeviceError(
                        "Unable to open Google search."
                    )
                }
            }
        }
        // ======================================
        // OPEN WEBSITE
        // ======================================

        @JavascriptInterface
        fun openWebsite(address: String) {

            runOnUiThread {

                try {

                    val value = address.trim()

                    if (value.isEmpty()) {

                        notifyDeviceError(
                            "Website address is empty."
                        )

                        return@runOnUiThread
                    }

                    val safeAddress =
                        if (
                            value.startsWith("https://") ||
                            value.startsWith("http://")
                        ) {
                            value
                        } else {
                            "https://$value"
                        }

                    val uri = Uri.parse(safeAddress)

                    if (
                        (uri.scheme != "https" &&
                         uri.scheme != "http") ||
                        uri.host.isNullOrBlank()
                    ) {

                        notifyDeviceError(
                            "Invalid website address."
                        )

                        return@runOnUiThread
                    }

                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            uri
                        )
                    )

                    notifyDeviceResult(
                        "Opening website."
                    )

                } catch (error: Exception) {

                    notifyDeviceError(
                        "Unable to open website."
                    )
                }
            }
        }

        // ======================================
        // PHONE SETTINGS
        // ======================================

        @JavascriptInterface
        fun openSettings(settingName: String) {

            runOnUiThread {

                val action = when (
                    settingName.trim().lowercase(Locale.ROOT)
                ) {

                    "bluetooth" ->
                        Settings.ACTION_BLUETOOTH_SETTINGS

                    "wifi", "wi-fi" ->
                        Settings.ACTION_WIFI_SETTINGS

                    "mobile data",
                    "mobile network",
                    "data" ->
                        Settings.ACTION_WIRELESS_SETTINGS

                    "general" ->
                        Settings.ACTION_SETTINGS

                    "sound" ->
                        Settings.ACTION_SOUND_SETTINGS

                    "display" ->
                        Settings.ACTION_DISPLAY_SETTINGS

                    else -> null
                }

                if (action == null) {

                    notifyDeviceError(
                        "That settings category is not supported."
                    )

                    return@runOnUiThread
                }

                try {

                    startActivity(
                        Intent(action)
                    )

                    notifyDeviceResult(
                        "Opening $settingName settings."
                    )

                } catch (error: Exception) {

                    notifyDeviceError(
                        "Unable to open $settingName settings."
                    )
                }
            }
        }

        // ======================================
        // CONTACT SEARCH
        // ======================================

        @JavascriptInterface
        fun searchContacts(query: String) {

            runOnUiThread {

                val value = query.trim()

                if (value.isEmpty()) {

                    notifyDeviceError(
                        "Please provide a contact name."
                    )

                    return@runOnUiThread
                }

                if (
                    checkSelfPermission(
                        Manifest.permission.READ_CONTACTS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {

                    pendingContactCall = null
                    pendingContactSearch = value

                    requestPermissions(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS
                        ),
                        CONTACTS_PERMISSION_CODE
                    )

                    return@runOnUiThread
                }

                performContactSearch(value)
            }
        }

        // ======================================
        // CALL CONTACT
        // ======================================

        @JavascriptInterface
        fun callContact(name: String) {

            runOnUiThread {

                val value = name.trim()

                if (value.isEmpty()) {

                    notifyDeviceError(
                        "Please provide a contact name."
                    )

                    return@runOnUiThread
                }

                if (
                    checkSelfPermission(
                        Manifest.permission.READ_CONTACTS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {

                    pendingContactSearch = null
                    pendingContactCall = value

                    requestPermissions(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS
                        ),
                        CONTACTS_PERMISSION_CODE
                    )

                    return@runOnUiThread
                }

                performContactCall(value)
            }
        }
    }

    // ==========================================
    // CONTACT DATABASE
    // ==========================================

    private fun findContacts(
        query: String
    ): List<Pair<String, String>> {

        val results =
            mutableListOf<Pair<String, String>>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"

        val selectionArgs = arrayOf(
            "%${query.replace("%", "").replace("_", "")}%"
        )

        val sortOrder =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        try {

            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->

                val nameIndex = cursor.getColumnIndex(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                )

                val numberIndex = cursor.getColumnIndex(
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )

                while (
                    cursor.moveToNext() &&
                    results.size < 30
                ) {

                    if (
                        nameIndex < 0 ||
                        numberIndex < 0
                    ) {
                        continue
                    }

                    val name =
                        cursor.getString(nameIndex) ?: continue

                    val number =
                        cursor.getString(numberIndex) ?: continue

                    results.add(
                        Pair(name, number)
                    )
                }
            }

        } catch (error: Exception) {

            Log.e(
                TAG,
                "Contact search failed",
                error
            )
        }

        return results
    }

    private fun performContactSearch(query: String) {

        val contacts = findContacts(query)

        val array = JSONArray()

        contacts.forEach { contact ->

            val item = JSONObject()

            item.put("name", contact.first)
            item.put("number", contact.second)

            array.put(item)
        }

        notifyJavascriptContacts(array)

        if (contacts.isEmpty()) {

            notifyDeviceResult(
                "No matching contacts were found."
            )

        } else {

            notifyDeviceResult(
                "${contacts.size} matching contact entries found."
            )
        }
    }

    private fun performContactCall(name: String) {

        val contacts = findContacts(name)

        if (contacts.isEmpty()) {

            notifyDeviceError(
                "No matching contact was found."
            )

            return
        }

        val exactMatches = contacts.filter {
            it.first.equals(
                name,
                ignoreCase = true
            )
        }

        val selected = when {

            exactMatches.size == 1 ->
                exactMatches.first()

            exactMatches.size > 1 -> {

                notifyDeviceError(
                    "Multiple phone numbers match this contact. Please select the correct number."
                )

                return
            }

            contacts.size == 1 ->
                contacts.first()

            else -> {

                notifyDeviceError(
                    "Several contacts match. Please select the correct contact."
                )

                return
            }
        }

        try {

            val dialIntent = Intent(
                Intent.ACTION_DIAL,
                Uri.fromParts(
                    "tel",
                    selected.second,
                    null
                )
            )

            startActivity(dialIntent)

            notifyDeviceResult(
                "Dialler opened for ${selected.first}. Please confirm the call on your phone."
            )

        } catch (error: Exception) {

            notifyDeviceError(
                "Unable to open the phone dialler."
            )
        }
    }

    // ==========================================
    // NATIVE SPEECH RECOGNITION
    // ==========================================

    private fun startNativeRecognition() {

        if (
            !SpeechRecognizer.isRecognitionAvailable(this)
        ) {

            notifyJavascriptError(
                "Speech recognition service is unavailable."
            )

            return
        }

        stopNativeRecognition()

        try {

            speechRecognizer =
                SpeechRecognizer.createSpeechRecognizer(this)

            speechRecognizer?.setRecognitionListener(

                object : RecognitionListener {

                    override fun onReadyForSpeech(
                        params: Bundle?
                    ) {

                        recognitionActive = true

                        notifyJavascriptStatus(
                            "LISTENING"
                        )
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(
                        rmsdB: Float
                    ) {}

                    override fun onBufferReceived(
                        buffer: ByteArray?
                    ) {}

                    override fun onEndOfSpeech() {

                        notifyJavascriptStatus(
                            "PROCESSING"
                        )
                    }

                    override fun onError(error: Int) {

                        stopNativeRecognition()

                        val message = when (error) {

                            SpeechRecognizer.ERROR_AUDIO ->
                                "Audio recording error."

                            SpeechRecognizer.ERROR_CLIENT ->
                                "Speech recognition client error."

                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Microphone permission is required."

                            SpeechRecognizer.ERROR_NETWORK ->
                                "Network error during speech recognition."

                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Speech recognition network timeout."

                            SpeechRecognizer.ERROR_NO_MATCH ->
                                "I couldn't understand that. Please try again."

                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                "Speech recognition is busy. Please try again."

                            SpeechRecognizer.ERROR_SERVER ->
                                "Speech recognition server error."

                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "I didn't hear anything."

                            else ->
                                "Speech recognition failed. Error: $error"
                        }

                        notifyJavascriptError(message)
                    }

                    override fun onResults(
                        results: Bundle?
                    ) {

                        val matches =
                            results?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )

                        val transcript =
                            matches?.firstOrNull()?.trim()

                        stopNativeRecognition()

                        if (!transcript.isNullOrBlank()) {

                            notifyJavascriptResult(
                                transcript
                            )

                        } else {

                            notifyJavascriptError(
                                "No speech was recognised."
                            )
                        }
                    }

                    override fun onPartialResults(
                        partialResults: Bundle?
                    ) {}

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {}
                }
            )

            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    "en-NG"
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    "en-NG"
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    1
                )

                putExtra(
                    RecognizerIntent.EXTRA_CALLING_PACKAGE,
                    packageName
                )
            }

            speechRecognizer?.startListening(intent)

        } catch (error: Exception) {

            Log.e(
                TAG,
                "Speech recognition could not start",
                error
            )

            stopNativeRecognition()

            notifyJavascriptError(
                error.message
                    ?: "Unable to start speech recognition."
            )
        }
    }

    private fun stopNativeRecognition() {

        recognitionActive = false

        try {

            speechRecognizer?.cancel()

        } catch (error: Exception) {

            Log.e(
                TAG,
                "Speech cancellation failed",
                error
            )
        }

        try {

            speechRecognizer?.destroy()

        } catch (error: Exception) {

            Log.e(
                TAG,
                "Speech cleanup failed",
                error
            )
        }

        speechRecognizer = null
    }
    // ==========================================
    // JAVASCRIPT CALLBACKS
    // ==========================================

    private fun notifyJavascriptResult(text: String) {

        val safe = JSONObject.quote(text)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onNativeSpeechResult($safe);",
                    null
                )
            }
        }
    }

    private fun notifyJavascriptError(message: String) {

        val safe = JSONObject.quote(message)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onNativeSpeechError($safe);",
                    null
                )
            }
        }
    }

    private fun notifyJavascriptStatus(status: String) {

        val safe = JSONObject.quote(status)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onNativeSpeechStatus($safe);",
                    null
                )
            }
        }
    }

    private fun notifyDeviceResult(message: String) {

        val safe = JSONObject.quote(message)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onDeviceResult($safe);",
                    null
                )
            }
        }
    }

    private fun notifyDeviceError(message: String) {

        val safe = JSONObject.quote(message)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onDeviceError($safe);",
                    null
                )
            }
        }
    }

    // ==========================================
    // INSTALLED APPLICATION CALLBACK
    // ==========================================

    private fun notifyJavascriptApps(apps: JSONArray) {

        val safe = apps.toString()

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onInstalledAppsResult($safe);",
                    null
                )
            }
        }
    }

    // ==========================================
    // CONTACT CALLBACK
    // ==========================================

    private fun notifyJavascriptContacts(
        contacts: JSONArray
    ) {

        val safe = contacts.toString()

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onDeviceContactsResult($safe);",
                    null
                )
            }
        }
    }

    // ==========================================
    // ANDROID PERMISSION RESULTS
    // ==========================================

    @Deprecated("Deprecated in Android API")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        val granted =
            grantResults.isNotEmpty() &&
            grantResults[0] ==
            PackageManager.PERMISSION_GRANTED

        when (requestCode) {

            MICROPHONE_PERMISSION_CODE -> {

                if (granted) {

                    pendingWebPermission?.let { request ->

                        request.grant(
                            arrayOf(
                                PermissionRequest.RESOURCE_AUDIO_CAPTURE
                            )
                        )

                        pendingWebPermission = null
                    }

                    if (pendingNativeStart) {

                        pendingNativeStart = false

                        startNativeRecognition()
                    }

                } else {

                    pendingNativeStart = false

                    pendingWebPermission?.deny()

                    pendingWebPermission = null

                    notifyJavascriptError(
                        "Android microphone permission was not granted."
                    )
                }
            }

            CONTACTS_PERMISSION_CODE -> {

                if (granted) {

                    pendingContactSearch?.let { query ->

                        pendingContactSearch = null

                        performContactSearch(query)
                    }

                    pendingContactCall?.let { name ->

                        pendingContactCall = null

                        performContactCall(name)
                    }

                } else {

                    pendingContactSearch = null
                    pendingContactCall = null

                    notifyDeviceError(
                        "Contact permission was not granted."
                    )
                }
            }
        }
    }

    // ==========================================
    // ACTIVITY CLEANUP
    // ==========================================

    override fun onDestroy() {

        pendingWebPermission?.deny()
        pendingWebPermission = null

        stopNativeRecognition()

        if (::jarvisView.isInitialized) {

            jarvisView.removeJavascriptInterface(
                "AndroidVoice"
            )

            jarvisView.stopLoading()
            jarvisView.destroy()
        }

        super.onDestroy()
    }
}