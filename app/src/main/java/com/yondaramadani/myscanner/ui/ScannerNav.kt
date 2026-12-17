package com.yondaramadani.myscanner.ui

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.yondaramadani.myscanner.data.ReceiptMeta
import com.yondaramadani.myscanner.data.ScanDocument
import com.yondaramadani.myscanner.data.ScanRepository
import com.yondaramadani.myscanner.export.ShareHelper
import com.yondaramadani.myscanner.ocr.ReceiptExtractor
import com.yondaramadani.myscanner.ocr.ScanOcr
import com.yondaramadani.myscanner.premium.CouponKeys
import com.yondaramadani.myscanner.premium.CouponVerifier
import com.yondaramadani.myscanner.premium.PremiumStore
import com.yondaramadani.myscanner.scan.BitmapIO
import com.yondaramadani.myscanner.ui.camera.CameraScreen
import com.yondaramadani.myscanner.ui.crop.CropScreen
import com.yondaramadani.myscanner.ui.document.DocumentScreen
import com.yondaramadani.myscanner.ui.enhance.EnhanceScreen
import com.yondaramadani.myscanner.ui.library.LibraryScreen
import com.yondaramadani.myscanner.ui.markup.MarkupScreen
import com.yondaramadani.myscanner.ui.ocr.TextScreen
import com.yondaramadani.myscanner.ui.premium.PremiumScreen
import com.yondaramadani.myscanner.ui.review.ReviewScreen
import com.yondaramadani.myscanner.ui.session.AfterCapture
import com.yondaramadani.myscanner.ui.session.ScanSessionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object Routes {
    const val Library = "library"
    const val Camera = "camera"
    const val Crop = "crop"
    const val Enhance = "enhance"
    const val Review = "review"
    const val Document = "document/{id}"
    const val Premium = "premium"
    const val Text = "text/{id}"
    const val Markup = "markup/{id}/{page}/{signature}"
    fun document(id: String) = "document/$id"
    fun text(id: String) = "text/$id"
    fun markup(id: String, page: Int, signature: Boolean) = "markup/$id/$page/${if (signature) 1 else 0}"
}

