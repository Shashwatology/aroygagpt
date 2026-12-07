package org.aarogya.edge

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private val Pine = Color(0xFF134F48)
private val Ink = Color(0xFF16312E)
private val Paper = Color(0xFFF7F7F0)
private val Muted = Color(0xFF50635C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme=lightColorScheme(primary=Pine,onPrimary=Color.White, background=Paper, surface=Paper,
                onSurface=Ink,surfaceContainer=Color(0xFFE9EEE4),secondaryContainer=Color(0xFFD6E8D5),onSecondaryContainer=Ink)) {
                Aarogya()
            }
        }
    }
}

@Composable private fun Heading(title: String) {
    Text(title, color=Ink,fontFamily=FontFamily.Serif, fontSize=32.sp,lineHeight=38.sp)
}
@Composable private fun Label(text: String) {
    Text(text,color=Muted,style=MaterialTheme.typography.labelLarge)
}
@Composable private fun Panel(
    containerColor: Color = Color.White,
    borderColor: Color = Color(0xFFDDE5D9),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(shape=RoundedCornerShape(18.dp), color=containerColor, border=BorderStroke(1.dp, borderColor)) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}

@Composable fun Aarogya(vm: AppModel = viewModel()) {
    val l = vm.language
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pickLanguage by remember { mutableStateOf(false) }
    val voice = remember { OfflineVoice(ctx.applicationContext) }
    DisposableEffect(voice) { onDispose { voice.close() } }
    val pages = listOf(l.t("Ask","पूछें","विचारा"),l.t("Scan","स्कैन","स्कॅन"),l.t("Models","मॉडल","मॉडेल"))
    Scaffold(containerColor=Paper,
        topBar = {
            Row(Modifier.fillMaxWidth().background(Paper).statusBarsPadding().padding(horizontal=20.dp,vertical=5.dp),
                horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    Image(androidx.compose.ui.res.painterResource(R.drawable.mark),null,Modifier.size(32.dp))
                    Text("Aarogya Edge",color=Pine,fontWeight=FontWeight.Bold,fontSize=20.sp)
                }
                TextButton(enabled=!vm.busy,onClick={pickLanguage=true}) { Text(l.label+" ▾") }
            }
        },
        bottomBar = {
            Surface(color=Paper,tonalElevation=2.dp) {
                Row(Modifier.navigationBarsPadding().fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    pages.forEachIndexed { i,text ->
                        if (tab==i) Button(onClick={},modifier=Modifier.weight(1f)) { Text(text,maxLines=1) }
                        else TextButton(onClick={voice.stopListening();tab=i},modifier=Modifier.weight(1f)) { Text(text,maxLines=1) }
                    }
                }
            }
        }) { padding ->
        key(tab) {
            Column(Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=12.dp),
                verticalArrangement=Arrangement.spacedBy(15.dp)) {
                if (vm.busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); TextButton(onClick=vm::cancel) { Text(l.t("Cancel","रद्द करें","रद्द करा")) } }
                if (vm.notice.isNotEmpty()) Surface(shape=RoundedCornerShape(12.dp),color=Color(0xFFFFEBCC)) {
                    Text(vm.notice,Modifier.fillMaxWidth().padding(12.dp),color=Ink)
                }
                when (tab) {
                    0 -> AskScreen(vm,voice)
                    1 -> ScanScreen(vm) { tab = 0 }
                    2 -> ModelsScreen(vm)
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
    if (pickLanguage) AlertDialog(onDismissRequest={pickLanguage=false},title={Text(l.t("Language","भाषा","भाषा"))},
        text={Column { Lang.entries.forEach { lang -> TextButton(onClick={vm.setLang(lang);pickLanguage=false}) { Text(lang.label) } } }},
        confirmButton={})
}

@Composable private fun AskScreen(vm: AppModel, voice: OfflineVoice) {
    val l=vm.language
    var showTopics by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    val unavailable = l.t("An installed offline voice for this language is unavailable.","इस भाषा की ऑफ़लाइन आवाज़ उपलब्ध नहीं है।","या भाषेसाठी ऑफलाइन आवाज उपलब्ध नाही.")
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) {
            listening = true
            try { voice.listen(l) { result -> listening=false; if (result == null) vm.tell(unavailable) else vm.draft=result.take(1500) } }
            catch (_: Exception) { listening=false; vm.tell(unavailable) }
        } else vm.tell(l.t("Microphone permission is needed for dictation.","बोलकर लिखने के लिए माइक्रोफ़ोन की अनुमति चाहिए।","बोलून लिहिण्यासाठी मायक्रोफोनची परवानगी हवी."))
    }
    Heading(l.t("Ask a health question","स्वास्थ्य के बारे में पूछें","आरोग्याविषयी विचारा"))
    Surface(shape=RoundedCornerShape(22.dp),color=Pine) {
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(vm.activeSpec?.display ?: l.t("Offline reference library","ऑफ़लाइन संदर्भ पुस्तकालय","ऑफलाइन संदर्भ ग्रंथालय"),
                color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Medium)
            Text(l.t("Look up a health term or a word on your report. Answers include the source.",
                "कोई स्वास्थ्य शब्द या रिपोर्ट में लिखा शब्द खोजें। उत्तर के साथ स्रोत देखें।",
                "आरोग्यविषयक किंवा अहवालातील शब्द शोधा. उत्तरासोबत स्रोत पाहा."),color=Color(0xFFE1EEE0))
        }
    }
    OutlinedTextField(vm.draft,{vm.draft=it.take(1500)},modifier=Modifier.fillMaxWidth(),
        label={Text(l.t("Your question","आपका सवाल","तुमचा प्रश्न"))},maxLines=4,
        placeholder={Text(l.t("What is a reference range?","संदर्भ सीमा क्या है?","संदर्भ मर्यादा म्हणजे काय?"))})
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
        Button(onClick={vm.ask()},modifier=Modifier.testTag("submit-question"),enabled=vm.draft.isNotBlank() && !vm.busy) { Text(l.t("Ask","पूछें","विचारा")) }
        OutlinedButton(enabled=!vm.busy,onClick={if (listening) { voice.stopListening();listening=false } else mic.launch(Manifest.permission.RECORD_AUDIO)}) {
            Text(if (listening) l.t("Stop","रोकें","थांबा") else l.t("Dictate","बोलें","बोला"))
        }
    }
    if (vm.turns.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Label(l.t("Conversation","बातचीत","संवाद"))
            TextButton(enabled=!vm.busy,onClick=vm::clearChat) { Text(l.t("Clear","साफ़ करें","पुसा")) }
        }
        vm.turns.asReversed().forEach { turn ->
            val isEmergency = turn.source == "https://www.mha.gov.in/emergency-response-support-system-erss"
            Panel(
                containerColor = if (isEmergency) Color(0xFFFFEFEF) else Color.White,
                borderColor = if (isEmergency) Color(0xFFB3261E) else Color(0xFFDDE5D9),
            ) {
                Label(turn.q)
                if (turn.title.isNotBlank() && turn.q != turn.title) Text(turn.title,fontWeight=FontWeight.Bold)
                SelectionContainer { Text(turn.text) }
                if (turn.mode.isNotBlank()) Label(turn.mode)
                turn.metrics?.let { m ->
                    Label("TTFT ${m.firstTokenMs}ms · Total ${m.totalMs}ms · " + if (m.grounded) "Grounded" else "Curated")
                }
                turn.source?.let { SelectionContainer { Text(it,style=MaterialTheme.typography.bodySmall,color=Pine) } }
                TextButton(onClick={if (!voice.speak(turn.text,turn.language)) vm.tell(unavailable)}) { Text(l.t("Read aloud","सुनें","ऐका")) }
            }
        }
    }
    OutlinedButton(onClick={showTopics=!showTopics},modifier=Modifier.fillMaxWidth()) {
        Text(if (showTopics) l.t("Hide topics","विषय छिपाएँ","विषय लपवा") else l.t("Browse health topics","स्वास्थ्य विषय देखें","आरोग्याचे विषय पाहा"))
    }
    if (showTopics) Panel { vm.topics.forEach { topic ->
        TextButton(onClick={vm.chooseTopic(topic);showTopics=false}) { Text(topic.title(l)) }
    } }
    Text(l.t("For health education. In an emergency, call your local emergency service. In India, dial 112.",
        "स्वास्थ्य शिक्षा के लिए। आपात स्थिति में स्थानीय सेवा को कॉल करें। भारत में 112 डायल करें।",
        "आरोग्यविषयक माहितीसाठी. आपत्कालीन परिस्थितीत स्थानिक सेवेला फोन करा. भारतात 112 डायल करा."),color=Muted,style=MaterialTheme.typography.bodySmall)
}

