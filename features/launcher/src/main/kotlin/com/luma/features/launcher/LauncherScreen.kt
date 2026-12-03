package com.luma.features.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.luma.core.actions.GestureKind
import com.luma.core.database.homelayout.HomeArrangement
import com.luma.core.database.homelayout.HomeCell
import com.luma.core.database.homelayout.HomeKey
import com.luma.core.database.homelayout.HomeLayoutDefaults
import com.luma.core.database.homelayout.HomeLayoutSnapshot
import com.luma.core.design.LumaSpacing
import com.luma.core.glass.GlassNotification
import com.luma.core.glass.LocalGlassMaterial
import com.luma.core.preferences.WallpaperMode
import com.luma.features.launcher.model.DropTarget
import com.luma.features.launcher.model.DropTargetResolver
import com.luma.features.launcher.model.DropZones
import com.luma.features.launcher.model.HomeLayoutOps
import com.luma.integrations.android.LauncherApp
import kotlinx.coroutines.delay

/** How long a toast-like notice stays up. */
private const val NOTICE_MILLIS = 2_400L

/**
 * Luma's home screen.
 *
 * A paged, adaptive grid of app shortcuts fills the screen; a glass dock above the
 * navigation bar holds up to [HomeLayoutSnapshot.DOCK_CAPACITY] apps and the button that
 * opens the app drawer (search + every installed app). Swipe up on the pages or tap the
 * dock button to open it; long-press an app there to pin it to the current page. On the
 * grid, long-press and drag to rearrange (the outer quarters of a cell insert before /
 * after it); drop an app squarely on another app to make a folder, or on a folder to join
 * it; drop on the dock to mount an app there (folders stay on pages: a dock slot is one
 * tap); drop on Remove to take a cell off the home screen. Tap a folder to open it on a
 * sheet. Long-press an empty part of the grid for Home settings (wallpaper, default Home,
 * reset).
 *
 * Every change is computed by [HomeLayoutOps] (pure) and persisted as one whole-layout
 * write, so what is on screen and what is stored can never drift.
 *
 * The screen knows nothing about Android: the activity hands it the layout snapshot, the
 * app catalog, the wallpaper choice and callbacks, and whether Luma is the default Home.
 * What it can do is exactly what those callbacks do.
 */
