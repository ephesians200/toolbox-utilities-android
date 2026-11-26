package com.toolbox.utilities.tools.ocr

import android.content.Intent
import android.graphics.Bitmap
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.components.InfoCard
import com.toolbox.utilities.util.FileUtils
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Business card OCR: ML Kit text recognition + heuristics to pull out contact fields. */
@Composable
fun BusinessCardScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var raw by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    fun analyze(b: Bitmap) {
        busy = true
        scope.launch {
            val res = runCatching { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(b, 0)).await() }.getOrNull()
            raw = res?.text ?: ""
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(raw)?.value ?: ""
            phone = Regex("(\\+?\\d[\\d\\s().-]{7,}\\d)").findAll(raw).map { it.value.trim() }.firstOrNull() ?: ""
            website = Regex("(https?://)?(www\\.)?[A-Za-z0-9-]+\\.[A-Za-z]{2,}(/\\S*)?").findAll(raw).map { it.value }.firstOrNull { !it.contains("@") } ?: ""
            val titleWords = listOf("manager", "director", "ceo", "cto", "cfo", "engineer", "developer", "designer", "consultant", "founder", "president", "officer", "head", "lead", "sales", "marketing", "partner", "analyst", "specialist")
            title = lines.firstOrNull { l -> titleWords.any { l.lowercase().contains(it) } } ?: ""
            val companyWords = listOf("ltd", "llc", "inc", "gmbh", "corp", "co.", "company", "group", "studio", "agency", "limited", "plc", "solutions", "technologies", "labs")
            company = lines.firstOrNull { l -> companyWords.any { l.lowercase().contains(it) } } ?: ""
            address = lines.firstOrNull { l -> Regex("\\d+\\s+\\w+.*(street|st\\.|road|rd\\.|avenue|ave|lane|drive|dr\\.|suite|floor|box)", RegexOption.IGNORE_CASE).containsMatchIn(l) } ?: ""
            name = lines.firstOrNull { l ->
                l != title && l != company && l != address && !l.contains("@") && !Regex("\\d").containsMatchIn(l) &&
                    l.split(" ").size in 2..4 && l.split(" ").all { w -> w.firstOrNull()?.isUpperCase() == true }
            } ?: (lines.firstOrNull { !Regex("[\\d@]").containsMatchIn(it) } ?: "")
            busy = false
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { val b = FileUtils.loadBitmap(context, it, 2048); bmp = b; analyze(b) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b -> b?.let { bmp = it; analyze(it) } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = "Scan business card", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { camera.launch(null) }, Modifier.weight(1f), shape = RoundedCornerShape(50)) { Text("Take photo") }
                FilledTonalButton(onClick = { picker.launch(arrayOf("image/*")) }, Modifier.weight(1f), shape = RoundedCornerShape(50)) { Text("From gallery") }
            }
            bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(MaterialTheme.shapes.medium)) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (bmp == null) InfoCard("Photograph a business card. Text is recognized on-device and split into name, company, phone, email and address – review, then save to your contacts.")
            if (raw.isNotEmpty() || bmp != null) {
                @Composable fun f(v: String, l: String, on: (String) -> Unit) = OutlinedTextField(v, on, label = { Text(l) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small)
                f(name, "Name") { name = it }; f(company, "Company") { company = it }; f(title, "Job title") { title = it }
                f(phone, "Phone") { phone = it }; f(email, "Email") { email = it }; f(website, "Website") { website = it }; f(address, "Address") { address = it }
                Button(onClick = {
                    val i = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                        type = ContactsContract.RawContacts.CONTENT_TYPE
                        putExtra(ContactsContract.Intents.Insert.NAME, name)
                        putExtra(ContactsContract.Intents.Insert.COMPANY, company)
                        putExtra(ContactsContract.Intents.Insert.JOB_TITLE, title)
                        putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                        putExtra(ContactsContract.Intents.Insert.EMAIL, email)
                        putExtra(ContactsContract.Intents.Insert.POSTAL, address)
                        putExtra(ContactsContract.Intents.Insert.NOTES, website)
                    }
                    context.startActivity(i)
                }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(50)) { Icon(Icons.Rounded.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Save to contacts") }
                if (raw.isNotEmpty()) Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) { Text("Recognized text", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); Text(raw, style = MaterialTheme.typography.bodySmall) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