@Composable private fun ScanScreen(vm: AppModel, onOpenAsk: () -> Unit) {
    val l=vm.language
    var camera by remember { mutableStateOf(false) }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.read(it) } }
    val denied = l.t("Camera unavailable. You can select a saved image.","कैमरा उपलब्ध नहीं है। सहेजी गई फ़ोटो चुनें।","कॅमेरा उपलब्ध नाही. जतन केलेला फोटो निवडा.")
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) camera=true else vm.tell(denied) }
    Heading(l.t("Read a document","दस्तावेज़ पढ़ें","कागदपत्र वाचा"))
    Text(l.t("Import a report, prescription, PDF or video. Check the extracted words against the original before using them.",
        "रिपोर्ट, पर्चा, PDF या वीडियो चुनें। उपयोग से पहले निकाले गए शब्दों को मूल दस्तावेज़ से मिलाएँ।",
        "अहवाल, औषधाची चिठ्ठी, PDF किंवा व्हिडिओ निवडा. वापरण्यापूर्वी मजकूर मूळ कागदपत्राशी तपासा."),color=Muted)
    if (camera) Capture(l,{file -> camera=false; vm.read(Uri.fromFile(file),file)},{camera=false},{camera=false;vm.tell(denied)})
    else Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Button(enabled=!vm.busy,onClick={pick.launch(arrayOf("image/*","application/pdf","video/*"))}) { Text(l.t("Choose file","फ़ाइल चुनें","फाइल निवडा")) }
        OutlinedButton(enabled=!vm.busy,onClick={permission.launch(Manifest.permission.CAMERA)}) { Text(l.t("Camera","कैमरा","कॅमेरा")) }
    }
    vm.scan?.let { s ->
        val scope = if (s.total == null) l.t("Video frames sampled","देखे गए वीडियो फ़्रेम","तपासलेल्या व्हिडिओ फ्रेम")
                    else l.t("Pages read","पढ़े गए पृष्ठ","वाचलेली पाने")
        Label(scope + " · " + s.processed + (s.total?.let { " / $it" } ?: ""))
    }
    if (vm.scan!=null || vm.transcription.isNotEmpty()) {
        OutlinedTextField(vm.transcription,vm::editText,label={Text(l.t("Review and correct text","पाठ जाँचें और सुधारें","मजकूर तपासा व दुरुस्त करा"))},
            modifier=Modifier.fillMaxWidth(),minLines=4,maxLines=12,enabled=!vm.busy)
        if (vm.transcription.isBlank()) Label(l.t("No readable text found. Try a clearer image.","पढ़ने योग्य पाठ नहीं मिला। साफ़ फ़ोटो आज़माएँ।","वाचता येईल असा मजकूर सापडला नाही. स्पष्ट फोटो वापरा."))
        if (!vm.confirmed) Button(enabled=vm.transcription.isNotBlank() && !vm.busy,onClick=vm::confirm) {
            Text(l.t("I checked the text","मैंने पाठ जाँच लिया","मी मजकूर तपासला"))
        } else Panel {
            val rows=remember(vm.transcription){LabParser.extract(vm.transcription)}
            Label(l.t("Verified transcription","जाँचा हुआ पाठ","तपासलेला मजकूर"))
            val sections=remember(vm.transcription){DocumentSections.extract(vm.transcription)}
            sections.forEach { section ->
                Text(section.heading,fontWeight=FontWeight.Bold)
                SelectionContainer { Text(section.lines.joinToString("\n")) }
            }
            if (rows.isNotEmpty()) {
                Text(l.t("Test · result · unit · printed range","जाँच · परिणाम · इकाई · मुद्रित सीमा","तपासणी · निकाल · एकक · छापील मर्यादा"),fontWeight=FontWeight.Bold)
                rows.forEach { Text(listOf(it.name,it.value,it.unit,it.range).joinToString("  ·  ")) }
                vm.topics.firstOrNull { it.id=="labs" }?.let { Text(it.body(l)); SelectionContainer { Text(it.url,style=MaterialTheme.typography.bodySmall) } }
            } else if (sections.isEmpty()) Text(l.t("Keep medicine names and instructions exactly as written. Ask a pharmacist to check anything unclear.",
                "दवा का नाम और निर्देश जैसे लिखे हैं वैसे ही रखें। अस्पष्ट शब्द फार्मासिस्ट से जाँचें।",
                "औषधाचे नाव आणि सूचना जशा लिहिल्या आहेत तशाच ठेवा. अस्पष्ट शब्द फार्मासिस्टकडून तपासा."))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(enabled=!vm.busy,onClick={vm.ask(vm.transcription, scanContext = vm.transcription);onOpenAsk()}) {
                    Text(l.t("Ask about text","पाठ के बारे में पूछें","मजकुराविषयी विचारा"))
                }
                TextButton(enabled=!vm.busy,onClick=vm::saveNote) { Text(if (vm.hasNote) l.t("Replace saved note","सहेजा नोट बदलें","जतन केलेली नोंद बदला") else l.t("Save encrypted note","एन्क्रिप्टेड नोट सहेजें","कूटबद्ध नोंद जतन करा")) }
            }
        }
        if (vm.activeSpec == ModelSpec.MEDICAL && vm.scan?.image != null) TextButton(enabled=!vm.busy,onClick=vm::classifyPage) {
            Text(l.t("Research · classify page","शोध · पृष्ठ का प्रकार","संशोधन · पानाचा प्रकार") + vm.pageType?.let { " · $it" }.orEmpty())
        }
        TextButton(enabled=!vm.busy,onClick=vm::forgetScan) { Text(l.t("Clear current scan","वर्तमान स्कैन हटाएँ","सध्याचे स्कॅन पुसा")) }
    }
    if (vm.hasNote) Panel {
        Label(l.t("Saved on this device","इस डिवाइस पर सहेजा गया","या उपकरणावर जतन केलेले"))
        Row {
            TextButton(enabled=!vm.busy,onClick=vm::loadNote) { Text(l.t("Open note","नोट खोलें","नोंद उघडा")) }
            TextButton(enabled=!vm.busy,onClick=vm::deleteNote) { Text(l.t("Delete saved note","सहेजा नोट हटाएँ","जतन केलेली नोंद पुसा")) }
        }
    }
}

