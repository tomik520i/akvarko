package cz.opicebot.akvarko.ui

import cz.opicebot.akvarko.ui.play.PlayModeScreen
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.ui.guide.GuideScreen
import cz.opicebot.akvarko.ui.playground.PlaygroundScreen
import cz.opicebot.akvarko.ui.playground.PlaygroundState
import cz.opicebot.akvarko.i18n.tr
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.SetMeal
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.OceanLife
import cz.opicebot.akvarko.ui.glass.OceanLifeLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.ui.aquarium.AddFishScreen
import cz.opicebot.akvarko.ui.aquarium.AquariumDetailScreen
import cz.opicebot.akvarko.ui.aquarium.AquariumListScreen
import cz.opicebot.akvarko.ui.glass.GlassNavBar
import cz.opicebot.akvarko.ui.glass.LocalBackdrop
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.NavItem
import cz.opicebot.akvarko.ui.glass.OceanBackground
import cz.opicebot.akvarko.ui.glass.nightAmount
import cz.opicebot.akvarko.ui.ideas.IdeaDetailScreen
import cz.opicebot.akvarko.ui.ideas.NewIdeaScreen
import cz.opicebot.akvarko.ui.messages.AdminThreadScreen
import cz.opicebot.akvarko.ui.messages.MessagesScreen
import cz.opicebot.akvarko.ui.settings.SettingsScreen
import cz.opicebot.akvarko.ui.community.CommunityMapScreen
import cz.opicebot.akvarko.ui.community.LocalOpenMap
import cz.opicebot.akvarko.ui.species.SpeciesAdminQueueScreen
import cz.opicebot.akvarko.ui.species.SpeciesDetailScreen
import cz.opicebot.akvarko.ui.species.SpeciesEditorScreen
import cz.opicebot.akvarko.ui.species.SpeciesListScreen
import cz.opicebot.akvarko.ui.species.LocalSpeciesEditorScreen

data class DeepLink(val open: String, val aquariumId: Long)

private val tabs
    get() = listOf(
        NavItem("aquariums", tr("Akvária", "Tanks"), Icons.Default.WaterDrop),
        NavItem("species", tr("Ryby", "Fish"), Icons.Default.SetMeal),
        NavItem("messages", tr("Komunita", "Community"), Icons.Default.Forum),
        NavItem("settings", tr("Nastavení", "Settings"), Icons.Default.Settings),
    )

