package org.aarogya.edge

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.aarogya.edge.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val vm: AppModel = viewModel()
            AarogyaTheme(
                highContrast = vm.highContrast,
                largeReading = vm.largeReadingText,
            ) {
                AarogyaShell(vm)
            }
        }
    }
}

private data class NavDestination(val screen: AppScreen, val glyph: LineGlyph, val label: String)

@Composable
fun AarogyaShell(vm: AppModel) {
    val l = vm.language
    val c = LocalAarogyaColors.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val voice = remember { OfflineVoice(ctx.applicationContext) }
    DisposableEffect(voice) { onDispose { voice.close() } }

    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var pickLanguage by remember { mutableStateOf(false) }

    val primaryTabs = listOf(
        NavDestination(AppScreen.HOME, LineGlyph.HOME, l.t("Home", "मुख्य", "मुख्य")),
        NavDestination(AppScreen.CONVERSATION, LineGlyph.CHAT, l.t("Ask", "पूछें", "विचारा")),
        NavDestination(AppScreen.SCANNER, LineGlyph.SCAN, l.t("Scan", "स्कैन", "स्कॅन")),
        NavDestination(AppScreen.LIBRARY, LineGlyph.LIBRARY, l.t("Library", "पुस्तकालय", "ग्रंथालय")),
        NavDestination(AppScreen.MORE_HUB, LineGlyph.MORE, l.t("More", "अधिक", "अधिक")),
    )

    val topLevelTab = when (screen) {
        AppScreen.HOME, AppScreen.ONBOARDING -> AppScreen.HOME
        AppScreen.CONVERSATION -> AppScreen.CONVERSATION
        AppScreen.SCANNER, AppScreen.OCR_VERIFY, AppScreen.DOCUMENT_DETAIL -> AppScreen.SCANNER
        AppScreen.LIBRARY -> AppScreen.LIBRARY
        else -> AppScreen.MORE_HUB
    }

    val isDetailScreen = screen !in setOf(
        AppScreen.HOME, AppScreen.CONVERSATION, AppScreen.SCANNER, AppScreen.LIBRARY, AppScreen.MORE_HUB
    )

    BackHandler(enabled = screen != AppScreen.HOME) {
        voice.stopListening()
        screen = when (screen) {
            AppScreen.OCR_VERIFY -> AppScreen.SCANNER
            AppScreen.DOCUMENT_DETAIL -> AppScreen.OCR_VERIFY
            AppScreen.HISTORY, AppScreen.LANGUAGE_SETTINGS, AppScreen.PRIVACY_CENTRE,
            AppScreen.MODELS, AppScreen.ACCESSIBILITY, AppScreen.ABOUT -> AppScreen.MORE_HUB
            else -> AppScreen.HOME
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.ivory)) {
        val wide = maxWidth >= 600.dp

        val navigateTo: (AppScreen) -> Unit = { target ->
            voice.stopListening()
            screen = target
        }

        Scaffold(
            containerColor = c.ivory,
            topBar = {
                Surface(color = c.ivory, border = BorderStroke(0.dp, c.ivory)) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (isDetailScreen) {
                                    TextButton(onClick = {
                                        screen = when (screen) {
                                            AppScreen.OCR_VERIFY -> AppScreen.SCANNER
                                            AppScreen.DOCUMENT_DETAIL -> AppScreen.OCR_VERIFY
                                            AppScreen.ONBOARDING -> AppScreen.HOME
                                            else -> AppScreen.MORE_HUB
                                        }
                                    }) {
                                        Text("← " + l.t("Back", "वापस", "मागे"))
                                    }
                                } else {
                                    Image(painterResource(R.drawable.mark), null, Modifier.size(30.dp))
                                    Text(
                                        "Aarogya Edge",
                                        color = c.forest,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            }
                            TextButton(enabled = !vm.busy, onClick = { pickLanguage = true }) {
                                Text("${l.label} ▾", color = c.forest)
                            }
                        }
                        if (vm.busy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = c.forest)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    vm.loadingLabel.ifBlank { l.t("Working…", "प्रक्रिया जारी है…", "काम सुरू आहे…") },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.muted,
                                )
                                TextButton(onClick = vm::cancel) {
                                    Text(l.t("Cancel", "रद्द करें", "रद्द करा"))
                                }
                            }
                        }
                        if (vm.notice.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = c.warnBg,
                                border = BorderStroke(1.dp, c.hairline),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(vm.notice, style = MaterialTheme.typography.bodyMedium, color = c.ink, modifier = Modifier.weight(1f))
                                    TextButton(onClick = vm::clearNotice) {
                                        Text(l.t("OK", "ठीक", "ठीक"))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = c.hairline.copy(alpha = 0.6f))
                    }
                }
            },
            bottomBar = {
                if (!wide) {
                    NavigationBar(containerColor = c.paper, tonalElevation = 0.dp) {
                        primaryTabs.forEach { item ->
                            val selected = topLevelTab == item.screen
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.screen) },
                                icon = {
                                    AarogyaLineIcon(
                                        glyph = item.glyph,
                                        tint = if (selected) c.forest else c.muted,
                                        size = 20.dp,
                                    )
                                },
                                label = {
                                    Text(
                                        item.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = c.forest,
                                    selectedTextColor = c.forest,
                                    indicatorColor = c.sageSoft,
                                    unselectedIconColor = c.muted,
                                    unselectedTextColor = c.muted,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Row(Modifier.padding(padding).fillMaxSize()) {
                if (wide) {
                    NavigationRail(containerColor = c.paper) {
                        Spacer(Modifier.height(12.dp))
                        primaryTabs.forEach { item ->
                            val selected = topLevelTab == item.screen
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.screen) },
                                icon = {
                                    AarogyaLineIcon(
                                        glyph = item.glyph,
                                        tint = if (selected) c.forest else c.muted,
                                        size = 20.dp,
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = c.forest,
                                    selectedTextColor = c.forest,
                                    indicatorColor = c.sageSoft,
                                    unselectedIconColor = c.muted,
                                    unselectedTextColor = c.muted,
                                ),
                            )
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxSize()) {
                    when (screen) {
                        AppScreen.ONBOARDING -> OnboardingScreen(vm) { navigateTo(AppScreen.HOME) }
                        AppScreen.HOME -> HomeScreen(vm, navigateTo)
                        AppScreen.CONVERSATION -> ConversationScreen(vm, voice) { navigateTo(AppScreen.LIBRARY) }
                        AppScreen.SCANNER -> ScannerScreen(
                            vm = vm,
                            voice = voice,
                            onScanned = { navigateTo(AppScreen.OCR_VERIFY) },
                            onOpenDetail = { navigateTo(AppScreen.DOCUMENT_DETAIL) },
                            onAskTerm = { navigateTo(AppScreen.CONVERSATION) },
                        )
                        AppScreen.OCR_VERIFY -> OcrVerifyScreen(
                            vm = vm,
                            onAskText = { navigateTo(AppScreen.CONVERSATION) },
                            onOpenDetail = { navigateTo(AppScreen.DOCUMENT_DETAIL) },
                            onBackToScan = { navigateTo(AppScreen.SCANNER) },
                        )
                        AppScreen.DOCUMENT_DETAIL -> DocumentDetailScreen(
                            vm = vm,
                            onAskText = { navigateTo(AppScreen.CONVERSATION) },
                            onBackToVerify = { navigateTo(AppScreen.OCR_VERIFY) },
                        )
                        AppScreen.LIBRARY -> LibraryScreen(vm) { topic ->
                            vm.chooseTopic(topic)
                            navigateTo(AppScreen.CONVERSATION)
                        }
                        AppScreen.MORE_HUB -> MoreHubScreen(vm, navigateTo)
                        AppScreen.HISTORY -> HistoryScreen(vm)
                        AppScreen.LANGUAGE_SETTINGS -> LanguageSettingsScreen(vm)
                        AppScreen.PRIVACY_CENTRE -> PrivacyCentreScreen(vm)
                        AppScreen.MODELS -> ModelsScreen(vm)
                        AppScreen.ACCESSIBILITY -> AccessibilitySettingsScreen(vm, voice)
                        AppScreen.ABOUT -> AboutScreen(vm)
                    }
                }
            }
        }
    }

    if (pickLanguage) {
        AlertDialog(
            onDismissRequest = { pickLanguage = false },
            containerColor = c.paper,
            title = { Text(l.t("Language", "भाषा", "भाषा"), fontFamily = FontFamily.Serif) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Lang.entries.forEach { lang ->
                        TextButton(onClick = { vm.setLang(lang); pickLanguage = false }) {
                            Text(lang.label, color = if (vm.language == lang) c.forest else c.ink)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickLanguage = false }) { Text(l.t("Close", "बंद करें", "बंद करा")) }
            },
        )
    }
}
