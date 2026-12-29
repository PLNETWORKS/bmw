package com.example.whatsapp

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.alarm.CriticalAlarmService
import com.example.data.local.AlertaCierresDatabase
import com.example.data.model.WhatsAppDispatchStatus
import com.example.data.model.WhatsAppPackagePreference
import com.example.data.remote.WhatsAppDirectHelper
import com.example.ui.alert.CriticalAlertActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.ArrayDeque

data class AutoSendJob(
    val auditId: Long,
    val contactName: String,
    val phone: String,
    val message: String,
    val targetPackage: String?,
    val returnDelayMs: Long,
    val returnToCriticalAlert: Boolean,
    val isEscalation: Boolean = false
)

/**
 * Coordinates queued native WhatsApp auto-send jobs via AccessibilityService so multiple
 * recipients (or an initial alert + supervisor escalation) never collide and always return
 * safely to CriticalAlertActivity. Includes active polling alongside event hooks so the
 * Send button is clicked even if WhatsApp finishes rendering without emitting extra events.
 */
object WhatsAppAutoSendOrchestrator {
    private const val TAG = "WhatsAppAutoSendOrch"
    private val lock = Any()
    private val queue = ArrayDeque<AutoSendJob>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var currentJob: AutoSendJob? = null
        private set

    @Volatile
    private var clickPerformedForCurrentJob: Boolean = false

    private var timeoutRunnable: Runnable? = null
    private var pollRunnable: Runnable? = null

    fun enqueueJobs(context: Context, jobs: List<AutoSendJob>) {
        if (jobs.isEmpty()) return
        synchronized(lock) {
            jobs.forEach { queue.addLast(it) }
            if (currentJob == null) {
                launchNextLocked(context.applicationContext)
            }
        }
    }

    fun onSendButtonClicked(service: AccessibilityService) {
        val job = synchronized(lock) {
            val active = currentJob ?: return
            if (clickPerformedForCurrentJob) return
            clickPerformedForCurrentJob = true
            timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            pollRunnable?.let { mainHandler.removeCallbacks(it) }
            timeoutRunnable = null
            pollRunnable = null
            active
        }

        Log.i(TAG, "Clicked WhatsApp send button for ${job.contactName} (${job.phone})")

        mainHandler.postDelayed({
            val backSucceeded = runCatching {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }.getOrDefault(false)

            val status = if (backSucceeded) {
                WhatsAppDispatchStatus.SENT_AUTO
            } else {
                WhatsAppDispatchStatus.MANUAL_RETURN
            }
            val detail = if (backSucceeded) {
                "Enviado automáticamente vía Accesibilidad (${job.targetPackage ?: "WhatsApp"})"
            } else {
                "Enviado; retorno automático a Premiación La Primera requiere atención manual"
            }

            persistJobResult(service.applicationContext, job, status, detail)
            finishCurrentAndAdvance(service.applicationContext, job)
        }, job.returnDelayMs.coerceIn(400L, 5000L))
    }

    private fun launchNextLocked(appContext: Context) {
        val next = if (queue.isEmpty()) null else queue.removeFirst()
        currentJob = next
        clickPerformedForCurrentJob = false
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
        pollRunnable = null

        if (next == null) {
            return
        }

        val digits = WhatsAppDirectHelper.sanitizePhoneDigits(next.phone)
        val encoded = URLEncoder.encode(next.message, "UTF-8")
        val apiUri = Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encoded")
        val nativeUri = Uri.parse("whatsapp://send?phone=$digits&text=$encoded")

        val launched = launchWhatsAppIntent(appContext, apiUri, nativeUri, next.targetPackage)

        if (!launched) {
            persistJobResult(
                appContext,
                next,
                WhatsAppDispatchStatus.NODE_ERROR,
                "No se pudo abrir WhatsApp en este dispositivo"
            )
            finishCurrentAndAdvance(appContext, next)
            return
        }

        // Active polling fallback every 350ms so even if WhatsApp stops emitting window events
        // after opening the chat screen, we still locate and tap the Send button promptly.
        val poller = object : Runnable {
            override fun run() {
                val active = synchronized(lock) {
                    if (currentJob == next && !clickPerformedForCurrentJob) next else null
                } ?: return

                WhatsAppAutoSendService.activeInstance?.tryClickSendInActiveWindows(active)

                val stillPending = synchronized(lock) {
                    currentJob == next && !clickPerformedForCurrentJob
                }
                if (stillPending) {
                    mainHandler.postDelayed(this, 350L)
                }
            }
        }
        pollRunnable = poller
        mainHandler.postDelayed(poller, 500L)

        // Safety watchdog: if WhatsApp send button isn't detected within 12s (e.g. PIN lock),
        // log ERROR_NODO and bring CriticalAlertActivity back to foreground safely.
        val watchdog = Runnable {
            val timedOut = synchronized(lock) {
                currentJob == next && !clickPerformedForCurrentJob
            }
            if (timedOut) {
                Log.w(TAG, "Timeout locating WhatsApp send button for ${next.phone}")
                persistJobResult(
                    appContext,
                    next,
                    WhatsAppDispatchStatus.NODE_ERROR,
                    "No se detectó el botón Enviar en 12s (verifica desbloqueo de pantalla y que WhatsApp abra directo el chat)"
                )
                finishCurrentAndAdvance(appContext, next)
            }
        }
        timeoutRunnable = watchdog
        mainHandler.postDelayed(watchdog, 12_000L)
    }

