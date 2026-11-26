package com.toolbox.utilities.tools.mlkit

import com.google.mlkit.nl.entityextraction.EntityExtraction
import com.google.mlkit.nl.entityextraction.EntityExtractionParams
import com.google.mlkit.nl.entityextraction.EntityExtractorOptions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.smartreply.SmartReply
import com.google.mlkit.nl.smartreply.TextMessage
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.tasks.await

object MlKitTools {

    private val languages = listOf("English", "Spanish", "French", "German", "Portuguese", "Italian", "Chinese", "Japanese", "Korean", "Arabic", "Hindi", "Russian")
    private fun code(name: String): String = when (name) {
        "English" -> TranslateLanguage.ENGLISH; "Spanish" -> TranslateLanguage.SPANISH; "French" -> TranslateLanguage.FRENCH
        "German" -> TranslateLanguage.GERMAN; "Portuguese" -> TranslateLanguage.PORTUGUESE; "Italian" -> TranslateLanguage.ITALIAN
        "Chinese" -> TranslateLanguage.CHINESE; "Japanese" -> TranslateLanguage.JAPANESE; "Korean" -> TranslateLanguage.KOREAN
        "Arabic" -> TranslateLanguage.ARABIC; "Hindi" -> TranslateLanguage.HINDI; "Russian" -> TranslateLanguage.RUSSIAN
        else -> TranslateLanguage.ENGLISH
    }

    val specs: List<ToolSpec> = listOf(

        ToolSpec("ml_labels", listOf(ToolInput.Files("img", "Photo", Mime.IMAGES)), "Label image") { ctx, p, _ ->
            val bmp = FileUtils.loadBitmap(ctx, p.file("img"), 1200)
            val labels = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(bmp, 0)).await()
            if (labels.isEmpty()) fail("Nothing recognizable found")
            ToolResult.Text(labels.sortedByDescending { it.confidence }.joinToString("\n") { "${it.text} — ${(it.confidence * 100).toInt()}%" }, "Labels")
        },

        ToolSpec("ml_objects", listOf(ToolInput.Files("img", "Photo", Mime.IMAGES)), "Detect objects") { ctx, p, _ ->
            val bmp = FileUtils.loadBitmap(ctx, p.file("img"), 1200)
            val options = ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE).enableMultipleObjects().enableClassification().build()
            val objects = ObjectDetection.getClient(options).process(InputImage.fromBitmap(bmp, 0)).await()
            if (objects.isEmpty()) fail("No objects detected")
            ToolResult.Text(objects.mapIndexed { i, o ->
                val label = o.labels.maxByOrNull { it.confidence }?.text ?: "Object"
                "${i + 1}. $label  (box: ${o.boundingBox})"
            }.joinToString("\n"), "${objects.size} object(s) found")
        },

        ToolSpec("ml_faces", listOf(ToolInput.Files("img", "Photo", Mime.IMAGES)), "Detect faces") { ctx, p, _ ->
            val bmp = FileUtils.loadBitmap(ctx, p.file("img"), 1200)
            val options = FaceDetectorOptions.Builder()
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .build()
            val faces = FaceDetection.getClient(options).process(InputImage.fromBitmap(bmp, 0)).await()
            if (faces.isEmpty()) fail("No faces found")
            val lines = faces.mapIndexed { i, f ->
                val smile = f.smilingProbability?.let { "smiling ${(it * 100).toInt()}%" } ?: "smile: n/a"
                val leftEye = f.leftEyeOpenProbability?.let { "left eye open ${(it * 100).toInt()}%" } ?: ""
                "Face ${i + 1}: $smile  $leftEye"
            }
            ToolResult.Text(lines.joinToString("\n"), "${faces.size} face(s) found")
        },

        ToolSpec("ml_langid", listOf(ToolInput.Text("text", "Text", multiline = true)), "Detect language") { _, p, _ ->
            val text = p.text("text").ifBlank { fail("Enter some text first") }
            val langCode = LanguageIdentification.getClient().identifyLanguage(text).await()
            val name = languages.firstOrNull { code(it) == langCode } ?: langCode
            ToolResult.Text(if (langCode == "und") "Could not determine the language" else "Detected language: $name ($langCode)", "Result")
        },

        ToolSpec("ml_translate", listOf(
            ToolInput.Text("text", "Text", multiline = true),
            ToolInput.Choice("from", "From", languages),
            ToolInput.Choice("to", "To", languages, default = "Spanish"),
        ), "Translate", note = "The first translation between a language pair downloads a small on-device model.") { _, p, _ ->
            val text = p.text("text").ifBlank { fail("Enter some text first") }
            val options = TranslatorOptions.Builder().setSourceLanguage(code(p.text("from", "English"))).setTargetLanguage(code(p.text("to", "Spanish"))).build()
            val translator = Translation.getClient(options)
            try {
                translator.downloadModelIfNeeded().await()
                val result = translator.translate(text).await()
                ToolResult.Text(result, "Translation")
            } finally { translator.close() }
        },

        ToolSpec("ml_entities", listOf(ToolInput.Text("text", "Text", multiline = true)), "Extract entities") { _, p, _ ->
            val text = p.text("text").ifBlank { fail("Enter some text first") }
            val extractor = EntityExtraction.getClient(EntityExtractorOptions.Builder(EntityExtractorOptions.ENGLISH).build())
            extractor.downloadModelIfNeeded().await()
            val annotations = extractor.annotate(EntityExtractionParams.Builder(text).build()).await()
            if (annotations.isEmpty()) return@ToolSpec ToolResult.Text("No entities found", "Entities")
            val lines = annotations.flatMap { a -> a.entities.map { e -> "${e.type}: \"${text.substring(a.start, a.end)}\"" } }
            ToolResult.Text(lines.distinct().joinToString("\n").ifBlank { "No entities found" }, "Entities")
        },

        ToolSpec("ml_smart_reply", listOf(ToolInput.Text("message", "Message you received", multiline = true)), "Suggest replies") { _, p, _ ->
            val msg = p.text("message").ifBlank { fail("Enter a message first") }
            val conversation = listOf(TextMessage.createForRemoteUser(msg, System.currentTimeMillis(), "them"))
            val result = SmartReply.getClient().suggestReplies(conversation).await()
            val suggestions = result.suggestions
            if (suggestions.isEmpty()) fail("No suggestions for this message")
            ToolResult.Text(suggestions.joinToString("\n") { "• ${it.text}" }, "Suggested replies")
        },
    )
}
