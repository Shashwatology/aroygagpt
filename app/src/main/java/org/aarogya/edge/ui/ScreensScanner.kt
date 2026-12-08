package org.aarogya.edge.ui

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.aarogya.edge.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    vm: AppModel,
    voice: OfflineVoice? = null,
    onScanned: () -> Unit,
    onOpenDetail: () -> Unit,
    onAskTerm: () -> Unit,
) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    var liveLens by remember { mutableStateOf(false) }
    var capturePhoto by remember { mutableStateOf(false) }
    var lensMode by remember { mutableStateOf(true) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.read(it); onScanned() }
    }
    val denied = l.t(
        "Camera permission was not granted. You can still choose a saved photo or PDF.",
        "कैमरा अनुमति नहीं मिली। आप सहेजी गई फ़ोटो या PDF चुन सकते हैं।",
        "कॅमेरा परवानगी मिळाली नाही. तुम्ही जतन केलेला फोटो किंवा PDF निवडू शकता."
    )
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            if (lensMode) liveLens = true else capturePhoto = true
        } else {
            vm.tell(denied)
        }
    }

    ScreenColumn {
        EditorialHeading(l.t("Aarogya Lens & Scanner", "आरोग्य लेंस और स्कैनर", "आरोग्य लेन्स आणि स्कॅनर"))
        Text(
            l.t(
                "Point the camera at a medical report to inspect recognized text live, or import a photo, PDF, or video offline.",
                "रिपोर्ट पर कैमरा रखकर शब्दों को तुरंत देखें, या फ़ोटो, PDF या वीडियो ऑफ़लाइन चुनें।",
                "अहवालावर कॅमेरा धरून मजकूर थेट तपासा, किंवा फोटो, PDF किंवा व्हिडिओ ऑफलाइन निवडा."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
        )

        if (liveLens) {
            QuietPanel {
                AarogyaLensPane(
                    vm = vm,
                    voice = voice,
                    onFreezeToVerify = { text ->
                        liveLens = false
                        vm.loadFromLens(text)
                        onScanned()
                    },
                    onAskTerm = { picked ->
                        liveLens = false
                        vm.loadFromLens(picked)
                        vm.ask(picked, scanContext = picked)
                        onAskTerm()
                    },
                    onClose = { liveLens = false },
                    onCameraError = {
                        liveLens = false
                        vm.tell(denied)
                    },
                )
            }
        } else if (capturePhoto) {
            QuietPanel {
                Capture(
                    lang = l,
                    onImage = { file ->
                        capturePhoto = false
                        vm.read(Uri.fromFile(file), file)
                        onScanned()
                    },
                    onClose = { capturePhoto = false },
                    onError = {
                        capturePhoto = false
                        vm.tell(denied)
                    },
                )
            }
        } else {
            QuietPanel {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        enabled = !vm.busy,
                        onClick = { lensMode = true; permission.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Open Aarogya Lens", "आरोग्य लेंस खोलें", "आरोग्य लेन्स उघडा"))
                    }
                    OutlinedButton(
                        enabled = !vm.busy,
                        onClick = { pick.launch(arrayOf("image/*", "application/pdf", "video/*")) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Choose file / PDF", "फ़ाइल / PDF चुनें", "फाइल / PDF निवडा"))
                    }
                    OutlinedButton(
                        enabled = !vm.busy,
                        onClick = { lensMode = false; permission.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Single photo", "फ़ोटो लें", "फोटो घ्या"))
                    }
                }
                Text(
                    l.t("PDFs read up to 6 pages and videos sample 3 frames to keep memory bounded.", "मेमोरी सुरक्षित रखने के लिए PDF के पहले 6 पृष्ठ और वीडियो के 3 फ़्रेम पढ़े जाते हैं।", "मेमरी मर्यादित ठेवण्यासाठी PDF ची पहिली 6 पाने आणि व्हिडिओच्या 3 फ्रेम वाचल्या जातात."),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }
        }

        if (vm.scan != null || vm.transcription.isNotEmpty()) {
            QuietPanel(containerColor = c.sageSoft) {
                Text(
                    l.t("Document text ready for review", "पढ़ा गया पाठ समीक्षा के लिए तैयार है", "वाचलेला मजकूर तपासणीसाठी तयार आहे"),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onScanned, shape = RoundedCornerShape(10.dp)) {
                        Text(l.t("Review OCR text", "पाठ जाँचें", "मजकूर तपासा"))
                    }
                    if (vm.confirmed) {
                        OutlinedButton(onClick = onOpenDetail, shape = RoundedCornerShape(10.dp)) {
                            Text(l.t("Document detail", "दस्तावेज़ विवरण", "कागदपत्र तपशील"))
                        }
                    }
                }
            }
        }

        if (vm.hasNote) {
            QuietPanel(containerColor = c.parchment) {
                SectionCaption(l.t("Encrypted note saved on device", "डिवाइस पर सहेजा एन्क्रिप्टेड नोट", "उपकरणावर जतन केलेली कूटबद्ध नोंद"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !vm.busy, onClick = { vm.loadNote(); onOpenDetail() }, shape = RoundedCornerShape(10.dp)) {
                        Text(l.t("Open saved note", "सहेजा नोट खोलें", "नोंद उघडा"))
                    }
                    TextButton(enabled = !vm.busy, onClick = vm::deleteNote) {
                        Text(l.t("Delete note", "नोट हटाएँ", "नोंद पुसा"))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OcrVerifyScreen(
    vm: AppModel,
    onAskText: () -> Unit,
    onOpenDetail: () -> Unit,
    onBackToScan: () -> Unit,
) {
    val l = vm.language
    val c = LocalAarogyaColors.current

    ScreenColumn {
        EditorialHeading(l.t("Verify extracted text", "निकाले गए पाठ की जाँच करें", "काढलेला मजकूर तपासा"))
        vm.scan?.let { s ->
            val scope = if (s.total == null) l.t("Video frames sampled", "देखे गए वीडियो फ़्रेम", "तपासलेल्या व्हिडिओ फ्रेम")
            else l.t("Pages read", "पढ़े गए पृष्ठ", "वाचलेली पाने")
            StatusPill(scope + " · " + s.processed + (s.total?.let { " / $it" } ?: ""))
            s.quality?.takeIf { !it.usableForOcr }?.let { q ->
                QuietPanel(containerColor = c.warnBg) {
                    Text(q.guidance(l), style = MaterialTheme.typography.bodySmall, color = c.ink)
                }
            }
        }

        if (vm.scan == null && vm.transcription.isEmpty()) {
            QuietPanel(containerColor = c.parchment) {
                Text(
                    l.t("No scanned document is loaded right now.", "अभी कोई स्कैन किया गया दस्तावेज़ नहीं खुला है।", "सध्या कोणतेही स्कॅन केलेले कागदपत्र उघडे नाही."),
                    color = c.muted,
                )
                Button(onClick = onBackToScan, shape = RoundedCornerShape(10.dp)) {
                    Text(l.t("Go to scanner", "स्कैनर पर जाएँ", "स्कॅनरवर जा"))
                }
            }
            return@ScreenColumn
        }

        QuietPanel {
            OutlinedTextField(
                value = vm.transcription,
                onValueChange = vm::editText,
                label = { Text(l.t("Review and correct text", "पाठ जाँचें और सुधारें", "मजकूर तपासा व दुरुस्त करा")) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 5,
                maxLines = 14,
                enabled = !vm.busy,
            )
            if (vm.transcription.isBlank()) {
                Text(
                    l.t("No readable text was found. Try a clearer photo.", "पढ़ने योग्य पाठ नहीं मिला। साफ़ फ़ोटो आज़माएँ।", "वाचता येईल असा मजकूर सापडला नाही. स्पष्ट फोटो घ्या."),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }
            Text(
                l.t(
                    "Handwritten prescriptions and unclear numbers should always be checked against the original paper or with a pharmacist.",
                    "हस्तलिखित पर्चा और अस्पष्ट अंक हमेशा मूल कागज़ या फार्मासिस्ट से मिलाएँ।",
                    "हाताने लिहिलेली चिठ्ठी आणि अस्पष्ट आकडे नेहमी मूळ कागदपत्र किंवा फार्मासिस्टशी तपासा."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!vm.confirmed) {
                    Button(
                        enabled = vm.transcription.isNotBlank() && !vm.busy,
                        onClick = { vm.confirm(); onOpenDetail() },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Confirm verified text", "जाँचे गए पाठ की पुष्टि करें", "तपासलेला मजकूर निश्चित करा"))
                    }
                } else {
                    Button(
                        enabled = !vm.busy,
                        onClick = { vm.ask(vm.transcription, scanContext = vm.transcription); onAskText() },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Ask about text", "पाठ के बारे में पूछें", "मजकुराविषयी विचारा"))
                    }
                    OutlinedButton(onClick = onOpenDetail, shape = RoundedCornerShape(10.dp)) {
                        Text(l.t("View structured detail", "संरचित विवरण देखें", "तपशील पाहा"))
                    }
                }
                TextButton(enabled = !vm.busy, onClick = { vm.forgetScan(); onBackToScan() }) {
                    Text(l.t("Clear scan", "स्कैन हटाएँ", "स्कॅन पुसा"))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentDetailScreen(vm: AppModel, onAskText: () -> Unit, onBackToVerify: () -> Unit) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    val rows = remember(vm.transcription) { LabParser.extract(vm.transcription) }
    val sections = remember(vm.transcription) { DocumentSections.extract(vm.transcription) }

    ScreenColumn {
        EditorialHeading(l.t("Document details", "दस्तावेज़ विवरण", "कागदपत्र तपशील"))

        if (vm.transcription.isBlank()) {
            QuietPanel(containerColor = c.parchment) {
                Text(l.t("No document text available.", "कोई दस्तावेज़ पाठ उपलब्ध नहीं है।", "कोणताही कागदपत्र मजकूर उपलब्ध नाही."), color = c.muted)
            }
            return@ScreenColumn
        }

        if (!vm.confirmed) {
            QuietPanel(containerColor = c.warnBg) {
                Text(
                    l.t("Please verify the OCR text before trusting extracted rows.", "निकाली गई जानकारी उपयोग करने से पहले OCR पाठ की पुष्टि करें।", "काढलेली माहिती वापरण्यापूर्वी OCR मजकुराची खात्री करा."),
                    color = c.ink,
                )
                Button(onClick = onBackToVerify, shape = RoundedCornerShape(10.dp)) {
                    Text(l.t("Verify OCR text", "OCR पाठ जाँचें", "OCR मजकूर तपासा"))
                }
            }
        }

        if (rows.isNotEmpty()) {
            QuietPanel {
                Text(
                    l.t("Printed lab observations", "मुद्रित लैब मान", "छापील प्रयोगशाळा नोंदी"),
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink,
                )
                Text(
                    l.t("Test · observed value · unit · printed reference range", "जाँच · परिणाम · इकाई · मुद्रित सीमा", "तपासणी · निकाल · एकक · छापील मर्यादा"),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.muted,
                )
                rows.forEach { r ->
                    HorizontalDivider(color = c.hairline)
                    Text("${r.name}  ·  ${r.value} ${r.unit}  ·  ${r.range}", style = MaterialTheme.typography.bodyLarge, color = c.ink)
                }
                vm.topics.firstOrNull { it.id == "labs" }?.let { labsTopic ->
                    HorizontalDivider(color = c.hairline)
                    Text(labsTopic.body(l), style = MaterialTheme.typography.bodyMedium, color = c.muted)
                    SelectionContainer { Text(labsTopic.url, style = MaterialTheme.typography.bodySmall, color = c.forest) }
                }
            }
        } else {
            QuietPanel(containerColor = c.parchment) {
                Text(
                    l.t(
                        "No complete lab rows (name, value, unit, and printed range) matched automatically. Unmatched fields are never guessed.",
                        "पूर्ण लैब पंक्तियाँ (नाम, मान, इकाई और मुद्रित सीमा) स्वतः नहीं मिलीं। अधूरे मान अनुमान से नहीं जोड़े जाते।",
                        "पूर्ण प्रयोगशाळा ओळी (नाव, मूल्य, एकक आणि छापील मर्यादा) आपोआप आढळल्या नाहीत. अपूर्ण नोंदींचा अंदाज लावला जात नाही."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.muted,
                )
            }
        }

        if (sections.isNotEmpty()) {
            QuietPanel {
                Text(l.t("Document sections", "दस्तावेज़ खंड", "कागदपत्रातील विभाग"), style = MaterialTheme.typography.titleLarge, color = c.ink)
                sections.forEach { sec ->
                    Text(sec.heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.forest)
                    sec.lines.forEach { line -> Text("• $line", style = MaterialTheme.typography.bodyMedium, color = c.ink) }
                }
            }
        }

        QuietPanel {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = vm.confirmed && !vm.busy,
                    onClick = { vm.ask(vm.transcription, scanContext = vm.transcription); onAskText() },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(l.t("Explain with library", "पुस्तकालय से समझें", "ग्रंथालयाद्वारे समजून घ्या"))
                }
                OutlinedButton(enabled = vm.confirmed && !vm.busy, onClick = vm::saveNote, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        if (vm.hasNote) l.t("Replace encrypted note", "एन्क्रिप्टेड नोट बदलें", "कूटबद्ध नोंद बदला")
                        else l.t("Save encrypted note", "एन्क्रिप्टेड नोट सहेजें", "कूटबद्ध नोंद जतन करा")
                    )
                }
                OutlinedButton(
                    enabled = vm.confirmed && !vm.busy,
                    onClick = { vm.saveVerifiedRecord() },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(l.t("Save to timeline", "समयरेखा में सहेजें", "टाइमलाइनमध्ये जतन करा"))
                }
                if (vm.activeSpec == ModelSpec.MEDICAL && vm.scan?.image != null) {
                    TextButton(enabled = !vm.busy, onClick = vm::classifyPage) {
                        Text(l.t("Research page tag", "शोध पृष्ठ टैग", "संशोधन पान टॅग") + vm.pageType?.let { " · $it" }.orEmpty())
                    }
                }
            }
        }
    }
}