private fun NavHostController.goTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppNav(deepLink: DeepLink?, onDeepLinkHandled: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val backdrop = rememberLayerBackdrop()
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // ---- hravé pozadí: rybky z mých akvárií
    val life = remember { OceanLife() }
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val stock by AppGraph.dao.observeAllStock().collectAsStateWithLifecycle(initialValue = emptyList())
    // režim „jen pozadí“ běží i s vypnutým živým pozadím a ignoruje omezení animací
    val playing = route == "play"
    val liveOn = (settings?.liveBackground ?: true) || playing
    val reduceMotion = remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val animate = liveOn && (!reduceMotion || playing)
    // noc v akváriu = tiché hodiny z nastavení (bez tichého režimu 22:00–7:00)
    val nightTarget by androidx.compose.runtime.produceState(0f, settings?.liveBackground, settings?.quietEnabled, settings?.quietFrom, settings?.quietTo) {
        while (true) {
            val st = settings
            val t = java.time.LocalTime.now()
            value = if (st == null || !st.liveBackground) 0f else nightAmount(
                t.hour * 60 + t.minute,
                if (st.quietEnabled) st.quietFrom else 22 * 60,
                if (st.quietEnabled) st.quietTo else 7 * 60,
            )
            delay(60_000)
        }
    }
    val night by androidx.compose.animation.core.animateFloatAsState(nightTarget, androidx.compose.animation.core.tween(4000), label = "night")
    val nightNow = androidx.compose.runtime.rememberUpdatedState(night)
    // zkušební akvárko: dokud je otevřené, plavou v pozadí jeho ryby (po zavření se pozadí samo vrátí)
    val pg = PlaygroundState.oceanStock()
    LaunchedEffect(stock, pg) {
        val sp = AppGraph.species
        val counts = pg ?: stock.groupBy { it.speciesId }.mapNotNull { (id, list) ->
            val s = sp[id] ?: return@mapNotNull null
            if (s.kind != "fish" && s.kind != "amphibian") return@mapNotNull null
            OceanLife.SPECIES_INFO[id] = s.layer to s.size.toFloat()
            id to list.sumOf { it.count }
        }
        if (OceanLife.SPECIES_INFO.isEmpty() || counts.isEmpty()) {
            listOf("paracheirodon-innesi", "poecilia-reticulata", "pterophyllum-scalare", "mikrogeophagus-ramirezi", "corydoras-panda", "xiphophorus-maculatus")
                .forEach { id -> sp[id]?.let { OceanLife.SPECIES_INFO[id] = it.layer to it.size.toFloat() } }
        }
        life.setStock(counts)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(animate) {
        if (!animate) { life.frame++; return@LaunchedEffect }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            var acc = 0f
            while (true) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                    last = now
                    life.step(dt * (1f - 0.5f * nightNow.value)) // v noci rybky zpomalí
                    // překreslovat ~30× za sekundu: skla nad pozadím se pak nepřepočítávají zbytečně často
                    acc += dt
                    if (acc >= 0.033f) { acc = 0f; life.frame = now }
                }
            }
        }
    }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(2800); toast = null } }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canNotify(nav.context)) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // komunitní knihovna druhů: při startu (max. jednou za 6 h), offline se použije uložená kopie
    LaunchedEffect(Unit) { AppGraph.species.refreshIfStale() }

    LaunchedEffect(deepLink) {
        val d = deepLink ?: return@LaunchedEffect
        when (d.open) {
            Notifications.OPEN_AQUARIUM -> if (d.aquariumId > 0) {
                nav.goTab("aquariums")
                nav.navigate("aquarium/${d.aquariumId}")
            }
            Notifications.OPEN_MESSAGES -> nav.navigate("messages?section=1") { launchSingleTop = true }
            Notifications.OPEN_ADMIN -> nav.navigate("messages?section=2") { launchSingleTop = true }
            Notifications.OPEN_IDEA -> if (d.aquariumId > 0) nav.navigate("idea/${d.aquariumId}")
        }
        onDeepLinkHandled()
    }

    val selectedTab = tabs.indexOfFirst { route != null && route.startsWith(it.route) && !route.contains("/") }
    val imeOpen = WindowInsets.isImeVisible
    val showNav = (selectedTab >= 0 || route == null) && !imeOpen
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val inset = if (showNav) 68.dp + 16.dp + navBottom else navBottom

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(animate) {
                if (!animate) return@pointerInput
                // Pozorujeme jen dotyky, které nikdo nad pozadím nezpracoval (tlačítka, karty, scroll).
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    if (down.isConsumed) return@awaitEachGesture
                    val start = down.position
                    var up: PointerInputChange? = null
                    val result = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var r = false
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Final)
                            val c = ev.changes.firstOrNull { it.id == down.id }
                            if (c == null) { r = false; break }
                            if (c.changedToUpIgnoreConsumed()) { up = c; r = true; break }
                            if (c.isConsumed || (c.position - start).getDistance() > viewConfiguration.touchSlop) { r = false; break }
                        }
                        r
                    }
                    val x = start.x / size.width
                    val y = start.y / size.height
                    when (result) {
                        null -> { // podržení = krmení
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            life.feed(x, y)
                            scope.launch { AppGraph.settings.addFedBackground() }
                        }
                        true -> if (up?.isConsumed == false) {
                            if (life.tap(x, y)) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                scope.launch {
                                    AppGraph.settings.addGoldenFish()
                                    toast = tr("Chytil(a) jsi zlatou rybku! Celkem: ", "You caught the golden fish! Total: ") + AppGraph.settings.get().goldenFish
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            },
    ) {
        // pozadí, které lámou všechna skla: statická scéna + živé rybky
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            OceanBackground(Modifier.fillMaxSize().graphicsLayer(), night = night)
            OceanLifeLayer(life, enabled = liveOn, modifier = Modifier.fillMaxSize())
        }

        CompositionLocalProvider(
            LocalBackdrop provides backdrop,
            LocalNavInset provides inset,
            LocalOpenMap provides { sid: String? -> nav.navigate(if (sid == null) "map" else "map?sid=${android.net.Uri.encode(sid)}") },
        ) {
            NavHost(nav, startDestination = "aquariums", modifier = Modifier.fillMaxSize()) {
                composable("aquariums") {
                    AquariumListScreen(onOpen = { nav.navigate("aquarium/$it") }, onPlayground = { nav.navigate("playground") }, onGuide = { nav.navigate("guide") })
                }
                composable("aquarium/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    val id = e.arguments?.getLong("id") ?: 0
                    AquariumDetailScreen(
                        aquariumId = id,
                        onBack = { nav.popBackStack() },
                        onAddFish = { nav.navigate("aquarium/$id/add") },
                        onOpenSpecies = { nav.navigate("species/$it") },
                        onOpenGuide = { nav.navigate("guide") },
                    )
                }
                composable("aquarium/{id}/add", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    val handle = e.savedStateHandle
                    val newLocal by handle.getStateFlow<String?>("newLocalSpecies", null).collectAsStateWithLifecycle()
                    AddFishScreen(
                        aquariumId = e.arguments?.getLong("id") ?: 0,
                        onDone = { nav.popBackStack() },
                        onCreateOwn = { name, water ->
                            nav.navigate("fishlib/local?name=${android.net.Uri.encode(name)}&water=${android.net.Uri.encode(water)}&back=1")
                        },
                        newLocalSpeciesId = newLocal,
                        onNewLocalConsumed = { handle["newLocalSpecies"] = null },
                    )
                }
                composable("species") {
                    SpeciesListScreen(
                        onOpen = { nav.navigate("species/$it") },
                        onAdd = { nav.navigate("fishlib/new") },
                        onAddLocal = { nav.navigate("fishlib/local") },
                        onQueue = { nav.navigate("fishlib/queue") },
                    )
                }
                composable("species/{sid}") { e ->
                    SpeciesDetailScreen(
                        speciesId = e.arguments?.getString("sid") ?: "",
                        onBack = { nav.popBackStack() },
                        onOpenSpecies = { nav.navigate("species/$it") },
                        onEdit = { nav.navigate("fishlib/edit/$it") },
                        onEditLocal = { nav.navigate("fishlib/local?edit=${android.net.Uri.encode(it)}") },
                        onMakeOwn = { nav.navigate("fishlib/local?from=${android.net.Uri.encode(it)}") },
                        onPublishLocal = { nav.navigate("fishlib/new?fromLocal=${android.net.Uri.encode(it)}") },
                        onTryInPlayground = { nav.navigate("playground?sid=${android.net.Uri.encode(it)}") },
                    )
                }
                composable(
                    "fishlib/new?fromLocal={fromLocal}",
                    arguments = listOf(navArgument("fromLocal") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { e ->
                    val fromLocal = e.arguments?.getString("fromLocal")?.takeIf { it.isNotBlank() }
                    SpeciesEditorScreen(
                        editId = null,
                        fromLocal = fromLocal,
                        onBack = { nav.popBackStack() },
                        onSaved = { id ->
                            // po zveřejnění vlastního druhu zmizí i detail lokální kopie (už neexistuje)
                            nav.navigate("species/$id") { popUpTo(if (fromLocal != null) "species/{sid}" else "fishlib/new?fromLocal={fromLocal}") { inclusive = true } }
                        },
                        onOpenExisting = { id -> nav.navigate("species/$id") { popUpTo("fishlib/new?fromLocal={fromLocal}") { inclusive = true } } },
                    )
                }
                composable(
                    "fishlib/local?edit={edit}&from={from}&name={name}&water={water}&back={back}",
                    arguments = listOf("edit", "from", "name", "water", "back").map {
                        navArgument(it) { type = NavType.StringType; nullable = true; defaultValue = null }
                    },
                ) { e ->
                    val editId = e.arguments?.getString("edit")?.takeIf { it.isNotBlank() }
                    val back = e.arguments?.getString("back") == "1"
                    LocalSpeciesEditorScreen(
                        editId = editId,
                        fromId = e.arguments?.getString("from")?.takeIf { it.isNotBlank() },
                        prefillName = e.arguments?.getString("name"),
                        waterHint = e.arguments?.getString("water"),
                        onBack = { nav.popBackStack() },
                        onSaved = { id ->
                            when {
                                back -> {
                                    nav.previousBackStackEntry?.savedStateHandle?.set("newLocalSpecies", id)
                                    nav.popBackStack()
                                }
                                editId != null -> nav.popBackStack()
                                else -> nav.navigate("species/$id") {
                                    popUpTo("fishlib/local?edit={edit}&from={from}&name={name}&water={water}&back={back}") { inclusive = true }
                                }
                            }
                        },
                    )
                }
                composable("fishlib/edit/{sid}") { e ->
                    val sid = e.arguments?.getString("sid") ?: ""
                    SpeciesEditorScreen(
                        editId = sid,
                        onBack = { nav.popBackStack() },
                        onSaved = { nav.popBackStack() },
                        onOpenExisting = { id -> nav.navigate("species/$id") },
                    )
                }
                composable("fishlib/queue") {
                    SpeciesAdminQueueScreen(onBack = { nav.popBackStack() }, onOpenSpecies = { nav.navigate("species/$it") })
                }
                composable(
                    "messages?section={section}",
                    arguments = listOf(navArgument("section") { type = NavType.IntType; defaultValue = 0 }),
                ) { e ->
                    MessagesScreen(
                        startSection = e.arguments?.getInt("section") ?: 0,
                        onOpenThread = { nav.navigate("admin/$it") },
                        onOpenIdea = { nav.navigate("idea/$it") },
                        onNewIdea = { nav.navigate("ideas/new") },
                    )
                }
                composable("idea/{iid}", arguments = listOf(navArgument("iid") { type = NavType.LongType })) { e ->
                    IdeaDetailScreen(ideaId = e.arguments?.getLong("iid") ?: 0, onBack = { nav.popBackStack() })
                }
                composable("ideas/new") {
                    NewIdeaScreen(
                        onBack = { nav.popBackStack() },
                        onOpenIdea = { id -> nav.navigate("idea/$id") { popUpTo("ideas/new") { inclusive = true } } },
                    )
                }
                composable("admin/{uid}", arguments = listOf(navArgument("uid") { type = NavType.LongType })) { e ->
                    AdminThreadScreen(userId = e.arguments?.getLong("uid") ?: 0, onBack = { nav.popBackStack() })
                }
                composable(
                    "map?sid={sid}",
                    arguments = listOf(navArgument("sid") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { e ->
                    CommunityMapScreen(
                        startSid = e.arguments?.getString("sid"),
                        onBack = { nav.popBackStack() },
                        onOpenSpecies = { nav.navigate("species/$it") },
                    )
                }
                composable("settings") {
                    SettingsScreen(onPlay = { nav.navigate("play") }, onGuide = { nav.navigate("guide") })
                }
                composable(
                    "playground?sid={sid}",
                    arguments = listOf(navArgument("sid") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { e ->
                    PlaygroundScreen(
                        onBack = { nav.popBackStack() },
                        onGuide = { nav.navigate("guide") },
                        onCreated = { id -> nav.navigate("aquarium/$id") { popUpTo("playground?sid={sid}") { inclusive = true } } },
                        initialSpeciesId = e.arguments?.getString("sid"),
                    )
                }
                composable("guide") {
                    GuideScreen(
                        onBack = { nav.popBackStack() },
                        onTryCombo = { c ->
                            PlaygroundState.clear()
                            PlaygroundState.volume = c.volume.toString()
                            PlaygroundState.water = c.water
                            PlaygroundState.temp = Compatibility.fmt(c.temp)
                            c.stock.forEach { (id, n) -> PlaygroundState.setCount(id, n) }
                            PlaygroundState.touched = true
                            nav.navigate("playground")
                        },
                        onOpenSpecies = { nav.navigate("species/$it") },
                    )
                }
                composable("play") {
                    PlayModeScreen(onExit = { nav.popBackStack() })
                }
            }

            AnimatedVisibility(
                visible = toast != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                GlassCard(
                    Modifier.statusBarsPadding().padding(top = 8.dp, start = 24.dp, end = 24.dp),
                    shape = CircleShape,
                    style = GlassStyle.Hero,
                    tint = androidx.compose.ui.graphics.Color(0x33FFC107),
                ) {
                    Text(toast ?: "", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), fontWeight = FontWeight.SemiBold)
                }
            }

            AnimatedVisibility(
                visible = showNav,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                GlassNavBar(
                    items = tabs,
                    selected = selectedTab,
                    onSelect = { nav.goTab(tabs[it].route) },
                    modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }
}