@Composable
fun LauncherScreen(
    layout: HomeLayoutSnapshot,
    apps: List<LauncherApp>,
    wallpaper: WallpaperMode,
    isDefaultHome: Boolean,
    canRequestHomeRole: Boolean,
    onLaunch: (packageName: String) -> Boolean,
    onLayoutChange: (arrangement: HomeArrangement) -> Unit,
    onWallpaperChange: (mode: WallpaperMode) -> Unit,
    onRequestHomeRole: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenGestures: () -> Unit,
    /** Free gestures the host binds to actions (Phase 5). Swipe up stays the drawer. */
    onGesture: (GestureKind) -> Unit,
    /**
     * Phase 5.4: the widgets for the page being shown, drawn above the app grid. The
     * launcher does not know what a widget is — the host composes them — only how much
     * height they take, which it subtracts from the grid so no app is ever hidden.
     */
    widgetStrip: (@Composable (page: Int) -> Unit)? = null,
    /** Opens the widget picker for the page being shown; `null` hides the entry point. */
    onOpenWidgets: ((page: Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val material = LocalGlassMaterial.current
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Adaptive grid: wider screens get a fifth column; rows follow the height left
        // once the dock, the page dots, the page padding and the system bars have had
        // theirs (each row costs its cell plus the gap under it).
        var stripHeight by remember { mutableStateOf(0.dp) }
        val columns = if (maxWidth >= 600.dp) 5 else 4
        val dockCapacity = if (screenWidthDp >= 380) HomeLayoutSnapshot.DOCK_CAPACITY else HomeLayoutSnapshot.DOCK_CAPACITY - 1
        // The widget strip (when the host provides one and it has content) takes its
        // measured height from the grid; the layout then reflows so nothing is hidden.
        val rows = ((maxHeight - 136.dp - stripHeight) / (CELL_HEIGHT + GRID_GAP)).toInt().coerceIn(3, 8)
        val pageCapacity = columns * rows
        val cellWidth = (maxWidth - GRID_HORIZONTAL_PADDING * 2 - GRID_GAP * (columns - 1)) / columns

        val appsByPackage = remember(apps) { apps.associateBy { it.packageName } }
        val pagerState = rememberPagerState(pageCount = { layout.pageCount })

        val arrangement = layout.arrangement
        val drag = remember { DragController() }
        drag.layout = arrangement
        drag.onLayoutChange = onLayoutChange
        drag.columns = columns
        drag.rows = rows
        drag.page = pagerState.settledPage
        drag.pageCapacity = pageCapacity
        drag.dockCapacity = dockCapacity
        // The drag's drop targets go away with the drag. (Inside the constraints scope, where `drag` lives.)
        DisposableEffect(drag) {
            onDispose { drag.cancel() }
        }

        val onWallpaper = wallpaper == WallpaperMode.SYSTEM
        val labelColor = if (onWallpaper) Color.White else material.contentColor
        val labelShadow = if (onWallpaper) Shadow(Color.Black.copy(alpha = 0.55f), blurRadius = 6f) else null

        var drawerOpen by rememberSaveable { mutableStateOf(false) }
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        var resetConfirm by rememberSaveable { mutableStateOf(false) }
        var query by rememberSaveable { mutableStateOf("") }
        var notice by remember { mutableStateOf<String?>(null) }
        var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
        // Shown inside the folder sheet (its own window hides a notification); cleared with it.
        var folderFeedback by remember { mutableStateOf<String?>(null) }
        val openFolder = openFolderId?.let { layout.folder(it) }

        fun launch(packageName: String) {
            val label = appsByPackage[packageName]?.label ?: packageName
            if (!onLaunch(packageName)) notice = "Couldn't open $label"
        }

        BackHandler(enabled = openFolderId != null || resetConfirm || settingsOpen || drawerOpen) {
            when {
                openFolderId != null -> {
                    openFolderId = null
                    folderFeedback = null
                }
                resetConfirm -> resetConfirm = false
                settingsOpen -> settingsOpen = false
                else -> {
                    drawerOpen = false
                    query = ""
                }
            }
        }

        // Reconciliation with the catalog and the screen. Each effect writes only when
        // something is actually off, so none of them can loop.
        LaunchedEffect(arrangement, appsByPackage) {
            // Only once the catalog is known: an empty catalog must never wipe the layout.
            if (apps.isNotEmpty()) {
                val pruned = HomeLayoutOps.prune(arrangement, appsByPackage.keys)
                if (pruned != arrangement) onLayoutChange(pruned)
            }
        }
        LaunchedEffect(layout.needsFirstRunLayout, apps, pageCapacity, dockCapacity) {
            if (layout.needsFirstRunLayout && apps.isNotEmpty()) {
                onLayoutChange(HomeArrangement(HomeLayoutDefaults.populate(apps.map { it.packageName }, pageCapacity, dockCapacity)))
            }
        }
        LaunchedEffect(layout.dockItems.size, dockCapacity, pageCapacity, arrangement) {
            if (layout.dockItems.size > dockCapacity) {
                onLayoutChange(HomeLayoutOps.fitDock(arrangement, dockCapacity, pageCapacity))
            }
        }
        LaunchedEffect(pageCapacity, dockCapacity, arrangement) {
            // A smaller grid (widget strip added, rotation) spills overflow onto the next
            // page instead of dropping the last row; a no-op once everything fits.
            val fitted = HomeLayoutOps.fitPages(arrangement, pageCapacity, dockCapacity)
            if (fitted != arrangement) onLayoutChange(fitted)
        }
        LaunchedEffect(openFolderId, arrangement) {
            // The open folder is gone (emptied, removed, unpacked): close the sheet over nothing.
            val id = openFolderId
            if (id != null && arrangement.folder(id) == null) {
                openFolderId = null
                folderFeedback = null
            }
        }
        LaunchedEffect(notice) {
            if (notice != null) {
                delay(NOTICE_MILLIS)
                notice = null
            }
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            widgetStrip?.let { strip ->
                Box(
                    Modifier.onSizeChanged { size -> stripHeight = with(density) { size.height.toDp() } },
                ) {
                    strip(pagerState.settledPage)
                }
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { drag.gridZone = it.boundsInRoot() }
                    .pointerInput(Unit) {
                        // Swipe up on the pages opens the app drawer.
                        var accumulated = 0f
                        val threshold = 48.dp.toPx()
                        detectVerticalDragGestures(
                            onDragEnd = {
                                when {
                                    accumulated < -threshold -> drawerOpen = true
                                    accumulated > threshold -> onGesture(GestureKind.SWIPE_DOWN)
                                }
                                accumulated = 0f
                            },
                            onDragCancel = { accumulated = 0f },
                        ) { change, dy ->
                            accumulated += dy
                            change.consume()
                        }
                    },
                beyondViewportPageCount = 0,
            ) { page ->
                HomeGridPage(
                    cells = layout.pageCells(page).filter { it.isVisibleOnHome(apps, appsByPackage) },
                    appsByPackage = appsByPackage,
                    columns = columns,
                    rows = rows,
                    cellWidth = cellWidth,
                    labelColor = labelColor,
                    labelShadow = labelShadow,
                    drag = drag,
                    onTap = ::launch,
                    onOpenFolder = { folder ->
                        openFolderId = folder.id
                        folderFeedback = null
                    },
                    onLongPressEmpty = { settingsOpen = true },
                    onDoubleTapEmpty = { onGesture(GestureKind.DOUBLE_TAP) },
                    onOpenDrawer = { drawerOpen = true },
                )
            }

            Spacer(Modifier.height(LumaSpacing.xs))
            PageDots(count = layout.pageCount, current = pagerState.currentPage, color = labelColor)
            Spacer(Modifier.height(LumaSpacing.sm))

            HomeDock(
                items = layout.dockItems.filter { apps.isEmpty() || it.packageName in appsByPackage },
                capacity = dockCapacity,
                appsByPackage = appsByPackage,
                dragging = drag.current?.key,
                drag = drag,
                onTap = ::launch,
                onOpenDrawer = { drawerOpen = true },
            )
            Spacer(Modifier.height(LumaSpacing.sm))
        }

        drag.current?.let { state ->
            val target = DropTargetResolver.resolve(
                pointer = state.pointer,
                zones = DropZones(grid = drag.gridZone, dockSlots = drag.dockZone, remove = drag.removeZone),
                columns = columns,
                rows = rows,
                page = pagerState.settledPage,
                dockCapacity = dockCapacity,
            )
            RemoveTarget(
                label = dragLabel(state.key, appsByPackage),
                hovered = target == DropTarget.Remove,
                onPositioned = { drag.removeZone = it },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().zIndex(2f),
            )
            DragGhost(
                key = state.key,
                folderMembers = (state.key as? HomeKey.Folder)?.let { layout.folder(it.id)?.members } ?: emptyList(),
                appsByPackage = appsByPackage,
                pointer = state.pointer,
                density = density,
                modifier = Modifier.zIndex(3f),
            )
        }

        AppDrawerSheet(
            visible = drawerOpen,
            apps = apps,
            query = query,
            onQueryChange = { query = it },
            onDismiss = {
                drawerOpen = false
                query = ""
            },
            onOpen = { launch(it.packageName) },
            onPin = { app ->
                val next = HomeLayoutOps.add(arrangement, app.packageName, pagerState.settledPage, pageCapacity, dockCapacity)
                if (next == arrangement) {
                    notice = "${app.label} is already on your Home"
                } else {
                    onLayoutChange(next)
                    notice = "Added ${app.label} to Home"
                }
            },
            onOpenSettings = {
                drawerOpen = false
                settingsOpen = true
            },
            feedback = notice,
        )

        HomeFolderSheet(
            visible = openFolderId != null,
            folder = openFolder,
            appsByPackage = appsByPackage,
            onDismiss = {
                openFolderId = null
                folderFeedback = null
            },
            onLaunch = ::launch,
            onRename = { label ->
                openFolder?.let { folder -> onLayoutChange(HomeLayoutOps.renameFolder(arrangement, folder.id, label)) }
            },
            onRemoveMember = { packageName ->
                openFolder?.let { folder ->
                    onLayoutChange(HomeLayoutOps.removeFromFolder(arrangement, folder.id, packageName, pageCapacity, dockCapacity))
                    folderFeedback = "Took ${appsByPackage[packageName]?.label ?: packageName} out — it's on page ${folder.page + 1}"
                }
            },
            onUnpack = {
                openFolder?.let { folder ->
                    onLayoutChange(HomeLayoutOps.unpackFolder(arrangement, folder.id, pageCapacity, dockCapacity))
                    notice = "Unpacked ${folder.label ?: "folder"} onto page ${folder.page + 1}"
                }
            },
            onRemoveFolder = {
                openFolder?.let { folder ->
                    onLayoutChange(HomeLayoutOps.remove(arrangement, HomeKey.Folder(folder.id)))
                    notice = "Removed ${folder.label ?: "folder"} from Home"
                }
            },
            feedback = folderFeedback,
        )

        HomeSettingsSheet(
            visible = settingsOpen,
            wallpaper = wallpaper,
            isDefaultHome = isDefaultHome,
            canRequestHomeRole = canRequestHomeRole,
            onDismiss = { settingsOpen = false },
            onWallpaperChange = onWallpaperChange,
            onRequestHomeRole = onRequestHomeRole,
            onOpenHomeSettings = onOpenHomeSettings,
            onResetRequest = { resetConfirm = true },
            onOpenGestures = onOpenGestures,
            onOpenWidgets = onOpenWidgets?.let { open -> { open(pagerState.settledPage) } },
        )

        ResetDialog(
            visible = resetConfirm,
            appCount = apps.size,
            onDismiss = { resetConfirm = false },
            onConfirm = {
                resetConfirm = false
                settingsOpen = false
                onLayoutChange(HomeArrangement(HomeLayoutDefaults.populate(apps.map { it.packageName }, pageCapacity, dockCapacity)))
                notice = "Home layout reset"
            },
        )

        notice?.let { text ->
            GlassNotification(
                title = "Luma Home",
                body = text,
                visible = true,
                onDismiss = { notice = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(LumaSpacing.md)
                    .zIndex(4f),
            )
        }
    }

    }

/** Cells to draw: apps only once the catalog knows them (an empty catalog is "not loaded yet"); folders always. */
private fun HomeCell.isVisibleOnHome(apps: List<LauncherApp>, appsByPackage: Map<String, LauncherApp>): Boolean = when (this) {
    is HomeCell.App -> apps.isEmpty() || item.packageName in appsByPackage
    is HomeCell.Folder -> true
}

/** The Remove target's wording: the app's name, or "folder" for a folder. */
private fun dragLabel(key: HomeKey, appsByPackage: Map<String, LauncherApp>): String = when (key) {
    is HomeKey.App -> appsByPackage[key.packageName]?.label ?: "app"
    is HomeKey.Folder -> "folder"
}
