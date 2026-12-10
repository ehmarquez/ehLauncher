package com.ehmarquez.ehlauncher.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import com.ehmarquez.ehlauncher.home.HomeLayout
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ehmarquez.ehlauncher.DrawerMode
import com.ehmarquez.ehlauncher.LauncherViewModel
import com.ehmarquez.ehlauncher.data.AppEntry
import com.ehmarquez.ehlauncher.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val IconSize = 40.dp
private val HomeIconSize = 48.dp
private val RailWidth = 32.dp

/**
 * The whole launcher: the home screen is always there, and the app drawer slides
 * up over it. Home press and Back both end up on the plain home screen.
 */
@Composable
fun LauncherRoot(vm: LauncherViewModel) {
    val drawer by vm.drawer.collectAsStateWithLifecycle()

    // A launcher must never close on Back. The drawer registers its own handler on top of this one.
    BackHandler(enabled = true) {}

    Box(Modifier.fillMaxSize()) {
        HomeScreen(vm)
        AnimatedVisibility(
            visible = drawer != DrawerMode.Closed,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            // The mode is read when the drawer first appears, so a swipe up never focuses search.
            DrawerScreen(vm, focusSearchOnOpen = drawer == DrawerMode.Search)
        }
    }
}

// ---------------------------------------------------------------- Home

/** An icon being dragged: its key and where the finger is, in screen coordinates. */
private class DragState {
    var key by mutableStateOf<String?>(null)
    var pos by mutableStateOf(Offset.Zero)
    var travel by mutableFloatStateOf(0f)

    /** False for a plain long-press, which opens the icon's menu instead of moving it. */
    val moved: Boolean get() = travel > 24f
}

@Composable
private fun HomeScreen(vm: LauncherViewModel) {
    val home by vm.home.collectAsStateWithLifecycle()
    val layout = home.layout
    val pagerState = rememberPagerState(pageCount = { layout.pageCount })
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 72.dp.toPx() }
    val edgeZone = with(density) { 40.dp.toPx() }
    val gridPadding = with(density) { 8.dp.toPx() }
    val drag = remember { DragState() }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }

    fun drop() {
        val key = drag.key ?: return
        val p = drag.pos
        when {
            dockBounds.contains(p) -> {
                val col = ((p.x - dockBounds.left) / (dockBounds.width / layout.columns)).toInt()
                vm.moveOnHome(key, HomeLayout.DOCK, col.coerceIn(0, layout.columns - 1), 0)
            }
            gridBounds.contains(p) -> {
                val cellW = (gridBounds.width - 2 * gridPadding) / layout.columns
                val cellH = (gridBounds.height - 2 * gridPadding) / layout.rows
                val col = ((p.x - gridBounds.left - gridPadding) / cellW).toInt().coerceIn(0, layout.columns - 1)
                val row = ((p.y - gridBounds.top - gridPadding) / cellH).toInt().coerceIn(0, layout.rows - 1)
                vm.moveOnHome(key, pagerState.currentPage, col, row)
            }
        }
    }

    // Holding a dragged icon at the left or right edge flips the page, so it can be carried across pages.
    val edge = if (drag.key == null) 0 else when {
        drag.pos.x < gridBounds.left + edgeZone -> -1
        drag.pos.x > gridBounds.right - edgeZone -> 1
        else -> 0
    }
    LaunchedEffect(edge) {
        if (edge != 0) {
            delay(500)
            while (true) {
                val target = pagerState.currentPage + edge
                if (target in 0 until pagerState.pageCount) pagerState.animateScrollToPage(target)
                delay(800)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                // Swipe up anywhere on the home screen opens the drawer. Sideways swipes still go to the pager.
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total < -swipeThreshold && drag.key == null) vm.openDrawer() },
                        onDragCancel = { total = 0f },
                    ) { _, dy -> total += dy }
                }
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = drag.key == null,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { gridBounds = it.boundsInRoot() },
            ) { page ->
                Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp)) {
                    for (row in 0 until layout.rows) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            for (col in 0 until layout.columns) {
                                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                                    layout.itemAt(page, col, row)?.let { home.apps[it.key] }
                                        ?.let { HomeIcon(it, vm, drag, ::drop) }
                                }
                            }
                        }
                    }
                }
            }
            PageDots(pagerState.pageCount, pagerState.currentPage, onTap = vm::openSearch)
            // The dock stays put while pages change.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(84.dp)
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                    .onGloballyPositioned { dockBounds = it.boundsInRoot() },
            ) {
                for (col in 0 until layout.columns) {
                    Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                        layout.itemAt(HomeLayout.DOCK, col, 0)?.let { home.apps[it.key] }
                            ?.let { HomeIcon(it, vm, drag, ::drop) }
                    }
                }
            }
        }

        // The icon under the finger while dragging.
        val dragged = drag.key?.let { home.apps[it] }
        if (dragged != null && drag.moved) {
            val icon = rememberIcon(dragged, vm.repository, HomeIconSize)
            val half = with(density) { HomeIconSize.toPx() / 2 }
            icon?.let {
                Image(
                    it,
                    contentDescription = null,
                    modifier = Modifier
                        .size(HomeIconSize)
                        .offset { IntOffset((drag.pos.x - half).roundToInt(), (drag.pos.y - half).roundToInt()) }
                        .scale(1.15f),
                )
            }
        }
    }
}