@Composable private fun ModelsScreen(vm: AppModel) {
    val l=vm.language
    var target by rememberSaveable { mutableStateOf(ModelSpec.MEDICAL.name) }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importModel(it,ModelSpec.valueOf(target)) } }
    Heading(l.t("On-device models","डिवाइस पर मॉडल","उपकरणावरील मॉडेल"))
    Label(l.t("Active mode","सक्रिय मोड","सक्रिय पर्याय")+" · "+(vm.activeSpec?.display ?: l.t("Reference library","संदर्भ पुस्तकालय","संदर्भ ग्रंथालय")))
    Label(l.t("Device","डिवाइस","उपकरण")+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f GB RAM",vm.files.ram/1e9)+" · "+(android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"))
    Text(l.t("The library works immediately. Import a supported model to select references locally. Import checks the file size and SHA-256 before loading.",
        "पुस्तकालय तुरंत उपलब्ध है। स्थानीय मॉडल से संदर्भ चुनने के लिए समर्थित फ़ाइल आयात करें। आकार और SHA-256 की जाँच होती है।",
        "ग्रंथालय लगेच उपलब्ध आहे. स्थानिक मॉडेलने संदर्भ निवडण्यासाठी समर्थित फाइल आयात करा. आकार आणि SHA-256 तपासले जातात."),color=Muted)
    ModelSpec.entries.forEach { spec ->
        Panel {
            Text(spec.display,style=MaterialTheme.typography.titleLarge,fontFamily=FontFamily.Serif)
            Label(l.t("File","फ़ाइल","फाइल")+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.2f GB",spec.bytes/1e9)+"  ·  "+spec.revision.take(8))
            if (!vm.files.supported(spec)) Text(l.t("Device below the supported memory or ABI tier.","डिवाइस की मेमोरी या प्रोसेसर समर्थित नहीं है।","उपकरणाची मेमरी किंवा प्रोसेसर समर्थित नाही."))
            else if (vm.activeSpec == spec) Label(l.t("Ready","तैयार","तयार"))
            else if(spec in vm.installed) Button(enabled=!vm.busy,onClick={vm.useModel(spec)}) { Text(l.t("Load model","मॉडल लोड करें","मॉडेल लोड करा")) }
            else OutlinedButton(enabled=!vm.busy,onClick={target=spec.name;pick.launch(arrayOf("*/*"))}) { Text(l.t("Import model file","मॉडल फ़ाइल चुनें","मॉडेल फाइल निवडा")) }
        }
    }
    if(vm.activeSpec!=null) TextButton(enabled=!vm.busy,onClick={vm.useModel(null)}) { Text(l.t("Switch to library","पुस्तकालय चुनें","ग्रंथालय निवडा")) }
    val bhashini = remember { BhashiniOnlineAdapter().status() }
    Panel {
        Label(l.t("Multilingual providers","बहुभाषी प्रदाता","बहुभाषिक प्रदाते"))
        Text(CuratedMultilingualProvider().status().displayName + " · " + l.t("Ready","तैयार","तयार"))
        Text(bhashini.displayName + " · " + l.t("Disabled in offline build","ऑफ़लाइन बिल्ड में बंद","ऑफलाइन बिल्डमध्ये बंद"), color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}
