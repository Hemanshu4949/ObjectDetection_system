package com.example.objectdetection_system.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.example.objectdetection_system.ViewModel.AppSettingsViewModel
import android.graphics.RectF
import android.content.Context
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.objectdetection_system.Utility.AnalyticsViewModel
import com.example.objectdetection_system.Utility.ObjectDetectorAnalyzer
import java.util.concurrent.Executors
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit


@Composable
fun DetectionScreen(navController: NavController, sharedSettingsViewModel: AppSettingsViewModel , analyticsViewModel : AnalyticsViewModel)
{
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accentBlue = Color(0xFF007BFF)

    // State to show the loading UI while waiting for the Python server
    var isUploading by remember { mutableStateOf(false) }

    // State to hold our bounding boxes from the ML model
    var detectedObjects by remember { mutableStateOf<List<Detection>>(emptyList()) }

    val aiExecutor = remember { Executors.newSingleThreadExecutor() }

    //online detection mode
    val isOnlineMode by sharedSettingsViewModel.isOnlineMode.collectAsState()

    val cameraController = remember { LifecycleCameraController(context) }

    // 1. The Safety Switch (Prevents opening 1,000 screens at once)
    var hasLockedOn by remember { mutableStateOf(false) }

    // The Guaranteed Boot Trigger
    LaunchedEffect(Unit) {
        analyticsViewModel.startUptimeTimer()
    }


    // 2. Tie the timer to the physical screen state
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // The user is looking at the camera -> PLAY
                analyticsViewModel.startUptimeTimer()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                // The user navigated away, or put the app in the background -> PAUSE
                analyticsViewModel.pauseUptimeTimer()
            }
        }
        // Attach our wiretap to the OS
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            // Clean up the wiretap if the screen is permanently destroyed
            lifecycleOwner.lifecycle.removeObserver(observer)
            analyticsViewModel.pauseUptimeTimer()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

    // --- 1. CAMERA CONTROLLER SETUP ---
    LaunchedEffect(lifecycleOwner , isOnlineMode) {

        // Force both the Video Feed and the AI to run simultaneously
        cameraController.setEnabledUseCases(
            androidx.camera.view.CameraController.IMAGE_ANALYSIS
        )

        var analyzer: ObjectDetectorAnalyzer? = null

       analyzer =  ObjectDetectorAnalyzer(
            context = context,
            onDetections = { boxes ->
                // Safely hand the boxes back to the Main UI Thread
                Handler(Looper.getMainLooper()).post {
                    detectedObjects = boxes
                        var confindence_val: (Float)
                    if (!isOnlineMode && !hasLockedOn) {
                        val confirmedTarget = boxes.find { it.confidence > 0.70f
                        }

                        if (confirmedTarget != null) {
                            hasLockedOn = true // Flip UI switch!
                            analyticsViewModel.logSuccessfulScan(confirmedTarget.classIndex,confirmedTarget.confidence)

                            navController.navigate("product_details/${confirmedTarget.classIndex}") {
                                popUpTo("home")
                            }
                        }
                    }
                }
            },
            checkIsOnlineMode = { isOnlineMode },
            onCloudTrigger = { bitmap ->
                // 1. We are jumping to the Main UI Thread to update Compose
                Handler(Looper.getMainLooper()).post {
                    if (!hasLockedOn) {
                        hasLockedOn = true // Prevent UI spam
                        isUploading = true // Show loading spinner

                        // 2. Save the frame
                        val tinyFile = saveFrameForServer(context, bitmap)
                        // Let's see exactly how big this file is before we send it
                        val fileSizeKB = tinyFile.length() / 1024
                        android.util.Log.e("CloudAI", "PAYLOAD SIZE: $fileSizeKB KB")

                        // 3. Upload to Render!
                        uploadImageToServer(tinyFile) { product, confidence ->
                            // 4. Back on the Main Thread to handle the result
                            Handler(Looper.getMainLooper()).post {
                                isUploading = false

                                if (product != null && product != "unknown") {

                                    // ---> RECORD THE LOG IN THE VIEWMODEL HERE <---
                                    analyticsViewModel.logSuccessfulScan(product, confidence)

                                    navController.navigate("product_details/$product") {
                                        popUpTo("home")
                                    }
                                } else {
                                    // 2. Unlock the Compose UI so the button/logic works again
                                    hasLockedOn = false

                                    // 3. THE MISSING LINK: Tell the AI Engine to start scanning frames again!
                                    analyzer?.resetLock()
                                    // If the cloud AI says "unknown", you might want to reset
                                    // the analyzer's 'isLockedOn' variable to false so it can try again!
                                    Toast.makeText(
                                        context,
                                        "Cloud couldn't verify. Try again!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }
                }
            } ,
           onAnalyticsUpdate = { latency, confidence ->
               analyticsViewModel.logInference(latency, confidence)
           }
        )

        // Attach the Brain
        cameraController.setImageAnalysisAnalyzer(
            aiExecutor,
            analyzer

        )
    }

        // --- THE LOADING UI OVERLAY ---
        if (isUploading) {
            // A dark overlay to make the text pop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Verifying on Cloud...",
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 18.sp
                    )
                }
            }
        }
        // FINALLY: Turn the camera on!
        cameraController.bindToLifecycle(lifecycleOwner)
    }


    // --- 2. HUD ANIMATIONS ---
    val infiniteTransition = rememberInfiniteTransition(label = "hud")

    val gridOffset by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "grid"
    )

    val scanLineY by infiniteTransition.animateFloat(
        initialValue = 0.1f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Reverse), label = "laser"
    )

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

        // --- 3. LIVE CAMERA FEED (BACKGROUND) ---
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    // THE FIX: Forces the camera to render correctly inside Compose
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    controller = cameraController
                }
            },
            // THE FIX: Re-attaches the camera if Compose redraws the screen
            update = { previewView ->
                previewView.controller = cameraController
            }
        )

        // --- 4. THE 3D SCANNING CANVAS (OVERLAY) ---
        Canvas(modifier = Modifier.fillMaxSize()) {
            val screenWidth = size.width
            val screenHeight = size.height

            // The size of the image we fed into the AI
            val modelWidth = 640f
            val modelHeight = 640f

            // Calculate the multipliers
            val scaleX = screenWidth / modelWidth
            val scaleY = screenHeight / modelHeight

            // A. Perspective 3D Grid
            val gridStartHeight = screenHeight * 0.65f
            for (i in 0..10) {
                val xFactor = (i / 10f)
                drawLine(
                    color = accentBlue.copy(0.25f),
                    start = Offset(screenWidth * 0.5f, gridStartHeight),
                    end = Offset(screenWidth * (xFactor * 2 - 0.5f), screenHeight),
                    strokeWidth = 1.5f
                )

                val yFactor = (i + gridOffset) / 10f
                val currentY = gridStartHeight + (screenHeight - gridStartHeight) * yFactor
                drawLine(
                    color = accentBlue.copy(0.2f * yFactor),
                    start = Offset(0f, currentY),
                    end = Offset(screenWidth, currentY),
                    strokeWidth = 2f
                )
            }
            detectedObjects.forEach { detection ->

                // 1. Multiply the AI coordinates by the screen multipliers
                val scaledLeft = detection.boundingBox.left * scaleX
                val scaledTop = detection.boundingBox.top * scaleY
                val scaledRight = detection.boundingBox.right * scaleX
                val scaledBottom = detection.boundingBox.bottom * scaleY

                // 2. Calculate the final width and height for Compose
                val finalWidth = scaledRight - scaledLeft
                val finalHeight = scaledBottom - scaledTop

                // 3. Draw the Bounding Box
                drawRect(
                    color = Color.Green,
                    topLeft = Offset(scaledLeft, scaledTop),
                    size = Size(finalWidth, finalHeight),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
                )

                // 4. Draw the Label Background
                drawRect(
                    color = Color.Green.copy(alpha = 0.5f),
                    topLeft = Offset(scaledLeft, scaledTop - 50f),
                    size = Size(200f, 50f)
                )

                // 5. Draw the Native Text (e.g., "laptop 85%")
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 36f
                        isAntiAlias = true
                    }

                    // Format the confidence as a clean percentage
                    val confidencePercent = (detection.confidence * 100).toInt()
                    val labelText = "${detection.classIndex} $confidencePercent%"

                    canvas.nativeCanvas.drawText(
                        labelText,
                        scaledLeft + 10f, // Slight padding from the left edge
                        scaledTop - 15f,  // Sit perfectly inside the background block
                        paint
                    )
                }
            }

            // B. Central Scanning Brackets
            val boxW = screenWidth * 0.75f
            val boxH = screenHeight * 0.45f
            val left = (screenWidth - boxW) / 2
            val top = (screenHeight - boxH) / 2
            val bLen = 35.dp.toPx()

            // Top-Left
            drawLine(accentBlue, Offset(left, top), Offset(left + bLen, top), 5f)
            drawLine(accentBlue, Offset(left, top), Offset(left, top + bLen), 5f)
            // Top-Right
            drawLine(accentBlue, Offset(left + boxW, top), Offset(left + boxW - bLen, top), 5f)
            drawLine(accentBlue, Offset(left + boxW, top), Offset(left + boxW, top + bLen), 5f)
            // Bottom-Left
            drawLine(accentBlue, Offset(left, top + boxH), Offset(left + bLen, top + boxH), 5f)
            drawLine(accentBlue, Offset(left, top + boxH), Offset(left, top + boxH - bLen), 5f)
            // Bottom-Right
            drawLine(accentBlue, Offset(left + boxW, top + boxH), Offset(left + boxW - bLen, top + boxH), 5f)
            drawLine(accentBlue, Offset(left + boxW, top + boxH), Offset(left + boxW, top + boxH - bLen), 5f)

            // C. Laser Scan Line
            val laserY = top + (boxH * scanLineY)
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, accentBlue.copy(0.4f), Color.Transparent)
                ),
                topLeft = Offset(left, laserY - 20f),
                size = Size(boxW, 40f)
            )
            drawLine(accentBlue, Offset(left, laserY), Offset(left + boxW, laserY), 3f)
        }

        // --- 5. UI CONTROLS ---
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.background(Color.Black.copy(0.5f), CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NEURAL_LINK_STREAM", color = accentBlue, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("60 FPS | TENSOR_ACTIVE", color = Color.White.copy(0.7f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }

            IconButton(onClick = { }, modifier = Modifier.background(Color.Black.copy(0.5f), CircleShape)) {
                Icon(Icons.Rounded.Settings, null, tint = Color.White)
            }
        }

        // Bottom Stop Button
        Surface(
            onClick = { navController.popBackStack() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 50.dp)
                .height(64.dp)
                .width(200.dp),
            color = Color.Red.copy(0.2f),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(0.5f))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Stop, null, tint = Color.Red)
                Spacer(Modifier.width(8.dp))
                Text("TERMINATE", color = Color.Red, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
        }
    }
}



