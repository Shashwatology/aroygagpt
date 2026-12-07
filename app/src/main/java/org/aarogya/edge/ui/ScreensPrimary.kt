package org.aarogya.edge.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.aarogya.edge.*

enum class AppScreen {
    ONBOARDING,
    HOME,
    CONVERSATION,
    SCANNER,
    OCR_VERIFY,
    DOCUMENT_DETAIL,
    LIBRARY,
    HISTORY,
    LANGUAGE_SETTINGS,
    PRIVACY_CENTRE,
    MODELS,
    ACCESSIBILITY,
    ABOUT,
    MORE_HUB,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(vm: AppModel, onDone: () -> Unit) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    ScreenColumn {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(l.t("Offline-first · Private", "ऑफ़लाइन · निजी", "ऑफलाइन · खाजगी"), accent = true)
                EditorialHeading(l.t("Choose your language", "अपनी भाषा चुनें", "तुमची भाषा निवडा"))
            }
            BotanicalAccent()
        }
        Text(
            l.t(
                "Aarogya Edge helps you explore verified health topics and read medical reports on your phone, even without internet access.",
                "आरोग्य एज बिना इंटरनेट के भी आपके फ़ोन पर विश्वसनीय स्वास्थ्य जानकारी और मेडिकल रिपोर्ट समझने में मदद करता है।",
                "आरोग्य एज इंटरनेटशिवायही तुमच्या फोनवर विश्वासार्ह आरोग्य माहिती आणि वैद्यकीय अहवाल समजून घेण्यास मदत करते."
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = c.muted,
        )
        Lang.entries.forEach { option ->
            val selected = vm.language == option
            QuietPanel(
                containerColor = if (selected) c.sageSoft else c.paper,
                borderColor = if (selected) c.forest else c.hairline,
                modifier = Modifier.clickable { vm.setLang(option) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(option.label, style = MaterialTheme.typography.titleLarge, color = c.ink)
                        Text(
                            option.t(
                                "English reference library and report reading",
                                "हिन्दी स्वास्थ्य संदर्भ और रिपोर्ट वाचन",
                                "मराठी आरोग्य संदर्भ आणि अहवाल वाचन",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.muted,
                        )
                    }
                    if (selected) StatusPill(option.t("Selected", "चयनित", "निवडलेली"), accent = true)
                }
            }
        }
        QuietPanel(containerColor = c.parchment) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AarogyaLineIcon(LineGlyph.SHIELD, c.forest, 22.dp)
                Text(
                    l.t("No account required. No data leaves this device.", "कोई खाता नहीं। आपका डेटा इस फ़ोन से बाहर नहीं जाता।", "खाते आवश्यक नाही. माहिती या उपकरणाबाहेर जात नाही."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink,
                )
            }
        }
        Button(
            onClick = { vm.completeOnboarding(); onDone() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(l.t("Continue to Aarogya", "आरोग्य पर आगे बढ़ें", "आरोग्यवर पुढे जा"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: AppModel, onNavigate: (AppScreen) -> Unit) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    ScreenColumn {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionCaption(
                    vm.activeSpec?.display ?: l.t("Offline health companion", "ऑफ़लाइन स्वास्थ्य साथी", "ऑफलाइन आरोग्य साथी")
                )
                EditorialHeading(
                    l.t("Quiet, reliable health guidance.", "शांत, विश्वसनीय स्वास्थ्य मार्गदर्शन।", "शांत आणि विश्वासार्ह आरोग्य मार्गदर्शन.")
                )
            }
            BotanicalAccent()
        }

        // Language-first selector always accessible with zero horizontal clipping
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Lang.entries.forEach { option ->
                val selected = vm.language == option
                OutlinedButton(
                    onClick = { vm.setLang(option) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (selected) c.forest else c.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (selected) c.sageSoft else c.paper,
                        contentColor = c.ink,
                    ),
                ) {
                    Text(option.label)
                }
            }
            if (!vm.onboardingSeen) {
                TextButton(onClick = { onNavigate(AppScreen.ONBOARDING) }) {
                    Text(l.t("Setup guide", "शुरुआती गाइड", "मार्गदर्शक"))
                }
            }
        }

        // Primary ask entry directly available on Home
        QuietPanel(containerColor = c.paper) {
            Text(
                l.t("Ask a health question", "स्वास्थ्य से जुड़ा सवाल पूछें", "आरोग्याविषयी प्रश्न विचारा"),
                style = MaterialTheme.typography.titleMedium,
                color = c.ink,
            )
            OutlinedTextField(
                value = vm.draft,
                onValueChange = { vm.draft = it.take(1500) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(l.t("Your question", "आपका सवाल", "तुमचा प्रश्न")) },
                placeholder = { Text(l.t("What is a reference range?", "संदर्भ सीमा क्या है?", "संदर्भ मर्यादा म्हणजे काय?")) },
                maxLines = 4,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        vm.ask()
                        onNavigate(AppScreen.CONVERSATION)
                    },
                    modifier = Modifier.testTag("submit-question"),
                    enabled = vm.draft.isNotBlank() && !vm.busy,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(l.t("Ask", "पूछें", "विचारा"))
                }
                OutlinedButton(
                    onClick = { onNavigate(AppScreen.CONVERSATION) },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        if (vm.turns.isEmpty()) l.t("Open conversation", "बातचीत खोलें", "संवाद उघडा")
                        else l.t("Conversation (${vm.turns.size})", "बातचीत (${vm.turns.size})", "संवाद (${vm.turns.size})")
                    )
                }
            }
        }

        // Asymmetric two-card action band
        QuietPanel(
            containerColor = c.forest,
            borderColor = c.forest,
            modifier = Modifier.clickable { onNavigate(AppScreen.SCANNER) },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        l.t("Scan a report or prescription", "रिपोर्ट या पर्चा स्कैन करें", "अहवाल किंवा चिठ्ठी स्कॅन करा"),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.onForest,
                    )
                    Text(
                        l.t("Camera, photo, PDF or video · offline Latin & Devanagari OCR", "कैमरा, फ़ोटो, PDF या वीडियो · ऑफ़लाइन OCR", "कॅमेरा, फोटो, PDF किंवा व्हिडिओ · ऑफलाइन OCR"),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onForest.copy(alpha = 0.85f),
                    )
                }
                AarogyaLineIcon(LineGlyph.SCAN, c.onForest, 26.dp)
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HomeTile(
                title = l.t("Health library", "स्वास्थ्य पुस्तकालय", "आरोग्य ग्रंथालय"),
                subtitle = l.t("${vm.topics.size} verified topics", "${vm.topics.size} विषय", "${vm.topics.size} विषय"),
                glyph = LineGlyph.LIBRARY,
                onClick = { onNavigate(AppScreen.LIBRARY) },
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 140.dp),
            )
            HomeTile(
                title = l.t("AI models", "AI मॉडल", "AI मॉडेल"),
                subtitle = vm.activeSpec?.display ?: l.t("Library active", "पुस्तकालय सक्रिय", "ग्रंथालय सक्रिय"),
                glyph = LineGlyph.MODEL,
                onClick = { onNavigate(AppScreen.MODELS) },
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 140.dp),
            )
            HomeTile(
                title = l.t("Privacy centre", "गोपनीयता केंद्र", "गोपनीयता केंद्र"),
                subtitle = l.t("No internet permission", "इंटरनेट अनुमति नहीं", "इंटरनेट परवानगी नाही"),
                glyph = LineGlyph.SHIELD,
                onClick = { onNavigate(AppScreen.PRIVACY_CENTRE) },
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 140.dp),
            )
            HomeTile(
                title = l.t("Saved history", "सहेजा इतिहास", "जतन इतिहास"),
                subtitle = if (vm.historyEnabled) l.t("${vm.savedHistory.size} saved", "${vm.savedHistory.size} सहेजे", "${vm.savedHistory.size} जतन")
                           else l.t("Off by default", "डिफ़ॉल्ट बंद", "मुळात बंद"),
                glyph = LineGlyph.HISTORY,
                onClick = { onNavigate(AppScreen.HISTORY) },
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 140.dp),
            )
        }

        QuietPanel(containerColor = c.parchment) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AarogyaLineIcon(LineGlyph.ALERT, c.olive, 20.dp)
                Text(
                    l.t(
                        "For health education only. In an emergency, call local emergency services (India: 112).",
                        "केवल स्वास्थ्य शिक्षा के लिए। आपात स्थिति में स्थानीय सेवा (भारत: 112) पर कॉल करें।",
                        "केवळ आरोग्य शिक्षणासाठी. आपत्कालीन परिस्थितीत स्थानिक सेवेला (भारत: 112) फोन करा."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.muted,
                )
            }
        }
    }
}

