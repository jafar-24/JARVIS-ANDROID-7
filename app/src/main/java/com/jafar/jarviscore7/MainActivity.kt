 package com.jafar.jarviscore7

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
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
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var jarvisView: WebView

    private var speechRecognizer: SpeechRecognizer? = null
    private var pendingNativeStart = false
    private var pendingWebPermission: PermissionRequest? = null

    companion object {
        private const val MICROPHONE_PERMISSION_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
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
    }

    private fun startNativeRecognition() {

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            notifyJavascriptError(
                "Speech recognition service is unavailable."
            )
            return
        }

        stopNativeRecognition()

        speechRecognizer =
            SpeechRecognizer.createSpeechRecognizer(this)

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
            speechRecognizer?.stopListening()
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

        val safeText = JSONObject.quote(text)

        jarvisView.post {

            jarvisView.evaluateJavascript(
                "window.onNativeSpeechResult($safeText);",
                null
            )
        }
    }

    private fun notifyJavascriptError(message: String) {

        val safeMessage = JSONObject.quote(message)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onNativeSpeechError($safeMessage);",
                    null
                )
            }
        }
    }

    private fun notifyJavascriptStatus(status: String) {

        val safeStatus = JSONObject.quote(status)

        if (::jarvisView.isInitialized) {

            jarvisView.post {

                jarvisView.evaluateJavascript(
                    "window.onNativeSpeechStatus($safeStatus);",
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

        if (requestCode == MICROPHONE_PERMISSION_CODE) {

            val granted =
                grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED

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