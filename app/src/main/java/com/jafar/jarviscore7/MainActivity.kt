package com.jafar.jarviscore7

import android.Manifest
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
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.util.Log
import android.graphics.Color

import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

import org.json.JSONArray
import org.json.JSONObject

import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {

    private lateinit var jarvisView: WebView
    private lateinit var rootLayout: FrameLayout

    private var speechRecognizer: SpeechRecognizer? = null

    private var pendingNativeStart = false
    private var pendingWebPermission: PermissionRequest? = null

    private var pendingContactSearch: String? = null
    private var pendingContactCall: String? = null

    private var recognitionActive = false

    // CAMERA VISION STATE

    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraPreview: PreviewView? = null
    private var cameraOverlay: FrameLayout? = null
    private var cameraStatus: TextView? = null

    private var pendingVisionMode: String? = null
    private var visionActive = false
    private var currentVisionMode = "qr"

    private var lastVisionPayload = ""
    private var lastVisionCallbackAt = 0L

    private var cameraAnalysis: ImageAnalysis? = null

    private val cameraExecutor: ExecutorService =
        Executors.newSingleThreadExecutor()

    private val processingFrame = AtomicBoolean(false)

    private val barcodeScanner =
        BarcodeScanning.getClient()

    private val textRecognizer =
        TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS
        )

    private val objectDetector =
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(
                    ObjectDetectorOptions.STREAM_MODE
                )
                .enableClassification()
                .build()
        )

    private val faceDetector =
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(
                    FaceDetectorOptions.PERFORMANCE_MODE_FAST
                )
                .build()
        )

    companion object {
        private const val MICROPHONE_PERMISSION_CODE = 1001
        private const val CONTACTS_PERMISSION_CODE = 1002
        private const val CAMERA_PERMISSION_CODE = 1003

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

        // CAMERA COMMANDS

        @JavascriptInterface
        fun startVision(mode: String) {
            runOnUiThread {

                val selectedMode =
                    mode.trim().lowercase(Locale.ROOT)

                if (
                    selectedMode !in listOf(
                        "qr",
                        "text",
                        "objects",
                        "faces"
                    )
                ) {
                    notifyVisionError(
                        "Unsupported vision mode."
                    )
                    return@runOnUiThread
                }

                pendingVisionMode = selectedMode

                if (
                    checkSelfPermission(
                        Manifest.permission.CAMERA
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    requestPermissions(
                        arrayOf(
                            Manifest.permission.CAMERA
                        ),
                        CAMERA_PERMISSION_CODE
                    )
                } else {
                    startCameraVision(selectedMode)
                }
            }
        }

        @JavascriptInterface
        fun stopVision() {
            runOnUiThread {
                stopCameraVision()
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
    // CAMERA VISION
    // ==========================================

    private fun startCameraVision(mode: String) {

        if (isFinishing || isDestroyed) return

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            pendingVisionMode = mode

            requestPermissions(
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_CODE
            )

            return
        }

        currentVisionMode = mode
        visionActive = true

        lastVisionPayload = ""

        showCameraOverlay()

        notifyVisionStatus("Starting camera...")

        val cameraProviderFuture =
            ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({

            try {

                if (
                    !visionActive ||
                    isFinishing ||
                    isDestroyed
                ) {
                    return@addListener
                }

                val provider = cameraProviderFuture.get()

                cameraProvider = provider

                val previewView = cameraPreview
                    ?: throw IllegalStateException(
                        "Camera preview is unavailable."
                    )

                val preview = Preview.Builder().build()

                preview.setSurfaceProvider(
                    previewView.surfaceProvider
                )

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(
                        ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                    )
                    .build()

                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    analyzeVisionFrame(imageProxy)
                }

                provider.unbindAll()

                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )

                cameraAnalysis = analysis

                notifyVisionStatus(
                    "Camera active: $currentVisionMode"
                )

            } catch (e: Exception) {

                Log.e(
                    "JARVIS_VISION",
                    "Camera startup failed",
                    e
                )

                notifyVisionError(
                    "Camera could not start."
                )

                stopCameraVision()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    // CAMERA OVERLAY

    private fun showCameraOverlay() {

        if (!::rootLayout.isInitialized) return

        cameraOverlay?.let {
            rootLayout.removeView(it)
        }

        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        val preview = PreviewView(this).apply {

            implementationMode =
                PreviewView.ImplementationMode.COMPATIBLE

            scaleType =
                PreviewView.ScaleType.FILL_CENTER
        }

        cameraPreview = preview

        val status = TextView(this).apply {

            text = "JARVIS VISION — $currentVisionMode"

            textSize = 14f

            setTextColor(Color.CYAN)

            setBackgroundColor(
                Color.argb(190, 0, 15, 30)
            )

            setPadding(24, 18, 24, 18)

            gravity = Gravity.CENTER
        }

        cameraStatus = status

        val closeButton = Button(this).apply {

            text = "STOP CAMERA"

            setTextColor(Color.WHITE)

            setBackgroundColor(
                Color.rgb(15, 45, 65)
            )

            setOnClickListener {
                stopCameraVision()
            }
        }

        overlay.addView(
            preview,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        overlay.addView(
            status,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        val buttonParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = 40
        }

        overlay.addView(
            closeButton,
            buttonParams
        )

        cameraOverlay = overlay

        rootLayout.addView(
            overlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }
    // ==========================================
    // CAMERA FRAME ANALYSIS
    // ==========================================

    private fun analyzeVisionFrame(imageProxy: ImageProxy) {

        if (!visionActive) {
            imageProxy.close()
            return
        }

        if (!processingFrame.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image

        if (mediaImage == null) {
            processingFrame.set(false)
            imageProxy.close()
            return
        }

        try {

            val inputImage = InputImage.fromMediaImage(
                mediaImage,
                imageProxy.imageInfo.rotationDegrees
            )

            when (currentVisionMode) {

                // QR AND BARCODE RECOGNITION

                "qr" -> {

                    barcodeScanner.process(inputImage)
                        .addOnSuccessListener { barcodes ->

                            val items = JSONArray()

                            barcodes.forEach { barcode ->

                                val value = barcode.rawValue

                                if (!value.isNullOrBlank()) {

                                    items.put(
                                        JSONObject().apply {
                                            put("value", value)
                                            put("format", barcode.format)
                                        }
                                    )
                                }
                            }

                            if (items.length() > 0) {

                                publishVisionPayload(
                                    JSONObject().apply {
                                        put("mode", "qr")
                                        put("items", items)
                                    }
                                )
                            }
                        }
                        .addOnFailureListener {
                            Log.e(
                                "JARVIS_VISION",
                                "QR scanning failed",
                                it
                            )
                        }
                        .addOnCompleteListener {
                            finishVisionFrame(imageProxy)
                        }
                }

                // TEXT RECOGNITION

                "text" -> {

                    textRecognizer.process(inputImage)
                        .addOnSuccessListener { result ->

                            val text = result.text.trim()

                            if (text.isNotEmpty()) {

                                publishVisionPayload(
                                    JSONObject().apply {
                                        put("mode", "text")
                                        put("text", text)
                                    }
                                )
                            }
                        }
                        .addOnFailureListener {
                            Log.e(
                                "JARVIS_VISION",
                                "Text recognition failed",
                                it
                            )
                        }
                        .addOnCompleteListener {
                            finishVisionFrame(imageProxy)
                        }
                }

                // OBJECT DETECTION

                "objects" -> {

                    objectDetector.process(inputImage)
                        .addOnSuccessListener { objects ->

                            val items = JSONArray()

                            objects.forEach { detectedObject ->

                                val labels = JSONArray()

                                detectedObject.labels.forEach { label ->

                                    labels.put(
                                        JSONObject().apply {
                                            put("name", label.text)
                                            put(
                                                "confidence",
                                                label.confidence
                                            )
                                        }
                                    )
                                }

                                items.put(
                                    JSONObject().apply {
                                        put("labels", labels)
                                    }
                                )
                            }

                            if (items.length() > 0) {

                                publishVisionPayload(
                                    JSONObject().apply {
                                        put("mode", "objects")
                                        put("count", items.length())
                                        put("objects", items)
                                    }
                                )
                            }
                        }
                        .addOnFailureListener {
                            Log.e(
                                "JARVIS_VISION",
                                "Object detection failed",
                                it
                            )
                        }
                        .addOnCompleteListener {
                            finishVisionFrame(imageProxy)
                        }
                }

                // FACE DETECTION

                "faces" -> {

                    faceDetector.process(inputImage)
                        .addOnSuccessListener { faces ->

                            publishVisionPayload(
                                JSONObject().apply {
                                    put("mode", "faces")
                                    put("count", faces.size)
                                }
                            )
                        }
                        .addOnFailureListener {
                            Log.e(
                                "JARVIS_VISION",
                                "Face detection failed",
                                it
                            )
                        }
                        .addOnCompleteListener {
                            finishVisionFrame(imageProxy)
                        }
                }

                else -> {
                    finishVisionFrame(imageProxy)
                }
            }

        } catch (e: Exception) {

            Log.e(
                "JARVIS_VISION",
                "Frame analysis error",
                e
            )

            finishVisionFrame(imageProxy)
        }
    }

    // FINISH CAMERA FRAME

    private fun finishVisionFrame(imageProxy: ImageProxy) {

        processingFrame.set(false)

        try {
            imageProxy.close()
        } catch (e: Exception) {
            Log.e(
                "JARVIS_VISION",
                "Frame close error",
                e
            )
        }
    }

    // SEND VISION RESULTS TO JAVASCRIPT

    private fun publishVisionPayload(payload: JSONObject) {

        val json = payload.toString()
        val now = System.currentTimeMillis()

        if (
            json == lastVisionPayload &&
            now - lastVisionCallbackAt < 1500
        ) {
            return
        }

        lastVisionPayload = json
        lastVisionCallbackAt = now

        runOnUiThread {

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            jarvisView.evaluateJavascript(
                "window.onVisionResult && " +
                    "window.onVisionResult($json);",
                null
            )
        }
    }

    // VISION STATUS

    private fun notifyVisionStatus(message: String) {

        runOnUiThread {

            cameraStatus?.text =
                "JARVIS VISION — $message"

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            val safeMessage = JSONObject.quote(message)

            jarvisView.evaluateJavascript(
                "window.onVisionStatus && " +
                    "window.onVisionStatus($safeMessage);",
                null
            )
        }
    }

    // VISION ERROR

    private fun notifyVisionError(message: String) {

        runOnUiThread {

            if (!::jarvisView.isInitialized) {
                return@runOnUiThread
            }

            val safeMessage = JSONObject.quote(message)

            jarvisView.evaluateJavascript(
                "window.onVisionError && " +
                    "window.onVisionError($safeMessage);",
                null
            )
        }
    }

    // STOP CAMERA

    private fun stopCameraVision() {

        visionActive = false
        pendingVisionMode = null

        try {
            cameraAnalysis?.clearAnalyzer()
            cameraProvider?.unbindAll()

        } catch (e: Exception) {

            Log.e(
                "JARVIS_VISION",
                "Camera stop error",
                e
            )
        }

        cameraAnalysis = null
        cameraPreview = null

        runOnUiThread {

            cameraOverlay?.let {
                if (::rootLayout.isInitialized) {
                    rootLayout.removeView(it)
                }
            }

            cameraOverlay = null
            cameraStatus = null

            notifyVisionStatus("Camera stopped")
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

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    true
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    5
                )
            }

            speechRecognizer?.startListening(intent)

            recognitionActive = true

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

        recognitionActive = false

        try {

            speechRecognizer?.stopListening()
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

            // CAMERA PERMISSION

            CAMERA_PERMISSION_CODE -> {

                if (granted) {

                    val mode =
                        pendingVisionMode ?: "objects"

                    pendingVisionMode = null

                    startCameraVision(mode)

                } else {

                    pendingVisionMode = null

                    notifyVisionError(
                        "Camera permission was denied."
                    )
                }
            }
        }
    }

    // ==========================================
    // ACTIVITY CLEANUP
    // ==========================================

    override fun onDestroy() {

        visionActive = false

        try {

            cameraAnalysis?.clearAnalyzer()

            cameraProvider?.unbindAll()

        } catch (e: Exception) {

            Log.e(
                TAG,
                "Camera cleanup error",
                e
            )
        }

        cameraAnalysis = null
        cameraProvider = null

        try {

            speechRecognizer?.cancel()
            speechRecognizer?.destroy()

            speechRecognizer = null

            barcodeScanner.close()
            textRecognizer.close()
            objectDetector.close()
            faceDetector.close()

            cameraExecutor.shutdown()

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