@Composable
private fun HomeTile(
    title: String,
    subtitle: String,
    glyph: LineGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAarogyaColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = c.paper,
        border = BorderStroke(1.dp, c.hairline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AarogyaLineIcon(glyph, c.forest, 22.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversationScreen(vm: AppModel, voice: OfflineVoice, onOpenLibrary: () -> Unit) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    var listening by remember { mutableStateOf(false) }
    val unavailable = l.t(
        "Offline speech for this language is unavailable on this device.",
        "इस डिवाइस पर इस भाषा की ऑफ़लाइन आवाज़ उपलब्ध नहीं है।",
        "या उपकरणावर या भाषेचा ऑफलाइन आवाज उपलब्ध नाही."
    )
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) {
            listening = true
            try {
                voice.listen(l) { result ->
                    listening = false
                    if (result == null) vm.tell(unavailable) else vm.draft = result.take(1500)
                }
            } catch (_: Exception) {
                listening = false
                vm.tell(unavailable)
            }
        } else {
            vm.tell(l.t("Microphone permission is needed for dictation.", "बोलकर लिखने के लिए माइक्रोफ़ोन की अनुमति चाहिए।", "बोलून लिहिण्यासाठी मायक्रोफोनची परवानगी हवी."))
        }
    }

    ScreenColumn {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorialHeading(l.t("Conversation", "बातचीत", "संवाद"))
            if (vm.turns.isNotEmpty()) {
                TextButton(enabled = !vm.busy, onClick = vm::clearChat) {
                    Text(l.t("Clear", "साफ़ करें", "पुसा"))
                }
            }
        }

        QuietPanel {
            OutlinedTextField(
                value = vm.draft,
                onValueChange = { vm.draft = it.take(1500) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(l.t("Your question", "आपका सवाल", "तुमचा प्रश्न")) },
                placeholder = { Text(l.t("Ask about fever, lab ranges or medicines…", "बुखार, रिपोर्ट सीमा या दवा के बारे में पूछें…", "ताप, अहवाल मर्यादा किंवा औषधाविषयी विचारा…")) },
                maxLines = 4,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { vm.ask() },
                    modifier = Modifier.testTag("submit-question"),
                    enabled = vm.draft.isNotBlank() && !vm.busy,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(l.t("Ask", "पूछें", "विचारा"))
                }
                OutlinedButton(
                    enabled = !vm.busy,
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        if (listening) {
                            voice.stopListening()
                            listening = false
                        } else {
                            mic.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                ) {
                    Text(if (listening) l.t("Stop", "रोकें", "थांबा") else l.t("Dictate", "बोलें", "बोला"))
                }
                TextButton(onClick = onOpenLibrary) {
                    Text(l.t("Browse library", "पुस्तकालय देखें", "ग्रंथालय पाहा"))
                }
            }
        }

        if (vm.turns.isEmpty()) {
            QuietPanel(containerColor = c.parchment) {
                Text(
                    l.t("Start with a question or pick an example", "किसी सवाल से शुरुआत करें या उदाहरण चुनें", "प्रश्नाने सुरुवात करा किंवा उदाहरण निवडा"),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                )
                val samples = listOf(
                    l.t("What is a reference range?", "संदर्भ सीमा क्या है?", "संदर्भ मर्यादा म्हणजे काय?"),
                    l.t("How does insulin work?", "इंसुलिन कैसे काम करता है?", "इन्सुलिन कसे काम करते?"),
                    l.t("When do antibiotics help?", "एंटीबायोटिक्स कब काम करते हैं?", "अँटीबायोटिक्स कधी उपयुक्त ठरतात?"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    samples.forEach { prompt ->
                        OutlinedButton(onClick = { vm.ask(prompt) }, shape = RoundedCornerShape(10.dp)) {
                            Text(prompt)
                        }
                    }
                }
            }
        } else {
            vm.turns.asReversed().forEach { turn ->
                val isEmergency = turn.source == "https://www.mha.gov.in/emergency-response-support-system-erss"
                QuietPanel(
                    modifier = Modifier.animateContentSize(),
                    containerColor = if (isEmergency) c.alertBg else c.paper,
                    borderColor = if (isEmergency) c.alertBorder else c.hairline,
                ) {
                    if (isEmergency) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AarogyaLineIcon(LineGlyph.ALERT, c.alertBorder, 20.dp)
                            Text(
                                l.t("Urgent medical alert", "आपातकालीन स्वास्थ्य चेतावनी", "तातडीची आरोग्य सूचना"),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.alertInk,
                            )
                        }
                    }
                    SectionCaption(turn.q)
                    if (turn.title.isNotBlank() && turn.q != turn.title) {
                        Text(turn.title, style = MaterialTheme.typography.titleLarge, color = c.ink)
                    }
                    SelectionContainer {
                        Text(
                            turn.text.ifBlank { l.t("Reading references…", "संदर्भ पढ़े जा रहे हैं…", "संदर्भ वाचले जात आहेत…") },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isEmergency) c.alertInk else c.ink,
                        )
                    }
                    if (turn.mode.isNotBlank()) SectionCaption(turn.mode)
                    turn.metrics?.let { m ->
                        SectionCaption("TTFT ${m.firstTokenMs}ms · Total ${m.totalMs}ms · " + if (m.grounded) "Grounded" else "Curated")
                    }
                    turn.source?.let {
                        SelectionContainer {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = c.forest)
                        }
                    }
                    TextButton(onClick = { if (!voice.speak(turn.text, l)) vm.tell(unavailable) }) {
                        Text(l.t("Read aloud", "सुनें", "ऐका"))
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(vm: AppModel, onAskTopic: (Topic) -> Unit) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    var filter by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(vm.topics, filter, l) {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) vm.topics
        else vm.topics.filter { t ->
            t.title(l).lowercase().contains(q) ||
                t.body(l).lowercase().contains(q) ||
                t.aliases.any { it.lowercase().contains(q) }
        }
    }

    ScreenColumn {
        EditorialHeading(l.t("Offline health library", "ऑफ़लाइन स्वास्थ्य पुस्तकालय", "ऑफलाइन आरोग्य ग्रंथालय"))
        Text(
            l.t(
                "${vm.topics.size} source-backed educational topics stored locally on your phone.",
                "आपके फ़ोन में स्थानीय रूप से सहेजे गए ${vm.topics.size} स्रोत-आधारित स्वास्थ्य विषय।",
                "तुमच्या फोनवर स्थानिक पातळीवर जतन केलेले ${vm.topics.size} स्रोतांवर आधारित आरोग्य विषय."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = c.muted,
        )
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(l.t("Filter topics", "विषय खोजें", "विषय शोधा")) },
            singleLine = true,
        )
        if (filtered.isEmpty()) {
            QuietPanel(containerColor = c.parchment) {
                Text(
                    l.t("No matching library topics found.", "कोई मिलता विषय नहीं मिला।", "जुळणारा विषय सापडला नाही."),
                    color = c.muted,
                )
            }
        } else {
            filtered.forEach { topic ->
                val expanded = expandedId == topic.id
                QuietPanel(modifier = Modifier.clickable { expandedId = if (expanded) null else topic.id }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(topic.title(l), style = MaterialTheme.typography.titleLarge, color = c.ink, modifier = Modifier.weight(1f))
                        Text(if (expanded) "−" else "+", style = MaterialTheme.typography.titleLarge, color = c.forest)
                    }
                    if (expanded) {
                        Text(topic.body(l), style = MaterialTheme.typography.bodyLarge, color = c.ink)
                        SelectionContainer {
                            Text(topic.url, style = MaterialTheme.typography.bodySmall, color = c.forest)
                        }
                        Button(onClick = { onAskTopic(topic) }, shape = RoundedCornerShape(10.dp)) {
                            Text(l.t("Open in conversation", "बातचीत में खोलें", "संवादात उघडा"))
                        }
                    }
                }
            }
        }
    }
}