/** The dots double as the search button, as on OnePlus: one tap opens the drawer with the keyboard up. */
@Composable
private fun PageDots(count: Int, current: Int, onTap: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clickable(onClick = onTap),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (i == current) 8.dp else 6.dp)
                    .background(Color.White.copy(alpha = if (i == current) 1f else 0.5f), CircleShape)
            )
        }
    }
}

/**
 * A home screen icon. Tap launches it. Long-press and drag moves it; long-press and release
 * without moving opens its menu.
 */
@Composable
private fun HomeIcon(app: AppEntry, vm: LauncherViewModel, drag: DragState, onDrop: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    val icon = rememberIcon(app, vm.repository, HomeIconSize)
    Box(Modifier.onGloballyPositioned { rootPos = it.positionInRoot() }) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(if (drag.key == app.key && drag.moved) 0f else 1f)
                .clickable { vm.launch(app) }
                .pointerInput(app.key) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { start ->
                            drag.key = app.key
                            drag.pos = rootPos + start
                            drag.travel = 0f
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            drag.pos += amount
                            drag.travel += amount.getDistance()
                        },
                        onDragEnd = {
                            if (drag.moved) onDrop() else menuOpen = true
                            drag.key = null
                        },
                        onDragCancel = { drag.key = null },
                    )
                }
                .padding(4.dp),
        ) {
            val bmp = icon
            if (bmp != null) Image(bmp, contentDescription = app.label, modifier = Modifier.size(HomeIconSize))
            else Spacer(Modifier.size(HomeIconSize))
            Text(
                app.label,
                color = Color.White,
                style = TextStyle(fontSize = 11.sp, shadow = Shadow(Color.Black, Offset(0f, 1f), 4f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text("Remove from home") }, onClick = {
                menuOpen = false
                vm.removeFromHome(app)
            })
            DropdownMenuItem(text = { Text("App info") }, onClick = {
                menuOpen = false
                vm.repository.openAppInfo(app)
            })
        }
    }
}

// ---------------------------------------------------------------- Drawer

@Composable
private fun DrawerScreen(vm: LauncherViewModel, focusSearchOnOpen: Boolean) {
    val query by vm.query.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Search starts only from the page dots, or by tapping the search bar. Opening by swipe leaves it alone.
    LaunchedEffect(Unit) {
        if (focusSearchOnOpen) {
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    // Back clears the search first, then closes the drawer.
    BackHandler {
        if (query.isNotEmpty()) {
            vm.setQuery("")
            focusManager.clearFocus()
        } else {
            vm.closeDrawer()
        }
    }
    LaunchedEffect(query.isEmpty()) { listState.scrollToItem(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .safeDrawingPadding()
            .imePadding()
    ) {
        SearchBar(query, onChange = vm::setQuery, onGo = vm::launchTop, modifier = Modifier.focusRequester(focusRequester))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(end = if (state.letterIndex != null) RailWidth else 0.dp),
            ) {
                items(state.items, key = { it.key }) { app ->
                    AppRow(
                        app,
                        vm.repository,
                        onLaunch = { vm.launch(app) },
                        onAddToHome = {
                            vm.addToHome(app)
                            Toast.makeText(context, "Added ${app.label} to home", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }

            val letterIndex = state.letterIndex
            if (letterIndex != null) {
                val current by remember(letterIndex) {
                    derivedStateOf { letterIndex.letterAt(listState.firstVisibleItemIndex) }
                }
                LetterRail(
                    index = letterIndex,
                    current = current,
                    // scrollToItem, never animateScrollToItem: the jump is instant by design.
                    onJump = { position -> scope.launch { listState.scrollToItem(position) } },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, onGo: () -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text("Search apps") },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Go,
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/** Icon from the memory cache at once, otherwise loaded off the main thread. */
@Composable
private fun rememberIcon(app: AppEntry, repo: AppRepository, size: androidx.compose.ui.unit.Dp): ImageBitmap? {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<ImageBitmap?>(repo.cachedIcon(app)?.asImageBitmap(), app.key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { repo.loadIcon(app, sizePx)?.asImageBitmap() }
        }
    }
    return icon
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(app: AppEntry, repo: AppRepository, onLaunch: () -> Unit, onAddToHome: () -> Unit) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val icon = rememberIcon(app, repo, IconSize)

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onLaunch, onLongClick = { menuOpen = true })
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            val bmp = icon
            if (bmp != null) {
                Image(bmp, contentDescription = null, modifier = Modifier.size(IconSize))
            } else {
                Spacer(Modifier.size(IconSize))
            }
            Spacer(Modifier.width(16.dp))
            Text(
                app.label,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text("Add to home") }, onClick = {
                menuOpen = false
                onAddToHome()
            })
            DropdownMenuItem(text = { Text("App info") }, onClick = {
                menuOpen = false
                repo.openAppInfo(app)
            })
            DropdownMenuItem(text = { Text("Uninstall") }, onClick = {
                menuOpen = false
                context.startActivity(
                    Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            })
        }
    }
}
