package com.yondaramadani.myscanner.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yondaramadani.myscanner.R
import com.yondaramadani.myscanner.data.ScanDocument
import com.yondaramadani.myscanner.data.ScanRepository
import com.yondaramadani.myscanner.export.ShareHelper
import com.yondaramadani.myscanner.ui.camera.CameraScreen
import com.yondaramadani.myscanner.ui.crop.CropScreen
import com.yondaramadani.myscanner.ui.document.DocumentScreen
import com.yondaramadani.myscanner.ui.enhance.EnhanceScreen
import com.yondaramadani.myscanner.ui.library.LibraryScreen
import com.yondaramadani.myscanner.ui.session.ScanSessionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object Routes {
    const val Library = "library"
    const val Camera = "camera"
    const val Crop = "crop"
    const val Enhance = "enhance"
    const val Document = "document/{id}"
    fun document(id: String) = "document/$id"
}

@Composable
fun ScannerNav(session: ScanSessionViewModel = viewModel()) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val repository = remember { ScanRepository(context) }
    val sessionState by session.state.collectAsStateWithLifecycle()
    var libraryTick by remember { mutableIntStateOf(0) }
    var documents by remember { mutableStateOf(emptyList<ScanDocument>()) }
    val scope = rememberCoroutineScope()

    fun refreshLibrary() {
        libraryTick++
    }

    LaunchedEffect(libraryTick) {
        documents = withContext(Dispatchers.IO) { repository.listDocuments() }
    }

    LaunchedEffect(sessionState.error) {
        val message = sessionState.error ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun openSavedDocument(id: String) {
        refreshLibrary()
        navController.navigate(Routes.document(id)) {
            popUpTo(Routes.Library) { inclusive = false }
        }
    }

    NavHost(navController = navController, startDestination = Routes.Library) {
        composable(Routes.Library) {
            LaunchedEffect(Unit) { refreshLibrary() }
            LibraryScreen(
                documents = documents,
                repository = repository,
                onScan = {
                    session.beginNewScan()
                    navController.navigate(Routes.Camera)
                },
                onOpen = { id -> navController.navigate(Routes.document(id)) },
            )
        }
        composable(Routes.Camera) {
            CameraScreen(
                busy = sessionState.busy,
                onCaptured = { path ->
                    session.onPhotoCaptured(path)
                    navController.navigate(Routes.Crop)
                },
                onClose = {
                    scope.launch {
                        if (session.state.value.pageFiles.isNotEmpty()) {
                            val id = session.finishSession(null)
                            if (id != null) openSavedDocument(id) else navController.popBackStack()
                        } else {
                            session.discardSession()
                            navController.popBackStack()
                        }
                    }
                },
            )
        }
        composable(Routes.Crop) {
            val bitmap = sessionState.rawBitmap
            val quad = sessionState.quad
            if (bitmap == null || quad == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                CropScreen(
                    bitmap = bitmap,
                    quad = quad,
                    busy = sessionState.busy,
                    onQuadChange = session::updateQuad,
                    onRetake = { navController.popBackStack() },
                    onContinue = {
                        session.confirmCrop()
                        navController.navigate(Routes.Enhance)
                    },
                )
            }
        }
        composable(Routes.Enhance) {
            EnhanceScreen(
                preview = sessionState.previewBitmap,
                mode = sessionState.mode,
                pageCount = sessionState.pageFiles.size,
                busy = sessionState.busy || sessionState.previewBitmap == null,
                onMode = session::setMode,
                onBack = { navController.popBackStack() },
                onAddPage = {
                    scope.launch {
                        if (session.acceptCurrentPage()) {
                            navController.navigate(Routes.Camera) {
                                popUpTo(Routes.Camera) { inclusive = true }
                            }
                        }
                    }
                },
                onSave = {
                    scope.launch {
                        if (session.acceptCurrentPage()) {
                            val id = session.finishSession(null)
                            if (id != null) {
                                openSavedDocument(id)
                            } else {
                                Toast.makeText(context, context.getString(R.string.save_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
            )
        }
        composable(
            route = Routes.Document,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            var document by remember(id, libraryTick) { mutableStateOf(repository.getDocument(id)) }
            var sharing by remember { mutableStateOf(false) }
            LaunchedEffect(id, libraryTick) {
                document = withContext(Dispatchers.IO) { repository.getDocument(id) }
            }
            val current = document
            if (current == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                DocumentScreen(
                    document = current,
                    repository = repository,
                    sharing = sharing,
                    onBack = {
                        refreshLibrary()
                        navController.popBackStack()
                    },
                    onRename = { title ->
                        document = repository.rename(id, title)
                        refreshLibrary()
                    },
                    onAddPage = {
                        session.beginAppend(id)
                        navController.navigate(Routes.Camera)
                    },
                    onSharePdf = {
                        sharing = true
                        scope.launch {
                            try {
                                val intent = withContext(Dispatchers.IO) {
                                    ShareHelper.preparePdf(context, repository, current)
                                }
                                ShareHelper.openShareSheet(
                                    context,
                                    intent,
                                    context.getString(R.string.share_pdf_chooser),
                                )
                            } catch (_: Exception) {
                                Toast.makeText(context, context.getString(R.string.share_failed), Toast.LENGTH_SHORT).show()
                            } finally {
                                sharing = false
                            }
                        }
                    },
                    onShareImage = {
                        sharing = true
                        scope.launch {
                            try {
                                val intent = withContext(Dispatchers.IO) {
                                    ShareHelper.prepareImages(context, repository, current)
                                }
                                ShareHelper.openShareSheet(
                                    context,
                                    intent,
                                    context.getString(R.string.share_image_chooser),
                                )
                            } catch (_: Exception) {
                                Toast.makeText(context, context.getString(R.string.share_failed), Toast.LENGTH_SHORT).show()
                            } finally {
                                sharing = false
                            }
                        }
                    },
                    onDeleteDocument = {
                        repository.deleteDocument(id)
                        refreshLibrary()
                        navController.popBackStack()
                    },
                    onDeletePage = { index ->
                        document = repository.deletePage(id, index)
                        refreshLibrary()
                        if (document == null) navController.popBackStack()
                    },
                    onMovePage = { from, to ->
                        document = repository.movePage(id, from, to)
                    },
                )
            }
        }
    }
}
