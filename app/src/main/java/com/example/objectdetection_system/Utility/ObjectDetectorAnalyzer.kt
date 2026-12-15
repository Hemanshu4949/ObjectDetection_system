package com.example.objectdetection_system.Utility

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.YuvImage
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.objectdetection_system.ui.screens.Detection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.Response
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer

class ObjectDetectorAnalyzer(
    private val context: Context,
    private val onDetections: (List<Detection>) -> Unit,
    private val checkIsOnlineMode: () -> Boolean  ,  // <--- ADD THIS LINE!
    private val onCloudTrigger: (Bitmap) -> Unit ,
    private val onAnalyticsUpdate: (latency: Int, topConfidence: Float) -> Unit
) : ImageAnalysis.Analyzer {

    val isOnline = checkIsOnlineMode()

    // --- The Brain & The Dictionary ---
    // lock flag to just send a single image
    private var isLockedOn = false
    private lateinit var tflite: Interpreter
    private lateinit var labels: List<String>

    init {
        // 1. Load the COCO labels text file into a List of Strings
        labels = FileUtil.loadLabels(context, "coco_labels.txt")

        // 2. Load the Model File
        val modelBuffer: MappedByteBuffer =
            FileUtil.loadMappedFile(context, "yolov8n_float16.tflite")

        // 3. Configure the Engine for Mobile Speed
        val options = Interpreter.Options().apply {
            setNumThreads(4) // Use 4 CPU cores for faster processing
        }

        // 4. Start the Engine!
        tflite = Interpreter(modelBuffer, options)
    }

    private var lastNetworkCallTime = 0L
    private val NETWORK_COOLDOWN_MS = 1000L

    private val networkScope = CoroutineScope(Dispatchers.IO)



    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        try {
            // 2. Now you can safely call it inside the analyze method
            val isOnline = checkIsOnlineMode()

            val currentTime = System.currentTimeMillis()

            // Check if the cooldown has passed
            if (currentTime - lastNetworkCallTime >= NETWORK_COOLDOWN_MS) {
                lastNetworkCallTime = currentTime

                // 1. Synchronously convert frame to JPEG bytes BEFORE closing
                val jpegBytes = convertImageProxyToJpegBytes(imageProxy)

                // 2. Fire the asynchronous network request
                // -- from here we will send multiple images to the server for the calculation and precise prediction
//                if (jpegBytes != null) {
//                    sendImageToServerAsync(jpegBytes)
//                }
            }
            if (isLockedOn) {
                return
            }
            // --- OFFLINE MODE (Local TFLite) ---
            // Runs at max speed (no cooldown)
            runLocalTfliteModel(imageProxy)
        }
        catch (e: Exception) {
            e.printStackTrace()
        }
        finally {
            // CRITICAL: A 'finally' block guarantees the frame is closed
            // no matter what happens, preventing camera freezes

            imageProxy.close()
        }
    }

    private val MODEL_INPUT_SIZE = 640 // Standard YOLO size
    private val CONFIDENCE_THRESHOLD = 0.70f // 50% sure

    // ==========================================
// THE MAIN PREPROCESSING PIPELINE
// ==========================================
    private fun processImageForYolo(imageProxy: ImageProxy): ByteBuffer {
        // 1. Convert Android's raw camera format (YUV) into a standard Image (Bitmap)
        val bitmap = imageProxyToBitmap(imageProxy)

        // 2. Squeeze the image perfectly into a 640x640 square
        val resizedBitmap =
            Bitmap.createScaledBitmap(bitmap, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE, true)

        // 3. Break that square image down into raw mathematical numbers (ByteBuffer)
        return bitmapToByteBuffer(resizedBitmap)
    }

    // ==========================================
// HELPER 1: Camera Format (YUV) to Standard Bitmap
// ==========================================
    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        val yBuffer = imageProxy.planes[0].buffer
        val uBuffer = imageProxy.planes[1].buffer
        val vBuffer = imageProxy.planes[2].buffer

        // --- THE FIX: Rewind the memory buffers before reading them! ---
        yBuffer.rewind()
        uBuffer.rewind()
        vBuffer.rewind()

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)

        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)

        val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(
            android.graphics.Rect(0, 0, yuvImage.width, yuvImage.height),
            100,
            out
        )
        val imageBytes = out.toByteArray()

        val rawBitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)

        // CRITICAL: Phones capture images sideways by default.
        // This rotates it back to match what the user actually sees on screen.
        val matrix = Matrix()
        matrix.postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())

        return Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
    }

    // ==========================================
