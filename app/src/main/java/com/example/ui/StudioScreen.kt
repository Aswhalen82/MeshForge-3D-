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
import com.example.ui.components.AxisGizmoWidget
import com.example.ui.components.InspectorHeaderRow
import com.example.ui.components.InspectorTabContent
import com.example.ui.components.LeftToolRail
import com.example.ui.components.StudioBottomDockBar
import com.example.ui.components.StudioStatsStrip
import com.example.ui.components.ViewportTopBar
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

    // Zero-permission Android SAF Document Picker supporting .glb, .gltf, .obj, .stl, .ply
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

    // Back gesture dismisses open inspector or Add Mesh sheet before exiting app
    BackHandler(enabled = state.activeInspectorTab != null || state.showAddMeshSheet) {
        if (state.showAddMeshSheet) {
            viewModel.setAddMeshSheetVisible(false)
        } else {
            viewModel.closeInspector()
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

    // Push latest render snapshot into OpenGL renderer whenever UI state updates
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
            // Main 3D Viewport Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Full-bleed OpenGL ES 3D Viewport
                AndroidView(
                    factory = { surfaceViewRef },
                    modifier = Modifier.fillMaxSize()
                )

                // Top Studio Header + Shading Mode Switcher
                ViewportTopBar(
                    sceneTitle = state.sceneTitle,
                    formatBadge = state.formatBadge,
                    shadingMode = state.shadingMode,
                    onShadingModeSelected = viewModel::setShadingMode,
                    onImportClick = launchFileImport,
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                // Left Floating Blender-Style Tool Rail
                LeftToolRail(
                    panToolActive = state.panToolActive,
                    showWireframeOverlay = state.showWireframeOverlay,
                    smoothShading = state.smoothShading,
                    autoRotate = state.autoRotate,
                    onTogglePanTool = viewModel::togglePanTool,
                    onAddMeshClick = { viewModel.setAddMeshSheetVisible(true) },
                    onToggleWireframeOverlay = viewModel::toggleWireframeOverlay,
                    onToggleSmoothShading = viewModel::toggleSmoothShading,
                    onToggleAutoRotate = viewModel::toggleAutoRotate,
                    onFocusCamera = viewModel::focusSelectedOrScene,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                )

                // Top-Right Interactive 3D XYZ Axis Gizmo
                AxisGizmoWidget(
                    yawDeg = state.cameraYawDeg,
                    pitchDeg = state.cameraPitchDeg,
                    onSelectPreset = viewModel::applyCameraPreset,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 122.dp, end = 12.dp)
                )

                // Bottom HUD Stack (Stats + Expandable Panel on Compact Screens + Dock)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    // Compact Geometry Stats Strip + Gesture Tip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioStatsStrip(
                            objectCount = state.objects.size,
                            vertexCount = state.totalVertices,
                            triangleCount = state.totalTriangles,
                            selectedName = state.selectedObject?.name
                        )
                    }

                    // Compact/Phone expandable inspector panel above the bottom dock
                    if (!isWideLayout) {
                        val activeTab = state.activeInspectorTab
                        AnimatedVisibility(
                            visible = activeTab != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            if (activeTab != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 190.dp, max = 290.dp)
                                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    InspectorHeaderRow(tab = activeTab, onClose = viewModel::closeInspector)
                                    InspectorTabContent(
                                        tab = activeTab,
                                        state = state,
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

                    StudioBottomDockBar(
                        activeTab = state.activeInspectorTab,
                        onSelectTab = viewModel::selectInspectorTab
                    )
                }

                // Loading Overlay while parsing large .GLB / .OBJ / .STL files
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

            // Adaptive Tablet / Wide-Screen Docked Right N-Panel (like Blender Properties Editor!)
            if (isWideLayout && state.activeInspectorTab != null) {
                val activeTab = state.activeInspectorTab!!
                Column(
                    modifier = Modifier
                        .width(330.dp)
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
