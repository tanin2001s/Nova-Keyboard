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
import android.view.Surface
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var topStatus: TextView
    private lateinit var flashButton: TextView
    private lateinit var switchButton: TextView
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
    private var isProcessing = false
    private var latestPhotoUri: Uri? = null

    private val processingExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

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
        lensLabel = findViewById(R.id.lensLabel)
        captureButton = findViewById(R.id.captureButton)
        latestButton = findViewById(R.id.latestButton)
        processingOverlay = findViewById(R.id.processingOverlay)
        processingMessage = findViewById(R.id.processingMessage)

        previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
        captureButton.setOnClickListener { capturePhoto() }
        switchButton.setOnClickListener { switchCamera() }
        flashButton.setOnClickListener { toggleFlash() }
        latestButton.setOnClickListener { openLatestPhoto() }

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
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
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
                "FRONT CAMERA  •  READY"
            } else {
                "REAR CAMERA  •  READY"
            }
        } catch (error: Exception) {
            topStatus.text = "CAMERA ERROR"
            showMessage("Unable to bind the camera: " + (error.message ?: "unknown error"))
        }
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
        topStatus.text = "CAPTURED  •  PROCESSING"

        val tempFile = File.createTempFile("nova_capture_", ".jpg", cacheDir)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    processingMessage.text = "Applying clean-up + hard bokeh…"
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
            val bitmap = try {
                decodeOrientedBitmap(tempFile)
                    ?: throw IOException("The captured photo could not be opened.")
            } catch (error: Exception) {
                tempFile.delete()
                finishProcessing("Could not prepare the photo: " + (error.message ?: "please try again"))
                return@execute
            }

            try {
                val input = InputImage.fromBitmap(bitmap, 0)
                segmenter.process(input)
                    .addOnSuccessListener { mask ->
                        processingMessage.post {
                            processingMessage.text = "Creating the background bokeh…"
                        }
                        processingExecutor.execute {
                            var finished: Bitmap? = null
                            try {
                                val finalPhoto = BokehProcessor.apply(bitmap, mask)
                                finished = finalPhoto
                                val savedUri = saveFinalImage(finalPhoto)
                                runOnUiThread {
                                    latestPhotoUri = savedUri
                                    latestButton.setImageBitmap(finalPhoto)
                                    latestButton.scaleType = ImageView.ScaleType.CENTER_CROP
                                    processingOverlay.visibility = View.GONE
                                    captureButton.isEnabled = true
                                    isProcessing = false
                                    topStatus.text = "FINISHED PHOTO SAVED  •  GALLERY"
                                    showMessage("Finished photo saved to Pictures / Nova Camera")
                                }
                            } catch (error: Exception) {
                                if (finished != null && !finished.isRecycled) finished.recycle()
                                finishProcessing(
                                    "Photo processing failed: " + (error.message ?: "please try again")
                                )
                            } finally {
                                tempFile.delete()
                                if (!bitmap.isRecycled) bitmap.recycle()
                            }
                        }
                    }
                    .addOnFailureListener {
                        tempFile.delete()
                        if (!bitmap.isRecycled) bitmap.recycle()
                        finishProcessing(
                            "Portrait model unavailable. Connect to the internet once, then retry."
                        )
                    }
            } catch (error: Exception) {
                tempFile.delete()
                if (!bitmap.isRecycled) bitmap.recycle()
                finishProcessing(
                    "Photo processing failed: " + (error.message ?: "please try again")
                )
            }
        }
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
                    throw IOException("Could not encode the finished photo.")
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

    private fun openLatestPhoto() {
        val uri = latestPhotoUri
        if (uri == null) {
            showMessage("Your processed photos will appear here.")
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/jpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(viewIntent, "Open finished photo"))
        } catch (_: Exception) {
            showMessage("The photo is saved in Pictures / Nova Camera.")
        }
    }

    private fun finishProcessing(message: String) {
        runOnUiThread {
            processingOverlay.visibility = View.GONE
            captureButton.isEnabled = true
            isProcessing = false
            topStatus.text = "READY  •  TRY AGAIN"
            showMessage(message)
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            segmenter.close()
        } catch (_: Exception) {
        }
        processingExecutor.shutdown()
        cameraProvider?.unbindAll()
    }
}