// HELPER 2: Standard Bitmap to AI Math (ByteBuffer)
// ==========================================
    private fun bitmapToByteBuffer(bitmap: Bitmap): ByteBuffer {
        // 4 bytes per float * 640 width * 640 height * 3 color channels (Red, Green, Blue)
        val byteBuffer = ByteBuffer.allocateDirect(4 * MODEL_INPUT_SIZE * MODEL_INPUT_SIZE * 3)
        byteBuffer.order(ByteOrder.nativeOrder())

        val intValues = IntArray(MODEL_INPUT_SIZE * MODEL_INPUT_SIZE)
        bitmap.getPixels(intValues, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        var pixel = 0
        // Loop through every single pixel in the 640x640 grid
        for (i in 0 until MODEL_INPUT_SIZE) {
            for (j in 0 until MODEL_INPUT_SIZE) {
                val valPixel = intValues[pixel++]

                // Extract the Red, Green, and Blue colors.
                // YOLOv8 expects values between 0.0 and 1.0, so we divide by 255.
                byteBuffer.putFloat(((valPixel shr 16) and 0xFF) / 255.0f) // R
                byteBuffer.putFloat(((valPixel shr 8) and 0xFF) / 255.0f)  // G
                byteBuffer.putFloat((valPixel and 0xFF) / 255.0f)          // B
            }
        }
        return byteBuffer
    }

    private fun runLocalTfliteModel(imageProxy: ImageProxy) {
        // 1. Convert the camera frame into the AI's native language (ByteBuffer)
        // (Assuming you pasted the processImageForYolo function we wrote earlier)
        val inputByteBuffer = processImageForYolo(imageProxy)

        // 2. Prepare the empty array to hold YOLOv8's 8,400 guesses
        val outputArray = Array(1) { Array(15) { FloatArray(8400) } }

        // --- THE STOPWATCH START  for analytics purposes---
        val startTime = System.currentTimeMillis()

        // 3. RUN THE ENGINE!
        // tflite is your initialized org.tensorflow.lite.Interpreter
        tflite.run(inputByteBuffer, outputArray)

        // --- THE STOPWATCH END ---
        val latencyMs = (System.currentTimeMillis() - startTime).toInt()

        // 4. Parse the output into a list of strong guesses
        val confidentDetections = mutableListOf<Detection>()
        var highestConfidenceInFrame = 0f // <-- ADD THIS

        for (i in 0 until 8400) {
            // Find the class with the highest confidence for this specific guess
            var maxClassConfidence = 0f
            var maxClassIndex = -1

            // Loop through the 80 class probabilities (indices 4 to 83)
            for (c in 4 until 15) {
                val confidence = outputArray[0][c][i]
                if (confidence > maxClassConfidence) {
                    maxClassConfidence = confidence
                    maxClassIndex = c - 4 // Offset by 4 to get a clean 0-79 index
                }
            }
            // <-- ADD THIS TO TRACK THE BEST GUESS -->
            if (maxClassConfidence > highestConfidenceInFrame) {
                highestConfidenceInFrame = maxClassConfidence
            }

            // If the AI is confident enough, save the bounding box
            if (maxClassConfidence > CONFIDENCE_THRESHOLD) {
                val cx_normalized = outputArray[0][0][i] // Center X
                val cy_normalized = outputArray[0][1][i] // Center Y
                val w_normalized = outputArray[0][2][i] // Width
                val h_normalized = outputArray[0][3][i] // Height

                val cx = cx_normalized * MODEL_INPUT_SIZE
                val cy = cy_normalized * MODEL_INPUT_SIZE
                val w = w_normalized * MODEL_INPUT_SIZE
                val h = h_normalized * MODEL_INPUT_SIZE

                // Convert Center X/Y to Standard Left/Top/Right/Bottom
                val left = cx - (w / 2)
                val top = cy - (h / 2)
                val right = cx + (w / 2)
                val bottom = cy + (h / 2)

                val rect = RectF(left, top, right, bottom)
//                confidentDetections.add(Detection(rect, maxClassConfidence, maxClassIndex))
                val className = labels[maxClassIndex]
                onAnalyticsUpdate(latencyMs, highestConfidenceInFrame)

                confidentDetections.add(Detection(rect, maxClassConfidence, className))
            }
        }
        Log.d(
            "NeuralEngine",
            "Frame Processed. Highest Confidence: $highestConfidenceInFrame | Boxes found: ${confidentDetections.size}"
        )


        // 5. Clean up the messy overlapping boxes
        val finalCleanBoxes = applyNonMaxSuppression(confidentDetections)

        // 6. Send the clean data back to Jetpack Compose!
        // Note: We'll map RectF to Compose's Rect in the UI layer
//        onDetections(finalCleanBoxes.map {
//            Rect(it.boundingBox.left, it.boundingBox.top, it.boundingBox.right, it.boundingBox.bottom)
//        })
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            onDetections(finalCleanBoxes)
        }
        // 7. --- THE HYBRID TARGET LOCK TRIGGER ---
        val isOnline = checkIsOnlineMode()

        if (!isLockedOn && isOnline && finalCleanBoxes.isNotEmpty()) {

            // Grab the strongest detection in the frame
            val bestTarget = finalCleanBoxes.maxByOrNull { it.confidence }

            if (bestTarget != null && bestTarget.confidence > 0.60f) {
                isLockedOn = true // Freeze!

                // 1. Get the full original camera frame
                val fullBitmap = imageProxyToBitmap(imageProxy)

                // 2. Calculate the multiplier between the AI (640x640) and the real photo
                val scaleX = fullBitmap.width.toFloat() / MODEL_INPUT_SIZE
                val scaleY = fullBitmap.height.toFloat() / MODEL_INPUT_SIZE

                // 3. Translate the AI's box to the real photo's pixels
                val box = bestTarget.boundingBox
                var cropLeft = (box.left * scaleX).toInt()
                var cropTop = (box.top * scaleY).toInt()
                var cropWidth = (box.width() * scaleX).toInt()
                var cropHeight = (box.height() * scaleY).toInt()

                // 4. THE SAFETY NET:
                // AI boxes often bleed off the edge of the screen. If we try to crop
                // outside the photo, Android will crash. This forces the box inside the lines.
                cropLeft = cropLeft.coerceIn(0, fullBitmap.width)
                cropTop = cropTop.coerceIn(0, fullBitmap.height)
                cropWidth = cropWidth.coerceIn(1, fullBitmap.width - cropLeft)
                cropHeight = cropHeight.coerceIn(1, fullBitmap.height - cropTop)

                // 5. Slice the packet out of the image!
                val croppedPacketBitmap = Bitmap.createBitmap(
                    fullBitmap,
                    cropLeft,
                    cropTop,
                    cropWidth,
                    cropHeight
                )

                // 6. Send ONLY the sliced packet to the cloud!
                onCloudTrigger(croppedPacketBitmap)
            }
        }
    }
