package com.vknxworks.textctrl.ui.nav

import androidx.navigation.toRoute
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import kotlin.reflect.KClass

/** One place that knows where things open. */
class Navigator(val nav: NavHostController) {

    /** True when the screen on top is fully shown (not still animating in or already on its way out). */
    private fun settled(): Boolean =
        nav.currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) != false

    /** Opens a screen from a tap, ignoring taps on a screen that's already leaving or not shown yet. */
    fun navigate(route: Any) {
        if (!settled()) return
        nav.navigate(route) { launchSingleTop = true }
    }

    /** Opens a screen no matter what is animating: for things another app, a notification or a shortcut asked for. */
    fun navigateNow(route: Any) {
        nav.navigate(route) { launchSingleTop = true }
    }

    /**
     * Back from the screen the user is looking at. Repeat taps while a screen change is still
     * animating are ignored, and the first screen is never popped (that emptied the screen stack
     * and left a black screen until the app was restarted).
     */
    fun back() {
        val current = nav.currentBackStackEntry ?: return
        if (nav.previousBackStackEntry == null) return
        if (!current.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        nav.popBackStack()
    }

    /** Closes [route] if it's still on top, for screens that finish on their own (not from a tap). */
    fun close(route: KClass<out Any>) {
        val dest = nav.currentBackStackEntry?.destination ?: return
        if (nav.previousBackStackEntry != null && dest.hasRoute(route)) nav.popBackStack()
    }

    fun chat(threadId: Long, highlight: String? = null) = navigate(ChatRoute(threadId, highlight))
    fun newChat() = navigate(NewChatRoute())

    /** Opens a chat from outside (a notification, "text this number"): the chat list stays behind it. */
    fun openChatFresh(threadId: Long) {
        nav.navigate(ChatRoute(threadId)) { popUpTo(nav.graph.findStartDestination().id) }
    }

    /**
     * The same for what was asked for from outside. A chat that is already on top stays as it is, and a template or
     * filter being written stays under the chat instead of being closed.
     */
    fun openChatFromOutside(threadId: Long) {
        val top = nav.currentBackStackEntry
        if (top?.destination?.hasRoute<ChatRoute>() == true && top.toRoute<ChatRoute>().threadId == threadId) return
        val editors = listOf<Any>(SnippetsRoute, FiltersRoute).any { runCatching { nav.getBackStackEntry(it) }.isSuccess }
        if (editors) navigateNow(ChatRoute(threadId)) else openChatFresh(threadId)
    }

    /** The chat picked on the New chat screen takes that screen's place. */
    fun replaceWithChat(threadId: Long) {
        nav.navigate(ChatRoute(threadId)) { popUpTo<NewChatRoute> { inclusive = true } }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
