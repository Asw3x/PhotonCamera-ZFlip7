package com.particlesdevs.photoncamera.ui.camera.foldable

import android.app.Presentation
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.LayoutInflater
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceManager
import androidx.window.area.WindowAreaCapability
import androidx.window.area.WindowAreaController
import androidx.window.area.WindowAreaInfo
import androidx.window.area.WindowAreaPresentationSessionCallback
import androidx.window.area.WindowAreaSession
import androidx.window.area.WindowAreaSessionCallback
import androidx.window.area.WindowAreaSessionPresenter
import androidx.window.core.ExperimentalWindowApi
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.particlesdevs.photoncamera.R
import com.particlesdevs.photoncamera.ui.camera.views.viewfinder.GLPreview
import com.particlesdevs.photoncamera.util.Log
import kotlinx.coroutines.launch

/**
 * Controls foldable cover-screen preview via [WindowAreaController] and [Presentation] fallback.
 */
@OptIn(ExperimentalWindowApi::class)
class CoverScreenPreviewManager(
    private val fragment: Fragment,
    private val glPreview: GLPreview,
    private val onActiveStateChanged: (Boolean) -> Unit
) {

    companion object {
        private const val TAG = "CoverScreenPreview"
        private const val PREF_COVER_MIRROR = "pref_cover_preview_mirror"
        private const val PREF_COVER_CENTER_CROP = "pref_cover_preview_center_crop"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = PreferenceManager.getDefaultSharedPreferences(fragment.requireContext().applicationContext)
    private val windowAreaController: WindowAreaController? = runCatching {
        WindowAreaController.getOrCreate()
    }.onFailure {
        Log.w(TAG, "WindowAreaController unavailable on this device", it)
    }.getOrNull()

    private var rearWindowAreaInfo: WindowAreaInfo? = null
    private var lastWindowAreaInfos: List<WindowAreaInfo> = emptyList()
    private var presentStatus = CoverScreenStateResolver.CapabilityState.UNSUPPORTED
    private var transferStatus = CoverScreenStateResolver.CapabilityState.UNSUPPORTED

    private var activePresentationSession: WindowAreaSessionPresenter? = null
    private var activeTransferSession: WindowAreaSession? = null
    private var activeFallbackPresentation: Presentation? = null

    private var coverSurfaceView: SurfaceView? = null
    private var coverFlashView: View? = null

    private var rearMirrorEnabled = prefs.getBoolean(PREF_COVER_MIRROR, true)
    private var centerCropEnabled = prefs.getBoolean(PREF_COVER_CENTER_CROP, true)

    init {
        glPreview.setSecondaryMirror(rearMirrorEnabled)
        glPreview.setSecondaryCenterCrop(centerCropEnabled)
        observeWindowAreas()
    }

    private fun observeWindowAreas() {
        val controller = windowAreaController ?: return
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                controller.windowAreaInfos.collect { infos ->
                    lastWindowAreaInfos = infos
                    val rear = infos.firstOrNull {
                        it.type == WindowAreaInfo.Type.TYPE_REAR_FACING
                    }
                    rearWindowAreaInfo = rear
                    presentStatus = mapCapabilityStatus(
                        rear?.getCapability(WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA)?.status
                    )
                    transferStatus = mapCapabilityStatus(
                        rear?.getCapability(WindowAreaCapability.Operation.OPERATION_TRANSFER_ACTIVITY_TO_AREA)?.status
                    )
                    Log.d(
                        TAG,
                        "WindowAreas updated: count=${infos.size}, present=$presentStatus, transfer=$transferStatus"
                    )
                    notifyActiveState()
                }
            }
        }
    }

    fun isActive(): Boolean {
        return activePresentationSession != null ||
            activeTransferSession != null ||
            activeFallbackPresentation != null ||
            presentStatus == CoverScreenStateResolver.CapabilityState.ACTIVE ||
            transferStatus == CoverScreenStateResolver.CapabilityState.ACTIVE
    }

    fun toggleCoverPreview() {
        val fallbackDisplay = findFallbackPresentationDisplay()
        val action = CoverScreenStateResolver.resolveToggleAction(
            hasActiveSession = isActive(),
            presentStatus = presentStatus,
            transferStatus = transferStatus,
            hasFallbackPresentationDisplay = fallbackDisplay != null
        )
        when (action) {
            CoverScreenStateResolver.CoverAction.CLOSE_ACTIVE -> stopActiveSession()
            CoverScreenStateResolver.CoverAction.DUAL_PREVIEW -> startDualPreview()
            CoverScreenStateResolver.CoverAction.REAR_TRANSFER -> startRearTransfer()
            CoverScreenStateResolver.CoverAction.PRESENTATION_FALLBACK -> {
                if (fallbackDisplay != null) startFallbackPresentation(fallbackDisplay)
            }
            CoverScreenStateResolver.CoverAction.UNAVAILABLE -> {
                showShortToast(R.string.cover_preview_unavailable_toast)
                showOptionsAndDiagnosticsDialog()
            }
        }
    }

    fun showOptionsAndDiagnosticsDialog() {
        if (!fragment.isAdded) return
        val context = fragment.requireContext()
        val items = mutableListOf<Pair<String, () -> Unit>>()

        if (isActive()) {
            items += context.getString(R.string.cover_preview_action_stop) to { stopActiveSession() }
        } else {
            if (presentStatus == CoverScreenStateResolver.CapabilityState.AVAILABLE) {
                items += context.getString(R.string.cover_preview_action_dual) to { startDualPreview() }
            }
            if (transferStatus == CoverScreenStateResolver.CapabilityState.AVAILABLE) {
                items += context.getString(R.string.cover_preview_action_transfer) to { startRearTransfer() }
            }
            val fallback = findFallbackPresentationDisplay()
            if (fallback != null) {
                items += context.getString(R.string.cover_preview_action_fallback, fallback.name) to {
                    startFallbackPresentation(fallback)
                }
            }
        }

        val mirrorLabel = context.getString(
            if (rearMirrorEnabled) R.string.cover_preview_mirror_on else R.string.cover_preview_mirror_off
        )
        items += mirrorLabel to {
            rearMirrorEnabled = !rearMirrorEnabled
            prefs.edit().putBoolean(PREF_COVER_MIRROR, rearMirrorEnabled).apply()
            glPreview.setSecondaryMirror(rearMirrorEnabled)
        }

        val scaleLabel = context.getString(
            if (centerCropEnabled) R.string.cover_preview_scale_fill else R.string.cover_preview_scale_fit
        )
        items += scaleLabel to {
            centerCropEnabled = !centerCropEnabled
            prefs.edit().putBoolean(PREF_COVER_CENTER_CROP, centerCropEnabled).apply()
            glPreview.setSecondaryCenterCrop(centerCropEnabled)
        }

        items += context.getString(R.string.cover_preview_action_diagnostics) to {
            showDiagnosticsReportDialog()
        }

        val statusSummary = context.getString(
            R.string.cover_preview_status_summary,
            presentStatus.name,
            transferStatus.name,
            findFallbackPresentationDisplay()?.name ?: context.getString(R.string.cover_preview_none)
        )

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.cover_preview_dialog_title)
            .setItems(
                arrayOf(statusSummary) + items.map { it.first }.toTypedArray()
            ) { dialog, which ->
                dialog.dismiss()
                if (which > 0) {
                    items[which - 1].second.invoke()
                }
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun showDiagnosticsReportDialog() {
        if (!fragment.isAdded) return
        val context = fragment.requireContext()
        val report = buildDiagnosticsReport(context)
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.cover_preview_diagnostics_title)
            .setMessage(report)
            .setPositiveButton(R.string.cover_preview_copy_diagnostics) { _, _ ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("PhotonCamera Foldable Diagnostics", report))
                showShortToast(R.string.cover_preview_diagnostics_copied)
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    fun triggerCaptureFlash() {
        mainHandler.post {
            val flash = coverFlashView ?: return@post
            flash.animate().cancel()
            flash.visibility = View.VISIBLE
            flash.alpha = 0.85f
            flash.animate()
                .alpha(0f)
                .setDuration(180L)
                .withEndAction {
                    flash.visibility = View.GONE
                }
                .start()
        }
    }

    fun onPause() {
        // Tear down secondary presentation windows when backgrounded/paused, while
        // preserving an active Rear Display activity transfer across its pause/resume transition.
        stopPresentationSessions()
    }

    fun release() {
        stopActiveSession()
    }

    private fun startDualPreview() {
        val controller = windowAreaController ?: return
        val info = rearWindowAreaInfo ?: return
        val activity = fragment.activity ?: return

        try {
            controller.presentContentOnWindowArea(
                info.token,
                activity,
                ContextCompat.getMainExecutor(activity),
                object : WindowAreaPresentationSessionCallback {
                    override fun onSessionStarted(session: WindowAreaSessionPresenter) {
                        Log.d(TAG, "Dual preview session started")
                        activePresentationSession = session
                        val root = bindCoverPreviewLayout(session.context)
                        session.setContentView(root)
                        notifyActiveState()
                    }

                    override fun onSessionEnded(t: Throwable?) {
                        Log.d(TAG, "Dual preview session ended: ${t?.message}")
                        if (t != null) {
                            Log.w(TAG, "Dual preview ended with error", t)
                            showErrorToast(t, R.string.cover_preview_error_ended)
                        }
                        cleanupCoverSurface()
                        activePresentationSession = null
                        notifyActiveState()
                    }

                    override fun onContainerVisibilityChanged(isVisible: Boolean) {
                        Log.d(TAG, "Dual preview container visibility=$isVisible")
                        if (!isVisible) {
                            glPreview.clearSecondaryPreviewSurfaceSync()
                        } else {
                            rebindCurrentCoverSurfaceIfValid()
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start dual preview", e)
            cleanupCoverSurface()
            showErrorToast(e, R.string.cover_preview_error_start_dual)
        }
    }

    private fun startRearTransfer() {
        val controller = windowAreaController ?: return
        val info = rearWindowAreaInfo ?: return
        val activity = fragment.activity ?: return

        try {
            controller.transferActivityToWindowArea(
                info.token,
                activity,
                ContextCompat.getMainExecutor(activity),
                object : WindowAreaSessionCallback {
                    override fun onSessionStarted(session: WindowAreaSession) {
                        Log.d(TAG, "Rear transfer session started")
                        activeTransferSession = session
                        notifyActiveState()
                    }

                    override fun onSessionEnded(t: Throwable?) {
                        Log.d(TAG, "Rear transfer session ended: ${t?.message}")
                        if (t != null) {
                            Log.w(TAG, "Rear transfer ended with error", t)
                        }
                        activeTransferSession = null
                        notifyActiveState()
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start rear display transfer", e)
            showErrorToast(e, R.string.cover_preview_error_start_transfer)
        }
    }

    private fun startFallbackPresentation(display: Display) {
        val activity = fragment.activity ?: return
        try {
            val presentation = object : Presentation(activity, display) {
                override fun onCreate(savedInstanceState: android.os.Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContentView(bindCoverPreviewLayout(context))
                }

                override fun onStop() {
                    cleanupCoverSurface()
                    if (activeFallbackPresentation === this) {
                        activeFallbackPresentation = null
                        notifyActiveState()
                    }
                    super.onStop()
                }
            }
            presentation.setOnDismissListener {
                cleanupCoverSurface()
                if (activeFallbackPresentation === presentation) {
                    activeFallbackPresentation = null
                    notifyActiveState()
                }
            }
            presentation.show()
            activeFallbackPresentation = presentation
            notifyActiveState()
        } catch (e: Exception) {
            Log.e(TAG, "Fallback presentation failed on display ${display.displayId}", e)
            cleanupCoverSurface()
            activeFallbackPresentation = null
            notifyActiveState()
            showErrorToast(e, R.string.cover_preview_error_presentation)
        }
    }

    private fun stopPresentationSessions() {
        cleanupCoverSurface()

        activePresentationSession?.let { session ->
            activePresentationSession = null
            runCatching { session.close() }.onFailure { Log.w(TAG, "Failed closing presenter", it) }
        }
        activeFallbackPresentation?.let { presentation ->
            activeFallbackPresentation = null
            runCatching { presentation.dismiss() }.onFailure { Log.w(TAG, "Failed dismissing presentation", it) }
        }
        notifyActiveState()
    }

    private fun stopActiveSession() {
        stopPresentationSessions()
        activeTransferSession?.let { session ->
            activeTransferSession = null
            runCatching { session.close() }.onFailure { Log.w(TAG, "Failed closing transfer", it) }
        }
        notifyActiveState()
    }

    private fun bindCoverPreviewLayout(displayContext: Context): View {
        val root = LayoutInflater.from(displayContext)
            .inflate(R.layout.layout_cover_screen_preview, null, false)
        val surfaceView = root.findViewById<SurfaceView>(R.id.cover_preview_surface)
        coverFlashView = root.findViewById(R.id.cover_capture_flash)
        coverSurfaceView = surfaceView

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                val w = frame.width()
                val h = frame.height()
                if (w > 0 && h > 0 && holder.surface.isValid) {
                    glPreview.setSecondaryPreviewSurface(holder.surface, w, h)
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                if (width > 0 && height > 0 && holder.surface.isValid) {
                    glPreview.setSecondaryPreviewSurface(holder.surface, width, height)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                glPreview.clearSecondaryPreviewSurfaceSync()
            }
        })
        return root
    }

    private fun rebindCurrentCoverSurfaceIfValid() {
        val holder = coverSurfaceView?.holder ?: return
        val frame = holder.surfaceFrame
        if (holder.surface != null && holder.surface.isValid && frame.width() > 0 && frame.height() > 0) {
            glPreview.setSecondaryPreviewSurface(holder.surface, frame.width(), frame.height())
        }
    }

    private fun cleanupCoverSurface() {
        glPreview.clearSecondaryPreviewSurfaceSync()
        coverSurfaceView = null
        coverFlashView = null
    }

    private fun notifyActiveState() {
        mainHandler.post {
            onActiveStateChanged(isActive())
        }
    }

    private fun findFallbackPresentationDisplay(): Display? {
        val context = fragment.context ?: return null
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return null
        return dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY && it.isValid }
    }

    private fun mapCapabilityStatus(
        status: WindowAreaCapability.Status?
    ): CoverScreenStateResolver.CapabilityState {
        return when (status) {
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE ->
                CoverScreenStateResolver.CapabilityState.AVAILABLE
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_ACTIVE ->
                CoverScreenStateResolver.CapabilityState.ACTIVE
            WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE ->
                CoverScreenStateResolver.CapabilityState.UNAVAILABLE
            else -> CoverScreenStateResolver.CapabilityState.UNSUPPORTED
        }
    }

    private fun buildDiagnosticsReport(context: Context): String {
        val sb = StringBuilder()
        sb.append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n")
        sb.append("Hardware: ${Build.HARDWARE}, SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})\n")
        sb.append("One UI / Build: ${Build.DISPLAY}\n\n")

        sb.append("Jetpack WindowAreaController:\n")
        if (windowAreaController == null) {
            sb.append("  controller = null\n")
        } else if (lastWindowAreaInfos.isEmpty()) {
            sb.append("  windowAreaInfos = empty\n")
        } else {
            lastWindowAreaInfos.forEachIndexed { index, info ->
                val pres = info.getCapability(WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA).status
                val xfer = info.getCapability(WindowAreaCapability.Operation.OPERATION_TRANSFER_ACTIVITY_TO_AREA).status
                val bounds = info.metrics.bounds
                sb.append("  [$index] type=${info.type}, bounds=${bounds.width()}x${bounds.height()}, ")
                sb.append("PRESENT=$pres, TRANSFER=$xfer\n")
            }
        }

        sb.append("\nDisplayManager:\n")
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val displays = dm?.displays.orEmpty()
        if (displays.isEmpty()) {
            sb.append("  no displays\n")
        } else {
            for (d in displays) {
                val mode = d.mode
                sb.append("  id=${d.displayId} name='${d.name}' ${mode.physicalWidth}x${mode.physicalHeight} ")
                sb.append("state=${d.state} flags=0x${Integer.toHexString(d.flags)}\n")
            }
        }

        sb.append("\nCameraManager:\n")
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        runCatching {
            val ids = cm?.cameraIdList.orEmpty()
            for (id in ids) {
                val chars = cm?.getCameraCharacteristics(id) ?: continue
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val hw = chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
                val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
                val hasRaw = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
                sb.append("  id=$id facing=$facing hwLevel=$hw raw=$hasRaw\n")
            }
        }.onFailure {
            sb.append("  camera query error: ${it.message}\n")
        }
        return sb.toString()
    }

    private fun showShortToast(resId: Int) {
        fragment.context?.let { ctx ->
            mainHandler.post { Toast.makeText(ctx, resId, Toast.LENGTH_SHORT).show() }
        }
    }

    private fun showErrorToast(throwable: Throwable, fallbackResId: Int) {
        fragment.context?.let { ctx ->
            val message = throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: ctx.getString(fallbackResId)
            mainHandler.post { Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show() }
        }
    }
}