fun resetLock() {
        isLockedOn = false
    }
    private fun sendImageToServerAsync(jpegBytes: ByteArray) {
        networkScope.launch {
            try {
                // 1. Create Multipart request using Retrofit/OkHttp

                // 2. Send JPEG bytes to your Python FastAPI server

                // 3. Receive JSON response

                // 4. Parse bounding boxes and update UI
                // launch(Dispatchers.Main) { onDetections(apiBoxes) }

            } catch (e: Exception) {
                // Handle network failure (e.g., show error on HUD)
            }
        }
    }

    // --- HELPER FUNCTION ---
    private fun convertImageProxyToJpegBytes(imageProxy: ImageProxy): ByteArray? {
        // We will put the YUV to JPEG conversion logic here.
        // It's similar to the bitmap logic, but optimized for network transport.
        return null
    }

    private val IOU_THRESHOLD = 0.45f // If boxes overlap by 45%, they are duplicates

    private fun applyNonMaxSuppression(detections: List<Detection>): List<Detection> {
        // Sort detections by confidence, highest first
        val sortedDetections = detections.sortedByDescending { it.confidence }.toMutableList()
        val selectedDetections = mutableListOf<Detection>()

        while (sortedDetections.isNotEmpty()) {
            // Grab the strongest box and save it
            val bestDetection = sortedDetections.first()
            selectedDetections.add(bestDetection)
            sortedDetections.removeAt(0)

            // Compare it against all remaining boxes
            val iterator = sortedDetections.iterator()
            while (iterator.hasNext()) {
                val nextDetection = iterator.next()

                // If they are the same object class AND they overlap significantly, delete the weaker one
                if (bestDetection.classIndex == nextDetection.classIndex) {
                    val iou = calculateIoU(bestDetection.boundingBox, nextDetection.boundingBox)
                    if (iou > IOU_THRESHOLD) {
                        iterator.remove()
                    }
                }
            }
        }
        return selectedDetections
    }

    // Math helper to calculate overlapping area percentage
    private fun calculateIoU(box1: RectF, box2: RectF): Float {
        val intersectionLeft = maxOf(box1.left, box2.left)
        val intersectionTop = maxOf(box1.top, box2.top)
        val intersectionRight = minOf(box1.right, box2.right)
        val intersectionBottom = minOf(box1.bottom, box2.bottom)

        val intersectionArea = maxOf(0f, intersectionRight - intersectionLeft) * maxOf(
            0f,
            intersectionBottom - intersectionTop
        )

        val box1Area = (box1.right - box1.left) * (box1.bottom - box1.top)
        val box2Area = (box2.right - box2.left) * (box2.bottom - box2.top)

        val unionArea = box1Area + box2Area - intersectionArea

        return if (unionArea > 0f) intersectionArea / unionArea else 0f
    }

}