@Composable
fun ScannerNav(session: ScanSessionViewModel = viewModel()) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val repository = remember { ScanRepository(context) }
    val premiumStore = remember { PremiumStore(context) }
    val couponPublicKey = remember { CouponKeys.loadBundledPublicKey(context) }
    var isPremium by remember { mutableStateOf(premiumStore.isPremium()) }
    var couponError by remember { mutableStateOf<String?>(null) }
    var couponSuccess by remember { mutableStateOf<String?>(null) }
    val sessionState by session.state.collectAsStateWithLifecycle()
    var libraryTick by remember { mutableIntStateOf(0) }
    var documents by remember { mutableStateOf(emptyList<ScanDocument>()) }
    val scope = rememberCoroutineScope()
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            session.onPhotoImported(uri)
        }
    }

    fun refreshLibrary() {
        libraryTick++
    }

    fun launchImport() {
        importLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    LaunchedEffect(libraryTick) {
        documents = withContext(Dispatchers.IO) { repository.listDocuments() }
    }

    LaunchedEffect(sessionState.error) {
        val message = sessionState.error ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(sessionState.afterCapture) {
        when (sessionState.afterCapture) {
            AfterCapture.CROP -> {
                session.consumeAfterCapture()
                navController.navigate(Routes.Crop)
            }
            AfterCapture.REVIEW -> {
                session.consumeAfterCapture()
                navController.navigate(Routes.Review) {
                    popUpTo(Routes.Library) { inclusive = false }
                }
            }
            AfterCapture.NONE -> Unit
        }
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
                isPremium = isPremium,
                onScan = {
                    session.beginNewScan()
                    navController.navigate(Routes.Camera)
                },
                onImport = {
                    session.beginNewScan()
                    launchImport()
                },
                onOpen = { id -> navController.navigate(Routes.document(id)) },
                onOpenPremium = {
                    couponError = null
                    couponSuccess = null
                    navController.navigate(Routes.Premium)
                },
            )
        }
        composable(Routes.Premium) {
            PremiumScreen(
                isPremium = isPremium,
                errorMessage = couponError,
                successMessage = couponSuccess,
                onBack = { navController.popBackStack() },
                onSubmit = { coupon ->
                    if (CouponVerifier.isValid(coupon, couponPublicKey)) {
                        premiumStore.unlock()
                        isPremium = true
                        couponError = null
                        couponSuccess = context.getString(R.string.coupon_success)
                    } else {
                        couponError = context.getString(R.string.coupon_invalid)
                        couponSuccess = null
                    }
                },
            )
        }
        composable(Routes.Camera) {
            CameraScreen(
                busy = sessionState.busy,
                captureMode = sessionState.captureMode,
                onCaptureMode = session::setCaptureMode,
                onCaptured = { path -> session.onPhotoCaptured(path) },
                onImported = { uri -> session.onPhotoImported(uri) },
                onClose = {
                    if (session.state.value.pageFiles.isNotEmpty()) {
                        navController.navigate(Routes.Review)
                    } else {
                        session.discardSession()
                        navController.popBackStack()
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
                    onRetake = {
                        session.discardCurrentCapture()
                        navController.popBackStack()
                    },
                    onRotate = session::rotateCapture,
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
                cleanup = sessionState.cleanup,
                dewarp = sessionState.dewarp,
                applyToAll = sessionState.applyToAll,
                busy = sessionState.busy || sessionState.previewBitmap == null,
                onMode = session::setMode,
                onCleanup = session::setCleanup,
                onDewarp = session::setDewarp,
                onApplyToAll = session::setApplyToAll,
                onBack = { navController.popBackStack() },
                onRotate = session::rotateResult,
                onRetake = {
                    session.discardCurrentCapture()
                    navController.navigate(Routes.Camera) {
                        popUpTo(Routes.Camera) { inclusive = true }
                    }
                },
                onAddPage = {
                    scope.launch {
                        if (session.acceptCurrentPage()) {
                            navController.navigate(Routes.Camera) {
                                popUpTo(Routes.Camera) { inclusive = true }
                            }
                        }
                    }
                },
                onReview = {
                    scope.launch {
                        if (session.acceptCurrentPage()) {
                            navController.navigate(Routes.Review) {
                                popUpTo(Routes.Library) { inclusive = false }
                            }
                        }
                    }
                },
            )
        }
        composable(Routes.Review) {
            ReviewScreen(
                pageFiles = sessionState.pageFiles,
                title = sessionState.title,
                tags = sessionState.tags,
                showTitleField = sessionState.appendToDocumentId == null,
                busy = sessionState.busy,
                onTitleChange = session::updateTitle,
                onTagsChange = session::updateTags,
                onBack = {
                    navController.navigate(Routes.Camera) {
                        popUpTo(Routes.Camera) { inclusive = true }
                    }
                },
                onAddPage = {
                    navController.navigate(Routes.Camera) {
                        popUpTo(Routes.Camera) { inclusive = true }
                    }
                },
                onDeletePage = session::deleteSessionPage,
                onMovePage = session::moveSessionPage,
                onSave = {
                    scope.launch {
                        val id = session.finishSession()
                        if (id != null) {
                            openSavedDocument(id)
                        } else {
                            Toast.makeText(context, context.getString(R.string.save_failed), Toast.LENGTH_SHORT).show()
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
                    otherDocuments = documents.filter { it.id != id },
                    sharing = sharing,
                    onBack = {
                        refreshLibrary()
                        navController.popBackStack()
                    },
                    onRename = { title ->
                        document = repository.rename(id, title)
                        refreshLibrary()
                    },
                    onTags = { tags ->
                        document = repository.setTags(id, tags)
                        refreshLibrary()
                    },
                    onAddPage = {
                        session.beginAppend(id)
                        navController.navigate(Routes.Camera)
                    },
                    onSharePdf = { options ->
                        sharing = true
                        scope.launch {
                            try {
                                val intent = withContext(Dispatchers.IO) {
                                    ShareHelper.preparePdf(context, repository, current, options)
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
                    onShareImage = { pageIndex, compress ->
                        sharing = true
                        scope.launch {
                            try {
                                val intent = withContext(Dispatchers.IO) {
                                    ShareHelper.prepareImage(context, repository, current, pageIndex, compress)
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
                    onRotateAll = {
                        sharing = true
                        scope.launch {
                            document = withContext(Dispatchers.IO) { repository.rotateAll(id) }
                            sharing = false
                            refreshLibrary()
                        }
                    },
                    onApplyModeAll = { mode ->
                        sharing = true
                        scope.launch {
                            document = withContext(Dispatchers.IO) { repository.applyModeToAll(id, mode) }
                            sharing = false
                            refreshLibrary()
                        }
                    },
                    onMerge = { otherId ->
                        sharing = true
                        scope.launch {
                            document = withContext(Dispatchers.IO) { repository.merge(id, otherId) }
                            sharing = false
                            refreshLibrary()
                        }
                    },
                    onOpenText = { navController.navigate(Routes.text(id)) },
                    onMarkup = { page -> navController.navigate(Routes.markup(id, page, false)) },
                    onSignature = { page -> navController.navigate(Routes.markup(id, page, true)) },
                )
            }
        }
        composable(
            route = Routes.Text,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            var document by remember(id, libraryTick) { mutableStateOf(repository.getDocument(id)) }
            var running by remember { mutableStateOf(false) }
            LaunchedEffect(id, libraryTick) {
                document = withContext(Dispatchers.IO) { repository.getDocument(id) }
            }
            val current = document
            if (current == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                TextScreen(
                    text = current.ocrText,
                    receipt = current.receipt,
                    busy = running,
                    onBack = { navController.popBackStack() },
                    onRecognize = {
                        running = true
                        scope.launch {
                            try {
                                val updated = withContext(Dispatchers.IO) {
                                    val texts = current.pageFiles.indices.map { index ->
                                        val bitmap = BitmapIO.decode(repository.pageFile(current, index).absolutePath, 1600)
                                        val text = ScanOcr.recognize(bitmap)
                                        bitmap.recycle()
                                        text
                                    }
                                    val fields = ReceiptExtractor.extract(texts.joinToString("\n"))
                                    repository.saveOcr(
                                        id,
                                        texts,
                                        ReceiptMeta(fields.merchant, fields.date, fields.total),
                                    )
                                }
                                document = updated
                                refreshLibrary()
                            } catch (_: Exception) {
                                Toast.makeText(context, context.getString(R.string.ocr_failed), Toast.LENGTH_SHORT).show()
                            } finally {
                                running = false
                            }
                        }
                    },
                )
            }
        }
        composable(
            route = Routes.Markup,
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("page") { type = NavType.IntType },
                navArgument("signature") { type = NavType.IntType },
            ),
        ) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val page = entry.arguments?.getInt("page") ?: 0
            val signature = (entry.arguments?.getInt("signature") ?: 0) == 1
            val document = remember(id, libraryTick) { repository.getDocument(id) }
            val path = document?.let { repository.pageFile(it, page.coerceIn(0, it.pageCount - 1)).absolutePath }
            val bitmap = remember(path, document?.updatedAt) { path?.let { BitmapFactory.decodeFile(it) } }
            if (document == null || bitmap == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                MarkupScreen(
                    bitmap = bitmap,
                    signatureMode = signature,
                    onBack = { navController.popBackStack() },
                    onSave = { marked ->
                        scope.launch {
                            withContext(Dispatchers.IO) { repository.replacePage(id, page, marked) }
                            refreshLibrary()
                            navController.popBackStack()
                        }
                    },
                )
            }
        }
    }
}
