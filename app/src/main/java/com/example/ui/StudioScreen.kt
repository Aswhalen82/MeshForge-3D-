package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.renderer.ViewportSurfaceView
import com.example.ui.components.AddMeshBottomSheet
import com.example.ui.components.InspectorHeaderRow
import com.example.ui.components.InspectorTabContent
import com.example.ui.components.LeftToolRail
import com.example.ui.components.QuickExplodeFloatingBar
import com.example.ui.components.StudioBottomDockBar
import com.example.ui.components.StudioStatsStrip
import com.example.ui.components.ViewportTopBar
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.StudioViewModel

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importModelFromUri(context.contentResolver, uri)
        }
    }

    val exportObjLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportSceneToObj(context.contentResolver, uri)
        }
    }

    val launchFileImport = {
        importLauncher.launch(arrayOf("*/*"))
    }

    val launchObjExport = {
        val safeTitle = state.sceneTitle.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "_")
        exportObjLauncher.launch("${safeTitle.ifBlank { "meshforge_scene" }}.obj")
    }

    BackHandler(enabled = state.activeInspectorTab != null || state.showAddMeshSheet || state.hudMinimal) {
        when {
            state.showAddMeshSheet -> viewModel.setAddMeshSheetVisible(false)
            state.hudMinimal -> viewModel.toggleHudMinimal()
            else -> viewModel.closeInspector()
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    val surfaceViewRef = remember {
        ViewportSurfaceView(
            context = context,
            camera = viewModel.camera,
            onCameraOrientationChanged = { yaw, pitch ->
                viewModel.onCameraOrientationChanged(yaw, pitch)
            },
            onObjectTapped = { hitId ->
                viewModel.onViewportObjectTapped(hitId)
            },
            onDoubleTapReset = { viewModel.focusSelectedOrScene() }
        )
    }

    DisposableEffect(lifecycleOwner, surfaceViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> surfaceViewRef.onResume()
                Lifecycle.Event.ON_PAUSE -> surfaceViewRef.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val renderSnapshot = state.toRenderState()
    LaunchedEffect(renderSnapshot, state.panToolActive) {
        surfaceViewRef.viewportRenderer.renderState = renderSnapshot
        surfaceViewRef.panToolActive = state.panToolActive
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideLayout = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Full-bleed 3D Viewport + Clean Non-Overlapping HUD Stack
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Real-time OpenGL ES 3D Canvas
                AndroidView(
                    factory = { surfaceViewRef },
                    modifier = Modifier.fillMaxSize()
                )

                // Structured HUD Overlay Column: upper space dynamically adapts above the bottom sheet (ZERO overlap!)
                Column(modifier = Modifier.fillMaxSize()) {
                    // Upper Unobstructed Viewport HUD Zone
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        // Top Bar + Compact Shading Switcher + Live 3D Axis Gizmo
                        ViewportTopBar(
                            sceneTitle = state.sceneTitle,
                            formatBadge = state.formatBadge,
                            shadingMode = state.shadingMode,
                            hudMinimal = state.hudMinimal,
                            cameraYawDeg = state.cameraYawDeg,
                            cameraPitchDeg = state.cameraPitchDeg,
                            onShadingModeSelected = viewModel::setShadingMode,
                            onSelectCameraPreset = viewModel::applyCameraPreset,
                            onImportClick = launchFileImport,
                            onToggleHudMinimal = viewModel::toggleHudMinimal,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        // Left Floating Studio Rail (auto-hides in minimal mode, never collides with bottom sheet)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !state.hudMinimal,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 10.dp, top = 44.dp)
                        ) {
                            LeftToolRail(
                                isExplodeActive = state.showQuickExplodeBar || state.explodeAmount > 0.01f,
                                panToolActive = state.panToolActive,
                                autoRotate = state.autoRotate,
                                onToggleQuickExplode = viewModel::toggleQuickExplodeBar,
                                onAddMeshClick = { viewModel.setAddMeshSheetVisible(true) },
                                onTogglePanTool = viewModel::togglePanTool,
                                onToggleAutoRotate = viewModel::toggleAutoRotate,
                                onFocusCamera = viewModel::focusSelectedOrScene
                            )
                        }

                        // Lower Floating Stack inside Viewport Zone: Snackbar + Quick Explode Bar + Stats Strip
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SnackbarHost(hostState = snackbarHostState) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = !state.hudMinimal &&
                                    state.showQuickExplodeBar &&
                                    state.activeInspectorTab != InspectorTab.DISASSEMBLE,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                QuickExplodeFloatingBar(
                                    explodeAmount = state.explodeAmount,
                                    canExplode = state.objects.size > 1,
                                    onExplodeAmountChange = viewModel::setExplodeAmount,
                                    onSplitClick = viewModel::splitSelectedMesh,
                                    onResetClick = { viewModel.setExplodeAmount(0f) },
                                    onCloseClick = viewModel::toggleQuickExplodeBar
                                )
                            }

                            AnimatedVisibility(
                                visible = !state.hudMinimal,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                StudioStatsStrip(
                                    objectCount = state.objects.size,
                                    vertexCount = state.totalVertices,
                                    triangleCount = state.totalTriangles,
                                    selectedName = state.selectedObject?.name,
                                    explodePercent = (state.explodeAmount * 100).toInt()
                                )
                            }
                        }
                    }

                    // Bottom Sheet Inspector (Compact/Phone Screens)
                    if (!isWideLayout) {
                        val activeTab = state.activeInspectorTab
                        AnimatedVisibility(
                            visible = !state.hudMinimal && activeTab != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            if (activeTab != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 210.dp, max = 310.dp)
                                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                                        .border(
                                            width = 0.75.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    InspectorHeaderRow(tab = activeTab, onClose = viewModel::closeInspector)
                                    InspectorTabContent(
                                        tab = activeTab,
                                        state = state,
                                        onExplodeAmountChange = viewModel::setExplodeAmount,
                                        onExplodeModeSelected = viewModel::setExplodeMode,
                                        onSliceAxisSelected = viewModel::setSliceAxis,
                                        onSliceNormalizedChange = viewModel::setSliceNormalized,
                                        onToggleSliceFlip = viewModel::toggleSliceFlip,
                                        onIsolateSelected = viewModel::isolateSelected,
                                        onToggleGhostOthers = viewModel::toggleGhostOthers,
                                        onPeelSelected = viewModel::peelSelectedPart,
                                        onSplitSelectedMesh = viewModel::splitSelectedMesh,
                                        onReassembleAll = viewModel::reassembleAll,
                                        onSelectObject = viewModel::selectObject,
                                        onToggleVisibility = viewModel::toggleObjectVisibility,
                                        onDuplicateSelected = viewModel::duplicateSelected,
                                        onDeleteObject = viewModel::deleteObject,
                                        onClearScene = viewModel::clearScene,
                                        onExportObj = launchObjExport,
                                        onUpdateTransform = viewModel::updateSelectedTransform,
                                        onResetTransform = viewModel::resetSelectedTransform,
                                        onUpdateMaterial = viewModel::updateSelectedMaterial,
                                        onSelectMatCap = viewModel::setMatCapPreset,
                                        onLightAzimuthChange = viewModel::setLightAzimuth,
                                        onLightElevationChange = viewModel::setLightElevation,
                                        onToggleGrid = viewModel::toggleGrid,
                                        onToggleWireframeOverlay = viewModel::toggleWireframeOverlay,
                                        onToggleSmoothShading = viewModel::toggleSmoothShading,
                                        onSelectViewportTheme = viewModel::setViewportTheme,
                                        onLoadShowcase = { viewModel.loadShowcase(it) },
                                        onAddPrimitive = viewModel::addPrimitive,
                                        onImportClick = launchFileImport
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Dock Bar (smoothly hides in fullscreen HUD focus mode)
                    AnimatedVisibility(
                        visible = !state.hudMinimal,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        StudioBottomDockBar(
                            activeTab = state.activeInspectorTab,
                            isDisassemblyActive = state.isDisassemblyActive,
                            onSelectTab = viewModel::selectInspectorTab
                        )
                    }
                }

                // Loading Overlay while parsing large .GLB / splitting dense meshes
                if (state.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.loading_model),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Adaptive Tablet / Landscape Docked Right N-Panel
            if (isWideLayout && !state.hudMinimal && state.activeInspectorTab != null) {
                val activeTab = state.activeInspectorTab!!
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                        .border(0.5.dp, MaterialTheme.colorScheme.outline)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(14.dp)
                ) {
                    InspectorHeaderRow(tab = activeTab, onClose = viewModel::closeInspector)
                    InspectorTabContent(
                        tab = activeTab,
                        state = state,
                        onExplodeAmountChange = viewModel::setExplodeAmount,
                        onExplodeModeSelected = viewModel::setExplodeMode,
                        onSliceAxisSelected = viewModel::setSliceAxis,
                        onSliceNormalizedChange = viewModel::setSliceNormalized,
                        onToggleSliceFlip = viewModel::toggleSliceFlip,
                        onIsolateSelected = viewModel::isolateSelected,
                        onToggleGhostOthers = viewModel::toggleGhostOthers,
                        onPeelSelected = viewModel::peelSelectedPart,
                        onSplitSelectedMesh = viewModel::splitSelectedMesh,
                        onReassembleAll = viewModel::reassembleAll,
                        onSelectObject = viewModel::selectObject,
                        onToggleVisibility = viewModel::toggleObjectVisibility,
                        onDuplicateSelected = viewModel::duplicateSelected,
                        onDeleteObject = viewModel::deleteObject,
                        onClearScene = viewModel::clearScene,
                        onExportObj = launchObjExport,
                        onUpdateTransform = viewModel::updateSelectedTransform,
                        onResetTransform = viewModel::resetSelectedTransform,
                        onUpdateMaterial = viewModel::updateSelectedMaterial,
                        onSelectMatCap = viewModel::setMatCapPreset,
                        onLightAzimuthChange = viewModel::setLightAzimuth,
                        onLightElevationChange = viewModel::setLightElevation,
                        onToggleGrid = viewModel::toggleGrid,
                        onToggleWireframeOverlay = viewModel::toggleWireframeOverlay,
                        onToggleSmoothShading = viewModel::toggleSmoothShading,
                        onSelectViewportTheme = viewModel::setViewportTheme,
                        onLoadShowcase = { viewModel.loadShowcase(it) },
                        onAddPrimitive = viewModel::addPrimitive,
                        onImportClick = launchFileImport
                    )
                }
            }
        }
    }

    if (state.showAddMeshSheet) {
        AddMeshBottomSheet(
            onDismiss = { viewModel.setAddMeshSheetVisible(false) },
            onAddPrimitive = viewModel::addPrimitive
        )
    }
}
