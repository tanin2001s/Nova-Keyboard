package com.tanin.novacamera

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.InputFilter
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.graphics.drawable.GradientDrawable
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    companion object {
        private const val FLUX_EDIT_URL =
            "https://nova-camera-ai.current-affairs-bd-tanin.workers.dev/api/edit"
        private const val QWEN_SPACE_URL =
            "https://prithivmlmods-qwen-image-edit-2509-loras-fast.hf.space"
        private const val FLUX_MAX_IMAGE_EDGE = 511
        private const val QWEN_MAX_IMAGE_EDGE = 1024
        private const val MAX_UPLOAD_BYTES = 4 * 1024 * 1024
        private const val MAX_PROMPT_CHARS = 1000
        private const val SETTINGS_PREFS = "nova_camera_settings"
        private const val PROMPT_KEY = "ai_edit_prompt"
        private const val AI_PROVIDER_KEY = "ai_provider"
        private const val LAST_PHOTO_URI_KEY = "last_ai_photo_uri"
        private const val PROVIDER_FLUX = "flux"
        private const val PROVIDER_QWEN = "qwen"
        private const val DEFAULT_AI_PROMPT =
            "Clean up image and hard Bokeh effect"
    }

    private lateinit var previewView: PreviewView
    private lateinit var topStatus: TextView
    private lateinit var flashButton: TextView
    private lateinit var switchButton: TextView
    private lateinit var settingsButton: TextView
    private lateinit var lensLabel: TextView
    private lateinit var captureButton: FrameLayout
    private lateinit var latestButton: ImageView
    private lateinit var processingOverlay: View
    private lateinit var processingMessage: TextView

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK
    private var torchEnabled = false
    @Volatile private var isProcessing = false
    private var latestPhotoUri: Uri? = null

    private val processingExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) checkStoragePermissionAndStart()
            else showMessage("Camera permission is required to take photos.")
        }

    private val storagePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else showMessage("Storage permission is required on older Android versions.")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.cameraPreview)
        topStatus = findViewById(R.id.topStatus)
        flashButton = findViewById(R.id.flashButton)
        switchButton = findViewById(R.id.switchButton)
        settingsButton = findViewById(R.id.settingsButton)
        lensLabel = findViewById(R.id.lensLabel)
        captureButton = findViewById(R.id.captureButton)
        latestButton = findViewById(R.id.latestButton)
        processingOverlay = findViewById(R.id.processingOverlay)
        processingMessage = findViewById(R.id.processingMessage)

        previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
        previewView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP && !isProcessing) {
                focusAt(event.x, event.y)
            }
            true
        }
        captureButton.setOnClickListener { capturePhoto() }
        switchButton.setOnClickListener { switchCamera() }
        settingsButton.setOnClickListener { showAiPromptSettings() }
        flashButton.setOnClickListener { toggleFlash() }
        latestButton.setOnClickListener { openLatestPhoto() }
        restoreLatestPhoto()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            checkStoragePermissionAndStart()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun checkStoragePermissionAndStart() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startCamera()
        }
    }

    private fun startCamera() {
        topStatus.text = "STARTING CAMERA…"
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                cameraProvider = providerFuture.get()
                bindCameraUseCases()
            } catch (error: Exception) {
                topStatus.text = "CAMERA UNAVAILABLE"
                showMessage("Could not start the camera: " + (error.message ?: "unknown error"))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCameraUseCases() {
        val provider = cameraProvider ?: return
        val selector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        try {
            if (!provider.hasCamera(selector)) {
                lensFacing = CameraSelector.LENS_FACING_BACK
                showMessage("That camera is not available on this device.")
                return
            }

            val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
            val preview = Preview.Builder()
                .setTargetRotation(rotation)
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }

            val photoCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setTargetRotation(rotation)
                .build()
            imageCapture = photoCapture

            provider.unbindAll()
            camera = provider.bindToLifecycle(
                this,
                selector,
                preview,
                photoCapture
            )

            torchEnabled = false
            flashButton.alpha = if (camera?.cameraInfo?.hasFlashUnit() == true) 1f else 0.35f
            lensLabel.text = if (lensFacing == CameraSelector.LENS_FACING_FRONT) "FRONT" else "1×"
            topStatus.text = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                "FRONT CAMERA  •  AI READY"
            } else {
                "REAR CAMERA  •  AI READY"
            }
        } catch (error: Exception) {
            topStatus.text = "CAMERA ERROR"
            showMessage("Unable to bind the camera: " + (error.message ?: "unknown error"))
        }
    }

    private fun currentAiPrompt(): String {
        val saved = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
            .getString(PROMPT_KEY, null)
            ?.takeIf { it.isNotBlank() }
        // Upgrade the previous built-in default while preserving any user-written prompt.
        return if (saved == "Clean up image and hard Bokeh effect. Preserve the original main subject, whether it is a person, animal, object, vehicle, building, or scenery. Keep the main subject sharp and detailed while creating strong, natural background bokeh. Improve clarity, lighting, colours, and contrast while preserving the original composition and important details. Do not add or remove objects or change the subject.") DEFAULT_AI_PROMPT else (saved ?: DEFAULT_AI_PROMPT)
    }

    private fun selectedAiProvider(): String =
        getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
            .getString(AI_PROVIDER_KEY, PROVIDER_FLUX) ?: PROVIDER_FLUX

    private fun showAiPromptSettings() {
        if (isProcessing) {
            showMessage("Please wait until the current AI edit finishes.")
            return
        }

        val providerSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("FLUX.2 Klein 9B · Built-in", "Qwen Image Edit 2509 · Public GPU")
            )
            setSelection(if (selectedAiProvider() == PROVIDER_QWEN) 1 else 0)
        }

        val providerInfo = TextView(this).apply {
            text = "FLUX is the stable built-in option. Qwen uses a public community GPU demo: no API key, but queue, availability and daily free limits are outside Nova Camera's control."
            textSize = 12f
            setTextColor(android.graphics.Color.rgb(177, 168, 193))
            setPadding(2, 8, 2, 12)
        }

        val promptInput = EditText(this).apply {
            setText(currentAiPrompt())
            setSelection(text.length)
            hint = "Describe how Nova Camera should edit each photo"
            minLines = 5
            maxLines = 9
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(MAX_PROMPT_CHARS))
            textSize = 14f
            setPadding(16, 14, 16, 14)
            background = GradientDrawable().apply {
                setColor(android.graphics.Color.rgb(29, 25, 39))
                setStroke(1, android.graphics.Color.rgb(105, 82, 139))
                cornerRadius = 18f
            }
        }

        val helper = TextView(this).apply {
            text = "This prompt is saved on your phone and used for every new photo. Camera controls and image-saving behaviour stay the same."
            textSize = 12f
            setTextColor(android.graphics.Color.rgb(177, 168, 193))
            setPadding(2, 0, 2, 14)
        }

        val providerLabel = TextView(this).apply {
            text = "AI PROVIDER"
            textSize = 11f
            setTextColor(android.graphics.Color.rgb(199, 181, 255))
            setPadding(2, 0, 2, 4)
        }

        val promptLabel = TextView(this).apply {
            text = "EDITING PROMPT"
            textSize = 11f
            setTextColor(android.graphics.Color.rgb(199, 181, 255))
            setPadding(2, 14, 2, 4)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 8, 22, 0)
            addView(providerLabel)
            addView(providerSpinner)
            addView(providerInfo)
            addView(promptLabel)
            addView(helper)
            addView(promptInput, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                resources.displayMetrics.density.let { (170 * it).toInt() }
            ))
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("AI Editing Prompt")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Reset", null)
            .setPositiveButton("Save", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                promptInput.setText(DEFAULT_AI_PROMPT)
                promptInput.setSelection(promptInput.text.length)
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newPrompt = promptInput.text.toString().trim()
                when {
                    newPrompt.isEmpty() -> showMessage("Please enter an AI editing prompt.")
                    newPrompt.length > MAX_PROMPT_CHARS ->
                        showMessage("Prompt must be $MAX_PROMPT_CHARS characters or fewer.")
                    else -> {
                        val newProvider = if (providerSpinner.selectedItemPosition == 1) {
                            PROVIDER_QWEN
                        } else {
                            PROVIDER_FLUX
                        }
                        getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
                            .edit()
                            .putString(PROMPT_KEY, newPrompt)
                            .putString(AI_PROVIDER_KEY, newProvider)
                            .apply()
                        dialog.dismiss()
                        val providerName = if (newProvider == PROVIDER_QWEN) "Qwen Image Edit 2509" else "FLUX.2 Klein 9B"
                        showMessage("AI provider set to $providerName. Prompt saved.")
                    }
                }
            }
        }
        dialog.show()
    }

    private fun focusAt(x: Float, y: Float) {
        val activeCamera = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
        activeCamera.cameraControl.startFocusAndMetering(action)
    }

    private fun switchCamera() {
        if (isProcessing) return
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        bindCameraUseCases()
    }

    private fun toggleFlash() {
        if (isProcessing) return
        val activeCamera = camera
        if (activeCamera?.cameraInfo?.hasFlashUnit() != true) {
            showMessage("Flash is available only on a supported rear camera.")
            return
        }
        torchEnabled = !torchEnabled
        activeCamera.cameraControl.enableTorch(torchEnabled)
        flashButton.alpha = if (torchEnabled) 1f else 0.72f
    }

    private fun capturePhoto() {
        if (isProcessing) return
        val capture = imageCapture
        if (capture == null) {
            showMessage("Camera is not ready yet.")
            return
        }

        isProcessing = true
        captureButton.isEnabled = false
        processingMessage.text = "Capturing your photo…"
        processingOverlay.visibility = View.VISIBLE
        topStatus.text = "PHOTO CAPTURED  •  AI STARTING"

        val tempFile = File.createTempFile("nova_capture_", ".jpg", cacheDir)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    processingMessage.text = "Sending photo to AI…"
                    topStatus.text = "UPLOADING PHOTO  •  AI EDIT"
                    processCapturedPhoto(tempFile)
                }

                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    finishProcessing("Capture failed: " + (exception.message ?: "please try again"))
                }
            }
        )
    }

    private fun processCapturedPhoto(tempFile: File) {
        processingExecutor.execute {
            var source: Bitmap? = null
            var finalPhoto: Bitmap? = null
            try {
                val captured = decodeOrientedBitmap(tempFile)
                    ?: throw IOException("The captured photo could not be opened.")
                source = captured

                processingMessage.post { processingMessage.text = "AI is cleaning up the image…" }
                topStatus.post { topStatus.text = "AI EDITING  •  PLEASE WAIT" }

                finalPhoto = editPhotoWithAi(captured)
                processingMessage.post { processingMessage.text = "Saving the finished photo…" }
                val savedUri = saveFinalImage(finalPhoto)

                runOnUiThread {
                    latestPhotoUri = savedUri
                    getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
                        .edit()
                        .putString(LAST_PHOTO_URI_KEY, savedUri.toString())
                        .apply()
                    latestButton.setImageURI(savedUri)
                    latestButton.scaleType = ImageView.ScaleType.CENTER_CROP
                    processingOverlay.visibility = View.GONE
                    captureButton.isEnabled = true
                    isProcessing = false
                    topStatus.text = "AI PHOTO SAVED  •  GALLERY"
                    showMessage("AI-edited photo saved to Pictures / Nova Camera")
                }
            } catch (error: Exception) {
                finishProcessing(error.message ?: "AI photo editing failed. Please try again.")
            } finally {
                tempFile.delete()
                if (source != null && !source.isRecycled) source.recycle()
                if (finalPhoto != null && !finalPhoto.isRecycled) finalPhoto.recycle()
            }
        }
    }

    @Throws(IOException::class)
    private fun editPhotoWithAi(source: Bitmap): Bitmap {
        return if (selectedAiProvider() == PROVIDER_QWEN) {
            editPhotoWithQwen(source)
        } else {
            editPhotoWithFlux(source)
        }
    }

    @Throws(IOException::class)
    private fun prepareAiImage(source: Bitmap, maxEdge: Int, maxBytes: Int): ByteArray {
        val maximumEdge = maxOf(source.width, source.height)
        val scale = minOf(1f, maxEdge.toFloat() / maximumEdge.toFloat())
        val uploadWidth = maxOf(1, (source.width * scale).toInt())
        val uploadHeight = maxOf(1, (source.height * scale).toInt())
        val uploadBitmap = if (uploadWidth != source.width || uploadHeight != source.height) {
            Bitmap.createScaledBitmap(source, uploadWidth, uploadHeight, true)
        } else {
            source
        }
        val payload = try {
            ByteArrayOutputStream().use { output ->
                if (!uploadBitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                    throw IOException("Could not prepare the photo for AI editing.")
                }
                output.toByteArray()
            }
        } finally {
            if (uploadBitmap !== source && !uploadBitmap.isRecycled) uploadBitmap.recycle()
        }
        if (payload.isEmpty() || payload.size > maxBytes) {
            throw IOException("The photo is too large to send. Please try again.")
        }
        return payload
    }

    @Throws(IOException::class)
    private fun editPhotoWithFlux(source: Bitmap): Bitmap {
        val payload = prepareAiImage(source, FLUX_MAX_IMAGE_EDGE, 2 * 1024 * 1024)
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(FLUX_EDIT_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 30_000
                readTimeout = 240_000
                useCaches = false
                setRequestProperty("Content-Type", "image/jpeg")
                setRequestProperty("Accept", "image/png, image/jpeg, image/webp, application/json")
                setRequestProperty("X-Nova-Camera-Client", "android-1.5")
                val encodedPrompt = Base64.encodeToString(
                    currentAiPrompt().toByteArray(Charsets.UTF_8), Base64.NO_WRAP
                )
                setRequestProperty("X-Nova-Camera-Prompt", encodedPrompt)
                setFixedLengthStreamingMode(payload.size)
            }
            connection.outputStream.use { it.write(payload) }
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val errorText = try {
                    connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                } catch (_: Exception) { "" }
                val serverMessage = try { JSONObject(errorText).optString("error") } catch (_: Exception) { "" }
                val message = when {
                    responseCode == 429 -> serverMessage.ifBlank { "The free FLUX AI limit has been reached. Try again after the daily reset." }
                    responseCode == 413 -> "The photo is too large. Please try again."
                    else -> serverMessage.ifBlank { "FLUX editing is temporarily unavailable (HTTP $responseCode)." }
                }
                throw IOException(message)
            }
            val contentType = connection.contentType.orEmpty().lowercase(Locale.US)
            if (!contentType.startsWith("image/")) throw IOException("FLUX returned an unsupported image response.")
            val bytes = connection.inputStream.use { it.readBytes() }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IOException("The FLUX-edited photo could not be opened.")
        } catch (error: IOException) {
            throw error
        } catch (error: Exception) {
            throw IOException("Could not connect to FLUX AI. Check your internet and try again.", error)
        } finally {
            connection?.disconnect()
        }
    }

    @Throws(IOException::class)
    private fun editPhotoWithQwen(source: Bitmap): Bitmap {
        val payload = prepareAiImage(source, QWEN_MAX_IMAGE_EDGE, MAX_UPLOAD_BYTES)
        val imageData = "data:image/jpeg;base64," +
            Base64.encodeToString(payload, Base64.NO_WRAP)
        val body = JSONObject().apply {
            put("data", org.json.JSONArray().apply {
                put(imageData)
                put(currentAiPrompt())
                put("Light-Restoration")
                put(0)
                put(true)
                put(4.0)
                put(8)
            })
        }.toString().toByteArray(Charsets.UTF_8)

        var submitConnection: HttpURLConnection? = null
        var resultConnection: HttpURLConnection? = null
        try {
            processingMessage.post { processingMessage.text = "Joining the public Qwen GPU queue…" }
            submitConnection = (URL("$QWEN_SPACE_URL/gradio_api/call/edit_image").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 45_000
                readTimeout = 60_000
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setFixedLengthStreamingMode(body.size)
            }
            submitConnection.outputStream.use { it.write(body) }
            val submitCode = submitConnection.responseCode
            val submitText = (if (submitCode in 200..299) submitConnection.inputStream else submitConnection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (submitCode !in 200..299) {
                val detail = try { JSONObject(submitText).optString("detail") } catch (_: Exception) { "" }
                val message = when (submitCode) {
                    429 -> "Qwen's shared free GPU is busy or rate-limited. Switch to FLUX or try later."
                    503 -> "Qwen's free GPU is starting. Please try again shortly."
                    else -> detail.ifBlank { "Qwen could not accept the request (HTTP $submitCode)." }
                }
                throw IOException(message)
            }
            val eventId = JSONObject(submitText).optString("event_id")
            if (eventId.isBlank()) throw IOException("Qwen did not return a queue ticket.")

            processingMessage.post { processingMessage.text = "Qwen is editing your photo. Waiting for the GPU…" }
            resultConnection = (URL("$QWEN_SPACE_URL/gradio_api/call/edit_image/$eventId").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 45_000
                readTimeout = 300_000
                useCaches = false
                setRequestProperty("Accept", "text/event-stream")
            }
            val resultCode = resultConnection.responseCode
            if (resultCode !in 200..299) {
                val errorText = resultConnection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IOException(if (resultCode == 429 || resultCode == 503) {
                    "Qwen's free GPU is currently unavailable. Switch to FLUX or try again later."
                } else {
                    "Qwen result request failed (HTTP $resultCode). $errorText".take(240)
                })
            }

            var eventName = ""
            var completionData = ""
            resultConnection.inputStream.bufferedReader().use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("event:")) eventName = line.substringAfter("event:").trim()
                    if (line.startsWith("data:") && (eventName == "complete" || eventName == "error")) {
                        completionData = line.substringAfter("data:").trim()
                        break
                    }
                }
            }
            if (eventName == "error") throw IOException("Qwen could not complete this edit. Please try again.")
            if (completionData.isBlank()) throw IOException("Qwen finished without returning an image.")

            val imageDataUrl = findImageDataUrl(completionData)
            val encodedImage = imageDataUrl.substringAfter(",", "")
            if (encodedImage.isBlank()) throw IOException("Qwen returned no edited image.")
            val imageBytes = Base64.decode(encodedImage, Base64.DEFAULT)
            return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                ?: throw IOException("The Qwen-edited photo could not be opened.")
        } catch (error: IOException) {
            throw error
        } catch (error: Exception) {
            throw IOException("Could not connect to Qwen's public GPU. Check your internet and try again.", error)
        } finally {
            submitConnection?.disconnect()
            resultConnection?.disconnect()
        }
    }

    private fun findImageDataUrl(jsonText: String): String {
        fun find(value: Any?): String {
            return when (value) {
                is JSONObject -> {
                    val direct = value.optString("image")
                    if (direct.startsWith("data:image/")) direct
                    else {
                        var found = ""
                        val keys = value.keys()
                        while (keys.hasNext() && found.isBlank()) found = find(value.opt(keys.next()))
                        found
                    }
                }
                is org.json.JSONArray -> {
                    var found = ""
                    for (i in 0 until value.length()) {
                        found = find(value.opt(i))
                        if (found.isNotBlank()) break
                    }
                    found
                }
                is String -> if (value.startsWith("data:image/")) value else ""
                else -> ""
            }
        }
        return find(JSONObject(jsonText))
    }

    private fun decodeOrientedBitmap(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)

        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxSide / (sample * 2) >= 2000) sample *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null

        val exif = ExifInterface(file)
        val matrix = Matrix().apply {
            postRotate(exif.rotationDegrees.toFloat())
            if (exif.isFlipped) postScale(-1f, 1f)
        }

        if (matrix.isIdentity) return decoded
        val rotated = Bitmap.createBitmap(
            decoded, 0, 0, decoded.width, decoded.height, matrix, true
        )
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    @Throws(IOException::class)
    private fun saveFinalImage(bitmap: Bitmap): Uri {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "NovaCamera_$stamp.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Nova Camera")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Gallery did not accept the image.")

        try {
            val stream = contentResolver.openOutputStream(uri)
                ?: throw IOException("Could not open the Gallery destination.")
            stream.use {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) {
                    throw IOException("Could not encode the AI-edited photo.")
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val ready = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                contentResolver.update(uri, ready, null, null)
            }
            return uri
        } catch (error: Exception) {
            contentResolver.delete(uri, null, null)
            throw error
        }
    }

    private fun restoreLatestPhoto() {
        val saved = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
            .getString(LAST_PHOTO_URI_KEY, null)
        val uri = saved?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return
        try {
            contentResolver.openFileDescriptor(uri, "r")?.use { }
            latestPhotoUri = uri
            latestButton.setImageURI(uri)
            latestButton.scaleType = ImageView.ScaleType.CENTER_CROP
        } catch (_: Exception) {
            latestPhotoUri = null
            getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE)
                .edit()
                .remove(LAST_PHOTO_URI_KEY)
                .apply()
        }
    }

    private fun openLatestPhoto() {
        val uri = latestPhotoUri
        if (uri == null) {
            showMessage("Your AI-edited photos will appear here.")
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/jpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(viewIntent, "Open AI-edited photo"))
        } catch (_: Exception) {
            showMessage("The finished photo is saved in Pictures / Nova Camera.")
        }
    }

    private fun finishProcessing(message: String) {
        runOnUiThread {
            processingOverlay.visibility = View.GONE
            captureButton.isEnabled = true
            isProcessing = false
            topStatus.text = "AI CAMERA READY  •  TRY AGAIN"
            showMessage(message)
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        processingExecutor.shutdown()
        cameraProvider?.unbindAll()
    }
}