    private fun launchWhatsAppIntent(
        appContext: Context,
        apiUri: Uri,
        nativeUri: Uri,
        targetPackage: String?
    ): Boolean {
        // 1. Try native whatsapp:// scheme targeted at resolved WhatsApp package (avoids Chrome interstitial)
        if (!targetPackage.isNullOrBlank()) {
            val nativeTargeted = Intent(Intent.ACTION_VIEW, nativeUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                setPackage(targetPackage)
            }
            if (runCatching { appContext.startActivity(nativeTargeted); true }.getOrDefault(false)) {
                return true
            }

            val apiTargeted = Intent(Intent.ACTION_VIEW, apiUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                setPackage(targetPackage)
            }
            if (runCatching { appContext.startActivity(apiTargeted); true }.getOrDefault(false)) {
                return true
            }
        }

        // 2. Try untargeted native whatsapp:// scheme (lets Android route directly to WhatsApp / Business)
        val nativeAny = Intent(Intent.ACTION_VIEW, nativeUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (runCatching { appContext.startActivity(nativeAny); true }.getOrDefault(false)) {
            return true
        }

        // 3. Final fallback: https://api.whatsapp.com/send
        val apiAny = Intent(Intent.ACTION_VIEW, apiUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return runCatching { appContext.startActivity(apiAny); true }.getOrDefault(false)
    }

    private fun finishCurrentAndAdvance(appContext: Context, finishedJob: AutoSendJob) {
        val hasMore: Boolean
        synchronized(lock) {
            if (currentJob == finishedJob) {
                currentJob = null
                clickPerformedForCurrentJob = false
                timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
                pollRunnable?.let { mainHandler.removeCallbacks(it) }
                timeoutRunnable = null
                pollRunnable = null
            }
            hasMore = queue.isNotEmpty()
            if (hasMore) {
                mainHandler.postDelayed({
                    synchronized(lock) {
                        if (currentJob == null) {
                            launchNextLocked(appContext)
                        }
                    }
                }, 450L)
            }
        }

        if (!hasMore && finishedJob.returnToCriticalAlert && CriticalAlarmService.activeAlert.value != null) {
            bringCriticalAlertToFront(appContext)
        }
    }

    private fun bringCriticalAlertToFront(appContext: Context) {
        val returnIntent = Intent(appContext, CriticalAlertActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        runCatching { appContext.startActivity(returnIntent) }
            .onFailure { Log.w(TAG, "Unable to bring CriticalAlertActivity to front", it) }
    }

    private fun persistJobResult(
        appContext: Context,
        job: AutoSendJob,
        status: String,
        detail: String
    ) {
        if (job.auditId <= 0L) return
        val contactSummary = "${job.contactName} (${job.phone})"
        ioScope.launch {
            runCatching {
                AlertaCierresDatabase.getInstance(appContext)
                    .lotteryDao()
                    .updateAuditDispatchResult(
                        auditId = job.auditId,
                        status = status,
                        detail = detail,
                        targetContact = contactSummary
                    )
            }
        }
    }

    fun isWhatsAppPackage(pkg: String?): Boolean {
        return pkg == WhatsAppPackagePreference.WHATSAPP_MESSENGER.packageName ||
            pkg == WhatsAppPackagePreference.WHATSAPP_BUSINESS.packageName
    }
}

/**
 * Native Android AccessibilityService that clicks WhatsApp's Send button ONLY when
 * Alerta Cierres has an active queued closing-alert or supervisor-escalation job.
 */
class WhatsAppAutoSendService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        activeInstance = this
        Log.i(TAG, "WhatsAppAutoSendService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val activeJob = WhatsAppAutoSendOrchestrator.currentJob ?: return
        val eventPkg = event?.packageName?.toString()
        if (eventPkg != null && !WhatsAppAutoSendOrchestrator.isWhatsAppPackage(eventPkg)) {
            return
        }
        tryClickSendInActiveWindows(activeJob)
    }

    internal fun tryClickSendInActiveWindows(activeJob: AutoSendJob) {
        val candidateRoots = mutableListOf<AccessibilityNodeInfo>()
        runCatching { rootInActiveWindow }
            .getOrNull()
            ?.takeIf { WhatsAppAutoSendOrchestrator.isWhatsAppPackage(it.packageName?.toString()) }
            ?.let { candidateRoots.add(it) }

        if (candidateRoots.isEmpty()) {
            runCatching { windows }.getOrNull()?.forEach { win ->
                if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    val root = runCatching { win.root }.getOrNull()
                    if (root != null && WhatsAppAutoSendOrchestrator.isWhatsAppPackage(root.packageName?.toString())) {
                        candidateRoots.add(root)
                    }
                }
            }
        }

        for (root in candidateRoots) {
            val rootPkg = root.packageName?.toString() ?: activeJob.targetPackage
            val sendNode = findSendButtonNode(root, rootPkg)
            if (sendNode != null) {
                val targetToClick = resolveClickableTarget(sendNode)
                if (targetToClick != null && targetToClick.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    WhatsAppAutoSendOrchestrator.onSendButtonClicked(this)
                    return
                }
            }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected = false
        if (activeInstance === this) activeInstance = null
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {
        Log.w(TAG, "WhatsAppAutoSendService interrupted")
    }

    override fun onDestroy() {
        isConnected = false
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }

    private fun findSendButtonNode(
        root: AccessibilityNodeInfo,
        pkgName: String?
    ): AccessibilityNodeInfo? {
        // 1. Fast lookup via known WhatsApp & WhatsApp Business Send view IDs
        val candidateIds = buildList {
            if (!pkgName.isNullOrBlank()) {
                add("$pkgName:id/send")
                add("$pkgName:id/send_container")
            }
            add("com.whatsapp:id/send")
            add("com.whatsapp.w4b:id/send")
            add("com.whatsapp:id/send_container")
            add("com.whatsapp.w4b:id/send_container")
        }.distinct()

        for (viewId in candidateIds) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull()
            val match = nodes?.firstOrNull { it.isVisibleToUser && it.isEnabled && resolveClickableTarget(it) != null }
            if (match != null) return match
        }

        // 2. Fallback recursive scan matching ES/EN contentDescription ("Enviar" / "Send")
        return findNodeBySendDescription(root)
    }

    private fun findNodeBySendDescription(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (node.isVisibleToUser && node.isEnabled && isSendDescription(desc)) {
            if (resolveClickableTarget(node) != null) return node
        }
        for (i in 0 until node.childCount) {
            val found = findNodeBySendDescription(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun resolveClickableTarget(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isClickable && node.isEnabled) return node
        var current = node.parent
        repeat(2) {
            if (current != null && current.isClickable && current.isEnabled) return current
            current = current?.parent
        }
        return null
    }

    companion object {
        private const val TAG = "WhatsAppAutoSendSvc"

        @Volatile
        var isConnected: Boolean = false
            private set

        @Volatile
        internal var activeInstance: WhatsAppAutoSendService? = null

        private val SEND_LABELS = setOf(
            "enviar",
            "send",
            "enviar mensaje",
            "send message"
        )

        fun isSendDescription(raw: String): Boolean {
            val normalized = raw.trim().lowercase()
            return normalized in SEND_LABELS
        }
    }
}