data class Detection(
    val boundingBox: RectF,
    val confidence: Float,
    val classIndex: String
)

fun saveFrameForServer(context: Context, bitmap: Bitmap): File {
    // 1. Create a temporary file
    val file = File(context.cacheDir, "auto_scan.jpg")
    val outStream = FileOutputStream(file)

    // 2. Compress the live frame directly to an 80% JPEG
    // The live frame is already small (usually 640x480), so it will upload instantly!
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outStream)

    outStream.flush()
    outStream.close()
    return file
}

// 1. Shrink the image so it uploads instantly
fun compressImageForServer(originalFile: File): File {
    val bitmap = BitmapFactory.decodeFile(originalFile.absolutePath)

    val maxWidth = 640 // Match YOLO's native resolution
    val scale = maxWidth.toFloat() / bitmap.width.toFloat()
    val maxHeight = (bitmap.height * scale).toInt()

    val scaledBitmap = Bitmap.createScaledBitmap(bitmap, maxWidth, maxHeight, true)

    val compressedFile = File(originalFile.parent, "fast_scan.jpg")
    val outStream = FileOutputStream(compressedFile)
    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outStream)

    outStream.flush()
    outStream.close()
    return compressedFile
}

// 2. Send it to Render and parse the JSON
fun uploadImageToServer(imageFile: File, onResult: (String?, Float?) -> Unit) {
    val client = OkHttpClient.Builder()
        .connectTimeout(40, TimeUnit.SECONDS) // Time to connect
        .writeTimeout(40, TimeUnit.SECONDS)   // Time to upload the photo
        .readTimeout(40, TimeUnit.SECONDS)    // Time to wait for the AI's answer
        .build()

    val requestBody = MultipartBody.Builder()
        .setType(MultipartBody.FORM)
        .addFormDataPart(
            "file",
            imageFile.name,
            imageFile.asRequestBody("image/jpeg".toMediaTypeOrNull())
        )
        .build()

    // ⚠️ Ensure your actual URL is here
    val request = Request.Builder()
        .url("https://objectdetection-system-online.onrender.com/analyze-food")
        .post(requestBody)
        .build()

    client.newCall(request).enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            Log.e("CloudAI", "NETWORK FAILURE: ${e.message}")
            e.printStackTrace()
            onResult(null, null)
        }

        override fun onResponse(call: Call, response: Response) {
            response.body?.let { responseBody ->
                try {
                    val jsonString = responseBody.string()
                    // THIS IS THE WIRETAP:
                    Log.e("CloudAI", "RAW SERVER RESPONSE: $jsonString")

                    val jsonObject = JSONObject(jsonString)

                    if (jsonObject.getString("status") == "success") {
                        val product = jsonObject.getString("product")
                        val confidence = jsonObject.getDouble("confidence").toFloat()

                        Log.e("CloudAI", "SUCCESS PARSED - Product: $product, Conf: $confidence")
                        onResult(product, confidence)
                    } else {
                        Log.e("CloudAI", "SERVER RETURNED ERROR STATUS")
                        onResult(null, null)
                    }
                } catch (e: Exception) {
                    Log.e("CloudAI", "JSON PARSING FAILED: ${e.message}")
                    e.printStackTrace()
                    onResult(null, null)
                }
            } ?: run {
                Log.e("CloudAI", "RESPONSE BODY WAS NULL")
                onResult(null, null)
            }
        }
    })
}

