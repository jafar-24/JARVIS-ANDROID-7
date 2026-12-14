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

    companion object {
        private const val MICROPHONE_PERMISSION_CODE = 1001
        private const val CONTACTS_PERMISSION_CODE = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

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
            }

            addJavascriptInterface(VoiceBridge(), "AndroidVoice")

            webViewClient = WebViewClient()

            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest) {
                    runOnUiThread {
                        val audioRequested =
                            request.resources.contains(
                                PermissionRequest.RESOURCE_AUDIO_CAPTURE
                            )

                        if (
                            audioRequested &&
                            checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            request.grant(
                                arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                            )
                        } else if (audioRequested) {
                            pendingWebPermission = request

                            requestPermissions(
                                arrayOf(Manifest.permission.RECORD_AUDIO),
                                MICROPHONE_PERMISSION_CODE
                            )
                        } else {
                            request.deny()
                        }
                    }
                }
            }

            setBackgroundColor(android.graphics.Color.rgb(1, 5, 16))
        }

        setContentView(jarvisView)

        jarvisView.loadUrl("file:///android_asset/index.html")
    }

    inner class VoiceBridge {

        @JavascriptInterface
        fun startListening() {
            runOnUiThread {
                if (
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    pendingNativeStart = true

                    requestPermissions(
                        arrayOf(Manifest.permission.RECORD_AUDIO),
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

        @JavascriptInterface
        fun openApp(appName: String) {
            runOnUiThread {
                val packageName = when (
                    appName.trim().lowercase(Locale.ROOT)
                ) {
                    "youtube" -> "com.google.android.youtube"
                    "tiktok" -> "com.zhiliaoapp.musically"
                    "whatsapp" -> "com.whatsapp"
                    "chrome" -> "com.android.chrome"
                    else -> null
                }

                if (packageName == null) {
                    notifyDeviceError("This application is not supported.")
                    return@runOnUiThread
                }

                try {
                    val launchIntent =
                        packageManager.getLaunchIntentForPackage(packageName)

                    if (launchIntent == null) {
                        notifyDeviceError("$appName is not installed.")
                        return@runOnUiThread
                    }

                    startActivity(launchIntent)
                    notifyDeviceResult("$appName opened successfully.")

                } catch (error: Exception) {
                    notifyDeviceError("Unable to open $appName.")
                }
            }
        }

        @JavascriptInterface
        fun searchYouTube(query: String) {
            runOnUiThread {
                val searchQuery = query.trim()

                if (searchQuery.isEmpty()) {
                    notifyDeviceError("Please provide a YouTube search.")
                    return@runOnUiThread
                }

                try {
                    val encoded =
                        URLEncoder.encode(searchQuery, "UTF-8")

                    val url =
                        "https://www.youtube.com/results?search_query=$encoded"

                    val youtubeIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(url)
                    ).apply {
                        setPackage("com.google.android.youtube")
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

        @JavascriptInterface
        fun searchGoogle(query: String) {
            runOnUiThread {
                val searchQuery = query.trim()

                if (searchQuery.isEmpty()) {
                    notifyDeviceError("Please provide a search query.")
                    return@runOnUiThread
                }

                try {
                    val encoded =
                        URLEncoder.encode(searchQuery, "UTF-8")

                    val url = "https://www.google.com/search?q=$encoded"

                    startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    )

                    notifyDeviceResult("Google search opened.")

                } catch (error: Exception) {
                    notifyDeviceError("Unable to open Google search.")
                }
            }
        }

        @JavascriptInterface
        fun openWebsite(address: String) {
            runOnUiThread {
                try {
                    val value = address.trim()

                    if (value.isEmpty()) {
                        notifyDeviceError("Website address is empty.")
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
                        (uri.scheme != "https" && uri.scheme != "http") ||
                        uri.host.isNullOrBlank()
                    ) {
                        notifyDeviceError("Invalid website address.")
                        return@runOnUiThread
                    }

                    startActivity(
                        Intent(Intent.ACTION_VIEW, uri)
                    )

                    notifyDeviceResult("Opening website.")

                } catch (error: Exception) {
                    notifyDeviceError("Unable to open website.")
                }
            }
        }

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

                    "mobile data", "mobile network", "data" ->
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
                    startActivity(Intent(action))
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
        @JavascriptInterface
        fun searchContacts(query: String) {
            runOnUiThread {
                val value = query.trim()

                if (value.isEmpty()) {
                    notifyDeviceError("Please provide a contact name.")
                    return@runOnUiThread
                }

                if (
                    checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    pendingContactCall = null
                    pendingContactSearch = value

                    requestPermissions(
                        arrayOf(Manifest.permission.READ_CONTACTS),
                        CONTACTS_PERMISSION_CODE
                    )

                    return@runOnUiThread
                }

                performContactSearch(value)
            }
        }

        @JavascriptInterface
        fun callContact(name: String) {
            runOnUiThread {
                val value = name.trim()

                if (value.isEmpty()) {
                    notifyDeviceError("Please provide a contact name.")
                    return@runOnUiThread
                }

                if (
                    checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    pendingContactSearch = null
                    pendingContactCall = value

                    requestPermissions(
                        arrayOf(Manifest.permission.READ_CONTACTS),
                        CONTACTS_PERMISSION_CODE
                    )

                    return@runOnUiThread
                }

                performContactCall(value)
            }
        }
    }

    private fun findContacts(query: String): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()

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

                while (cursor.moveToNext() && results.size < 30) {
                    if (nameIndex < 0 || numberIndex < 0) continue

                    val name = cursor.getString(nameIndex) ?: continue
                    val number = cursor.getString(numberIndex) ?: continue

                    results.add(Pair(name, number))
                }
            }

        } catch (error: Exception) {
            android.util.Log.e(
                "JARVIS_CONTACTS",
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
            notifyDeviceResult("No matching contacts were found.")
        } else {
            notifyDeviceResult(
                "${contacts.size} matching contact entries found."
            )
        }
    }

    private fun performContactCall(name: String) {
        val contacts = findContacts(name)

        if (contacts.isEmpty()) {
            notifyDeviceError("No matching contact was found.")
            return
        }

        val exactMatches = contacts.filter {
            it.first.equals(name, ignoreCase = true)
        }

        val selected = when {
            exactMatches.size == 1 -> exactMatches.first()

            exactMatches.size > 1 -> {
                notifyDeviceError(
                    "Multiple phone numbers match this contact. Search and select the correct number first."
                )
                return
            }

            contacts.size == 1 -> contacts.first()

            else -> {
                notifyDeviceError(
                    "Several contacts match. Search and select the correct contact first."
                )
                return
            }
        }

        try {
            val dialIntent = Intent(
                Intent.ACTION_DIAL,
                Uri.fromParts("tel", selected.second, null)
            )

            startActivity(dialIntent)

            notifyDeviceResult(
                "Dialler opened for ${selected.first}. Please confirm the call on your phone."
            )

        } catch (error: Exception) {
            notifyDeviceError("Unable to open the phone dialler.")
        }
    }

    private fun startNativeRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            notifyJavascriptError(
                "Speech recognition service is unavailable."
            )
            return
        }

        stopNativeRecognition()

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    notifyJavascriptStatus("LISTENING")
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    notifyJavascriptStatus("PROCESSING")
                }

                override fun onError(error: Int) {
                    notifyJavascriptError(
                        "Speech recognition error: $error"
                    )

                    stopNativeRecognition()
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val transcript = matches?.firstOrNull()

                    if (!transcript.isNullOrBlank()) {
                        notifyJavascriptResult(transcript)
                    }

                    stopNativeRecognition()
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
                true
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                1
            )
        }

        try {
            speechRecognizer?.startListening(intent)

        } catch (error: Exception) {
            notifyJavascriptError(
                error.message ?: "Unable to start recognition."
            )
        }
    }

    private fun stopNativeRecognition() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()

        } catch (error: Exception) {
            android.util.Log.e(
                "JARVIS_VOICE",
                "Recognition cleanup failed",
                error
            )
        }

        speechRecognizer = null
    }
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

    private fun notifyJavascriptContacts(contacts: JSONArray) {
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
            grantResults[0] == PackageManager.PERMISSION_GRANTED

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

    override fun onDestroy() {
        stopNativeRecognition()

        if (::jarvisView.isInitialized) {
            jarvisView.removeJavascriptInterface("AndroidVoice")
            jarvisView.destroy()
        }

        super.onDestroy()
    }
}