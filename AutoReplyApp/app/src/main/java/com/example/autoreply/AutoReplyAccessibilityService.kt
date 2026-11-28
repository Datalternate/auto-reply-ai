package com.example.autoreply

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AutoReplyAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "AutoReplyService"

        // Empty string = works across ALL apps (as requested)
        // Later you can put specific packages here if you want to limit it
        private const val TARGET_PACKAGE = ""

        // Simple rate limit so we don't spam replies
        private const val MIN_REPLY_INTERVAL_MS = 8000L
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var lastReplyTime = 0L
    private var lastProcessedMessage = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "Accessibility Service connected")

        // You can also configure flags programmatically here if needed
        val info = serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        // Works across all apps when TARGET_PACKAGE is empty
        val pkg = event.packageName?.toString() ?: return
        if (TARGET_PACKAGE.isNotEmpty() && pkg != TARGET_PACKAGE) {
            return
        }

        Log.d(TAG, "Event from: $pkg type=${event.eventType}")

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                processCurrentScreen()
            }
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> {
                // Future: handle notification-based quick replies
                Log.d(TAG, "Notification event from $pkg")
            }
        }
    }

    private fun processCurrentScreen() {
        val root = rootInActiveWindow ?: return

        try {
            // 1. Try to find the conversation / messages
            val messages = extractMessages(root)
            if (messages.isEmpty()) {
                root.recycle()
                return
            }

            val latestIncoming = messages.lastOrNull { it.isIncoming }
            if (latestIncoming == null) {
                root.recycle()
                return
            }

            // Avoid processing the same message repeatedly
            if (latestIncoming.text == lastProcessedMessage) {
                root.recycle()
                return
            }

            // Rate limit
            val now = System.currentTimeMillis()
            if (now - lastReplyTime < MIN_REPLY_INTERVAL_MS) {
                root.recycle()
                return
            }

            Log.i(TAG, "New incoming message detected: ${latestIncoming.text}")
            lastProcessedMessage = latestIncoming.text

            // 2. Generate reply (currently mock – replace with real AI later)
            serviceScope.launch {
                val reply = generateReply(messages)

                // 3. Inject the reply back into the UI
                injectReply(reply)
                lastReplyTime = System.currentTimeMillis()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error processing screen", e)
        } finally {
            root.recycle()
        }
    }

    /**
     * Very simple message extractor.
     * This is the part you will improve once you know the view IDs / structure of YOUR texting app.
     * For now it just collects all TextViews that look like messages.
     */
    private fun extractMessages(root: AccessibilityNodeInfo): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()
        val textNodes = mutableListOf<AccessibilityNodeInfo>()

        collectTextNodes(root, textNodes)

        // Heuristic: take the last few text nodes as messages
        // In a real app you would look for specific resource IDs or content descriptions
        textNodes.takeLast(8).forEach { node ->
            val text = node.text?.toString()?.trim()
            if (!text.isNullOrBlank() && text.length > 1) {
                // Super simple heuristic: assume messages that are not the input field
                val isEditable = node.isEditable
                if (!isEditable) {
                    // Rough guess: right-side messages are usually "me", left are "them"
                    // You will improve this by checking bounds or parent layout
                    result.add(ChatMessage(text = text, isIncoming = true))
                }
            }
        }

        textNodes.forEach { it.recycle() }
        return result
    }

    private fun collectTextNodes(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        if (node.text != null || node.contentDescription != null) {
            out.add(AccessibilityNodeInfo.obtain(node))
        }
        for (i in 0 until node.childCount) {
            collectTextNodes(node.getChild(i), out)
        }
    }

    /**
     * Generate a reply. Currently a smart-ish mock.
     * Later we will replace this with a real free AI API (Groq, Gemini, etc.).
     */
    private suspend fun generateReply(messages: List<ChatMessage>): String {
        val lastMessage = messages.lastOrNull { it.isIncoming }?.text ?: return "Okay"

        // Simple rule-based replies for testing (no internet needed)
        val lower = lastMessage.lowercase()
        return when {
            lower.contains("hello") || lower.contains("hi") || lower.contains("hey") ->
                "Hey! How's it going?"
            lower.contains("how are you") ->
                "I'm doing great, thanks for asking! What about you?"
            lower.contains("thank") ->
                "You're welcome! 😊"
            lower.contains("bye") || lower.contains("see you") ->
                "See you later!"
            lower.contains("?") ->
                "That's a good question. Let me think about it..."
            else ->
                "Got it! Thanks for the message."
        }

        // ---- Future real AI call example (uncomment and add your free API key) ----
        /*
        return try {
            callGroqOrOpenAI(messages)
        } catch (e: Exception) {
            Log.e(TAG, "AI call failed", e)
            "Sorry, I couldn't generate a reply right now."
        }
        */
    }

    private fun injectReply(replyText: String) {
        val root = rootInActiveWindow ?: return

        try {
            // Find an editable field (the message input)
            val editFields = root.findAccessibilityNodeInfosByViewId("android:id/input") // common
                .ifEmpty { findEditableNodes(root) }

            if (editFields.isEmpty()) {
                Log.w(TAG, "Could not find message input field")
                root.recycle()
                return
            }

            val input = editFields[0]

            // Set the text
            val args = Bundle()
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, replyText)
            val success = input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

            if (success) {
                Log.i(TAG, "Successfully set reply text: $replyText")

                // Optional: try to find and click a Send button
                // You will need to discover the correct view ID or text for your app
                // Example:
                // val sendButtons = root.findAccessibilityNodeInfosByText("Send")
                // sendButtons.firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } else {
                Log.w(TAG, "Failed to set text on input field")
            }

            editFields.forEach { it.recycle() }
        } catch (e: Exception) {
            Log.e(TAG, "Error injecting reply", e)
        } finally {
            root.recycle()
        }
    }

    private fun findEditableNodes(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        if (node == null) return result
        if (node.isEditable) {
            result.add(AccessibilityNodeInfo.obtain(node))
        }
        for (i in 0 until node.childCount) {
            result.addAll(findEditableNodes(node.getChild(i)))
        }
        return result
    }

    override fun onInterrupt() {
        Log.w(TAG, "Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "Service destroyed")
    }

    data class ChatMessage(
        val text: String,
        val isIncoming: Boolean
    )
}
