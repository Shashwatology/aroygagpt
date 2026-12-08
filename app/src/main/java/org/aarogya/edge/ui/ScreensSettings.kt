package org.aarogya.edge.ui

import android.app.ActivityManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.aarogya.edge.*
import java.util.Locale

@Composable
fun MoreHubScreen(vm: AppModel, onNavigate: (AppScreen) -> Unit) {
    val l = vm.language
    val items = listOf(
        Triple(AppScreen.HISTORY, LineGlyph.HISTORY, l.t("Private conversation history", "निजी बातचीत इतिहास", "खाजगी संवाद इतिहास")),
        Triple(AppScreen.MODELS, LineGlyph.MODEL, l.t("On-device AI models", "डिवाइस पर AI मॉडल", "उपकरणावरील AI मॉडेल")),
        Triple(AppScreen.LANGUAGE_SETTINGS, LineGlyph.LANGUAGE, l.t("Language & speech", "भाषा और आवाज़", "भाषा आणि आवाज")),
        Triple(AppScreen.PRIVACY_CENTRE, LineGlyph.SHIELD, l.t("Privacy centre", "गोपनीयता केंद्र", "गोपनीयता केंद्र")),
        Triple(AppScreen.ACCESSIBILITY, LineGlyph.ACCESSIBILITY, l.t("Accessibility & reading", "सुगम्यता और पठन", "सुलभता आणि वाचन")),
        Triple(AppScreen.ONBOARDING, LineGlyph.LEAF, l.t("Welcome & language setup", "स्वागत और भाषा सेटअप", "स्वागत आणि भाषा सेटअप")),
        Triple(AppScreen.ABOUT, LineGlyph.INFO, l.t("About & medical limitations", "जानकारी और चिकित्सा सीमाएँ", "माहिती आणि वैद्यकीय मर्यादा")),
    )
    ScreenColumn {
        EditorialHeading(l.t("Settings & tools", "सेटिंग्स और टूल", "सेटिंग्ज आणि साधने"))
        items.forEach { (screen, glyph, title) ->
            QuietPanel(modifier = Modifier.clickable { onNavigate(screen) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AarogyaLineIcon(glyph, LocalAarogyaColors.current.forest, 22.dp)
                    Text(title, style = MaterialTheme.typography.titleMedium, color = LocalAarogyaColors.current.ink, modifier = Modifier.weight(1f))
                    Text("›", style = MaterialTheme.typography.titleLarge, color = LocalAarogyaColors.current.muted)
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: AppModel) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    ScreenColumn {
        EditorialHeading(l.t("Private history", "निजी इतिहास", "खाजगी इतिहास"))
        QuietPanel {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(l.t("Save conversation locally", "बातचीत डिवाइस पर सहेजें", "संवाद उपकरणावर जतन करा"), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text(
                        l.t("Off by default. When enabled, history is encrypted with Android Keystore AES-256-GCM.", "डिफ़ॉल्ट रूप से बंद। चालू करने पर इतिहास Android Keystore से एन्क्रिप्ट होता है।", "मुळात बंद. सुरू केल्यास इतिहास Android Keystore ने कूटबद्ध केला जातो."),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                    )
                }
                Switch(checked = vm.historyEnabled, onCheckedChange = vm::setHistoryOptIn)
            }
            if (vm.savedHistory.isNotEmpty()) {
                TextButton(enabled = !vm.busy, onClick = vm::clearHistory) {
                    Text(l.t("Clear saved history", "सहेजा इतिहास साफ़ करें", "जतन इतिहास पुसा"))
                }
            }
        }
        if (vm.savedHistory.isEmpty()) {
            QuietPanel(containerColor = c.parchment) {
                Text(
                    if (vm.historyEnabled) l.t("No conversations saved yet.", "अभी कोई बातचीत सहेजी नहीं गई है।", "अद्याप कोणताही संवाद जतन झालेला नाही.")
                    else l.t("Local history is turned off to protect privacy.", "गोपनीयता के लिए स्थानीय इतिहास बंद है।", "गोपनीयतेसाठी स्थानिक इतिहास बंद आहे."),
                    color = c.muted,
                )
            }
        } else {
            vm.savedHistory.asReversed().forEach { item ->
                QuietPanel {
                    SectionCaption(item.q)
                    if (item.title.isNotBlank()) Text(item.title, style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text(item.text, style = MaterialTheme.typography.bodyMedium, color = c.ink)
                    item.source?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.forest) }
                }
            }
        }

        EditorialHeading(l.t("Verified document timeline", "सत्यापित दस्तावेज़ समयरेखा", "पडताळलेल्या नोंदींची टाइमलाइन"))
        val comparisons = vm.unitComparisons
        if (comparisons.isNotEmpty()) {
            QuietPanel(containerColor = c.sageSoft, borderColor = c.forest) {
                SectionCaption(l.t("Matching-unit records (no extrapolation)", "समान इकाई तुलना (कोई पूर्वानुमान नहीं)", "समान एकक तुलना (अंदाज नाही)"))
                comparisons.forEach { (metricKey, pts) ->
                    HorizontalDivider(color = c.hairline)
                    Text(metricKey, style = MaterialTheme.typography.titleSmall, color = c.forest)
                    Text(pts.joinToString("  →  ") { it.value }, style = MaterialTheme.typography.bodyMedium, color = c.ink)
                }
            }
        }
        if (vm.verifiedRecords.isEmpty()) {
            QuietPanel(containerColor = c.parchment) {
                Text(
                    l.t("No user-verified documents saved yet. Confirm OCR text and tap Save to timeline.", "अभी कोई सत्यापित दस्तावेज़ सहेजा नहीं गया है।", "अद्याप कोणतेही पडताळलेले कागदपत्र जतन झालेले नाही."),
                    color = c.muted,
                )
            }
        } else {
            val fmt = remember { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()) }
            vm.verifiedRecords.forEach { rec ->
                QuietPanel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionCaption(fmt.format(java.util.Date(rec.timestampMs)))
                            Text(rec.title, style = MaterialTheme.typography.titleMedium, color = c.ink)
                        }
                        TextButton(onClick = { vm.deleteVerifiedRecord(rec.id) }) {
                            Text(l.t("Delete", "हटाएँ", "हटवा"))
                        }
                    }
                    if (rec.labRows.isNotEmpty()) {
                        rec.labRows.forEach { r ->
                            Text("${r.name}: ${r.value} ${r.unit} (${r.range})", style = MaterialTheme.typography.bodySmall, color = c.forest)
                        }
                    } else {
                        Text(rec.rawText.take(180), style = MaterialTheme.typography.bodySmall, color = c.muted)
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageSettingsScreen(vm: AppModel) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    val curated = remember { CuratedMultilingualProvider().status() }
    val bhashini = remember { BhashiniOnlineAdapter().status() }

    ScreenColumn {
        EditorialHeading(l.t("Language settings", "भाषा सेटिंग्स", "भाषा सेटिंग्ज"))
        Lang.entries.forEach { option ->
            val selected = vm.language == option
            QuietPanel(
                containerColor = if (selected) c.sageSoft else c.paper,
                borderColor = if (selected) c.forest else c.hairline,
                modifier = Modifier.clickable { vm.setLang(option) },
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(option.label, style = MaterialTheme.typography.titleLarge, color = c.ink)
                    if (selected) StatusPill(l.t("Active", "सक्रिय", "सक्रिय"), accent = true)
                }
            }
        }
        QuietPanel(containerColor = c.parchment) {
            Text(l.t("Translation & speech honesty", "अनुवाद और आवाज़ स्थिति", "भाषांतर आणि आवाज स्थिती"), style = MaterialTheme.typography.titleMedium, color = c.ink)
            Text("• ${curated.displayName}: ${l.t("Ready (EN, HI, MR)", "तैयार (EN, HI, MR)", "तयार (EN, HI, MR)")}", style = MaterialTheme.typography.bodySmall, color = c.ink)
            Text("• ${bhashini.displayName}: ${l.t("Disabled in offline build", "ऑफ़लाइन बिल्ड में बंद", "ऑफलाइन बिल्डमध्ये बंद")}", style = MaterialTheme.typography.bodySmall, color = c.muted)
            Text(
                "• IndicTrans2 (${IndicTrans2Spec.EN_TO_INDIC}): " + l.t("Future research, not yet ported to Android.", "भविष्य का शोध, अभी Android में पोर्ट नहीं।", "भविष्यातील संशोधन, अद्याप Android वर नाही."),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
            Text(
                l.t("Gujarati and Bengali are not shipped in this release because bundled OCR and clinical cards cover EN, HI and MR.", "गुजराती और बंगाली इस रिलीज़ में शामिल नहीं हैं।", "गुजराती आणि बंगाली या आवृत्तीत समाविष्ट नाहीत."),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }
}

@Composable
fun PrivacyCentreScreen(vm: AppModel) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    val ctx = LocalContext.current
    val internetDenied = remember {
        ctx.checkSelfPermission(android.Manifest.permission.INTERNET) == PackageManager.PERMISSION_DENIED
    }

    ScreenColumn {
        EditorialHeading(l.t("Privacy centre", "गोपनीयता केंद्र", "गोपनीयता केंद्र"))
        QuietPanel {
            Text(l.t("Verified device safeguards", "सत्यापित डिवाइस सुरक्षा", "पडताळलेली सुरक्षा वैशिष्ट्ये"), style = MaterialTheme.typography.titleLarge, color = c.ink)
            Text("• INTERNET permission: " + if (internetDenied) l.t("Removed", "हटाया गया", "काढलेली") else "Present", style = MaterialTheme.typography.bodyMedium, color = c.ink)
            Text("• Android backup: " + l.t("Disabled (allowBackup=false)", "बंद", "बंद"), style = MaterialTheme.typography.bodyMedium, color = c.ink)
            Text("• Screen capture: " + l.t("Blocked (FLAG_SECURE)", "ब्लॉक किया गया", "प्रतिबंधित"), style = MaterialTheme.typography.bodyMedium, color = c.ink)
            Text("• Encrypted note: " + if (vm.hasNote) l.t("Stored with Keystore AES-GCM", "Keystore AES-GCM से सहेजा", "Keystore ने जतन") else l.t("None stored", "कोई नहीं", "काहीही नाही"), style = MaterialTheme.typography.bodyMedium, color = c.ink)
        }
        QuietPanel(containerColor = c.alertBg, borderColor = c.alertBorder) {
            Text(l.t("Manage stored health data", "सहेजे गए स्वास्थ्य डेटा का प्रबंधन", "जतन केलेल्या आरोग्य माहितीचे व्यवस्थापन"), style = MaterialTheme.typography.titleMedium, color = c.alertInk)
            Button(
                enabled = !vm.busy,
                onClick = vm::deleteAllLocalData,
                colors = ButtonDefaults.buttonColors(containerColor = c.alertBorder, contentColor = c.onForest),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(l.t("Delete all local notes & history", "सभी स्थानीय नोट्स व इतिहास हटाएँ", "सर्व स्थानिक नोंदी व इतिहास हटवा"))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelsScreen(vm: AppModel) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    var target by rememberSaveable { mutableStateOf(ModelSpec.MEDICAL.name) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importModel(it, ModelSpec.valueOf(target)) }
    }

    ScreenColumn {
        EditorialHeading(l.t("On-device AI models", "डिवाइस पर AI मॉडल", "उपकरणावरील AI मॉडेल"))
        QuietPanel(containerColor = c.parchment) {
            SectionCaption(l.t("Active mode", "सक्रिय मोड", "सक्रिय पर्याय"))
            Text(vm.activeSpec?.display ?: l.t("Reference library (active)", "संदर्भ पुस्तकालय (सक्रिय)", "संदर्भ ग्रंथालय (सक्रिय)"), style = MaterialTheme.typography.titleLarge, color = c.ink)
            SectionCaption(
                l.t("Device", "डिवाइस", "उपकरण") + " · " +
                    String.format(Locale.ROOT, "%.1f GB RAM", vm.files.ram / 1e9) + " · " +
                    (Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown") + " · Android ${Build.VERSION.RELEASE}"
            )
        }
        ModelSpec.entries.forEach { spec ->
            QuietPanel {
                Text(spec.display, style = MaterialTheme.typography.titleLarge, color = c.ink)
                SectionCaption(String.format(Locale.ROOT, "%.2f GB", spec.bytes / 1e9) + " · SHA-256 " + spec.sha.take(10))
                if (!vm.files.supported(spec)) {
                    Text(
                        l.t("Advanced AI is unavailable on this device for this model tier.", "इस मॉडल स्तर के लिए इस डिवाइस पर उन्नत AI उपलब्ध नहीं है।", "या मॉडेलसाठी या उपकरणावर प्रगत AI उपलब्ध नाही."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.muted,
                    )
                } else if (vm.activeSpec == spec) {
                    StatusPill(l.t("Active & ready", "सक्रिय व तैयार", "सक्रिय व तयार"), accent = true)
                } else if (spec in vm.installed) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !vm.busy, onClick = { vm.useModel(spec) }, shape = RoundedCornerShape(10.dp)) {
                            Text(l.t("Load model", "मॉडल लोड करें", "मॉडेल लोड करा"))
                        }
                        TextButton(enabled = !vm.busy, onClick = { vm.removeModel(spec) }) {
                            Text(l.t("Remove file", "फ़ाइल हटाएँ", "फाइल हटवा"))
                        }
                    }
                } else {
                    OutlinedButton(
                        enabled = !vm.busy,
                        onClick = { target = spec.name; pick.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(l.t("Import verified .litertlm file", "सत्यापित .litertlm फ़ाइल चुनें", "पडताळलेली .litertlm फाइल निवडा"))
                    }
                }
            }
        }
        if (vm.activeSpec != null) {
            TextButton(enabled = !vm.busy, onClick = { vm.useModel(null) }) {
                Text(l.t("Switch back to reference library", "संदर्भ पुस्तकालय पर लौटें", "संदर्भ ग्रंथालयावर परत या"))
            }
        }
    }
}

@Composable
fun AccessibilitySettingsScreen(vm: AppModel, voice: OfflineVoice) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    ScreenColumn {
        EditorialHeading(l.t("Accessibility", "सुगम्यता", "सुलभता"))
        QuietPanel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.t("High-contrast surfaces", "उच्च-कंट्रास्ट रंग", "उच्च-कॉन्ट्रास्ट रंग"), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text(l.t("Stronger borders and dark ink contrast.", "गहरे रंग और स्पष्ट बॉर्डर।", "गडद मजकूर आणि स्पष्ट कडा."), style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
                Switch(checked = vm.highContrast, onCheckedChange = vm::setHighContrastMode)
            }
            HorizontalDivider(color = c.hairline)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.t("Comfortable reading size", "बड़ा पठन आकार", "मोठा वाचन आकार"), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text(l.t("Increases typography scale alongside Android system font scaling.", "सिस्टम फ़ॉन्ट के साथ पाठ को और स्पष्ट बनाता है।", "सिस्टम फॉन्टसोबत अक्षरे अधिक स्पष्ट करते."), style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
                Switch(checked = vm.largeReadingText, onCheckedChange = vm::setLargeReadingMode)
            }
            HorizontalDivider(color = c.hairline)
            OutlinedButton(
                onClick = {
                    val sample = l.t("Aarogya Edge offline read aloud check.", "आरोग्य एज ऑफ़लाइन वाचन परीक्षण।", "आरोग्य एज ऑफलाइन वाचन चाचणी.")
                    if (!voice.speak(sample, l)) {
                        vm.tell(l.t("No installed offline voice found for this language.", "इस भाषा के लिए ऑफ़लाइन आवाज़ नहीं मिली।", "या भाषेसाठी ऑफलाइन आवाज सापडला नाही."))
                    }
                },
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(l.t("Test offline voice output", "ऑफ़लाइन आवाज़ जाँचें", "ऑफलाइन आवाज तपासा"))
            }
        }
    }
}

@Composable
fun AboutScreen(vm: AppModel) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    ScreenColumn {
        EditorialHeading(l.t("About & limitations", "जानकारी और सीमाएँ", "माहिती आणि मर्यादा"))
        QuietPanel {
            Text("Aarogya Edge · v0.6.0-alpha", style = MaterialTheme.typography.titleLarge, color = c.ink)
            Text(
                l.t(
                    "This application is an offline health education and medical document reading prototype. It is not a certified medical device and cannot diagnose conditions, interpret radiology scans, or prescribe medications.",
                    "यह ऐप केवल ऑफ़लाइन स्वास्थ्य शिक्षा और दस्तावेज़ समझने का प्रोटोटाइप है। यह रोग निदान, एक्स-रे व्याख्या या दवा सुझाने के लिए नहीं है।",
                    "हे ॲप केवळ ऑफलाइन आरोग्य शिक्षण आणि कागदपत्रे वाचण्यासाठीचे प्रोटोटाइप आहे. ते आजाराचे निदान किंवा औषधे सुचवण्यासाठी नाही."
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = c.ink,
            )
            SectionCaption("Sources: MedlinePlus (NLM) · India ERSS 112")
        }
        QuietPanel(containerColor = c.parchment) {
            StatusPill("Future Research · Not Active")
            Text(l.t("Future Care Monitor specification", "भविष्य देखभाल मॉनिटर विनिर्देश", "भविष्यातील केअर मॉनिटर आराखडा"), style = MaterialTheme.typography.titleMedium, color = c.ink)
            Text(
                l.t(
                    "Planned research (not active in this release) explores consent-based posture, motion, and longitudinal symptom logs. No camera-derived vital signs or clinical claims are implemented.",
                    "भविष्य का शोध (इस रिलीज़ में सक्रिय नहीं) सहमति-आधारित गति और लक्षण लॉग का अध्ययन करेगा।",
                    "भविष्यातील संशोधन (या आवृत्तीत सक्रिय नाही) संमती-आधारित हालचाली व लक्षणांच्या नोंदींचा अभ्यास करेल."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
            )
        }
    }
}
