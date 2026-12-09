package com.egreen.biblereader

import android.app.Presentation
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.egreen.biblereader.ui.AppViewModel
import com.egreen.biblereader.ui.BibleApp
import com.egreen.biblereader.ui.BibleTheme
import com.egreen.biblereader.ui.SecondScreen
import com.egreen.biblereader.ui.Sub
import com.egreen.biblereader.ui.Tab
import com.egreen.biblereader.ui.palette

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()
    private lateinit var displayManager: DisplayManager
    private var presentation: VersePresentation? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = updateSecondScreen()
        override fun onDisplayRemoved(displayId: Int) = updateSecondScreen()
        override fun onDisplayChanged(displayId: Int) = updateSecondScreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        displayManager = getSystemService(DisplayManager::class.java)
        setContent {
            LaunchedEffect(vm.secondScreenAuto) { updateSecondScreen() }
            BibleApp(vm)
        }
    }

    override fun onStart() {
        super.onStart()
        displayManager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        updateSecondScreen()
    }

    override fun onStop() {
        displayManager.unregisterDisplayListener(displayListener)
        closePresentation()
        vm.secondScreenActive = false
        super.onStop()
    }

    /** Finds a second built-in screen (like the AYN Thor's bottom screen), if there is one. */
    private fun findSecondDisplay(): Display? {
        val mine = window?.decorView?.display?.displayId ?: Display.DEFAULT_DISPLAY
        val presentationDisplays = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        presentationDisplays.firstOrNull { it.displayId != mine && it.state == Display.STATE_ON }?.let { return it }
        return displayManager.displays.firstOrNull {
            it.displayId != mine &&
                it.state == Display.STATE_ON &&
                (it.flags and Display.FLAG_PRIVATE) == 0 &&
                !it.name.contains("virtual", ignoreCase = true) &&
                !it.name.contains("overlay", ignoreCase = true)
        }
    }

    private fun updateSecondScreen() {
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return
        val target = if (vm.secondScreenAuto) findSecondDisplay() else null
        if (target == null) {
            closePresentation()
            vm.secondScreenActive = false
            return
        }
        if (presentation?.display?.displayId == target.displayId && presentation?.isShowing == true) {
            vm.secondScreenActive = true
            return
        }
        closePresentation()
        try {
            val p = VersePresentation(this, target, vm)
            p.show()
            presentation = p
            vm.secondScreenActive = true
            vm.panelOpen = false
        } catch (e: Exception) {
            presentation = null
            vm.secondScreenActive = false
        }
    }

    private fun closePresentation() {
        runCatching { presentation?.dismiss() }
        presentation = null
    }

    /** Controller buttons on handhelds like the AYN Thor. */
    fun handlePadKey(event: KeyEvent): Boolean {
        val fromPad = event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
            event.isFromSource(InputDevice.SOURCE_DPAD)
        if (!fromPad || vm.tab != Tab.READ || vm.sub != Sub.NONE) return false
        val handled = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y -> true
            else -> false
        }
        if (!handled) return false
        if (event.action != KeyEvent.ACTION_DOWN) return true
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_R1 -> vm.nextChapter()
            KeyEvent.KEYCODE_BUTTON_L1 -> vm.prevChapter()
            KeyEvent.KEYCODE_DPAD_DOWN -> vm.moveSelection(1)
            KeyEvent.KEYCODE_DPAD_UP -> vm.moveSelection(-1)
            KeyEvent.KEYCODE_BUTTON_A -> vm.togglePlay()
            KeyEvent.KEYCODE_BUTTON_X -> vm.openPanel()
            KeyEvent.KEYCODE_BUTTON_Y -> vm.toggleBookmark()
        }
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (handlePadKey(event)) return true
        return super.dispatchKeyEvent(event)
    }
}

/** Shows the verse panel full-time on the second screen. */
class VersePresentation(
    private val activity: MainActivity,
    display: Display,
    private val vm: AppViewModel,
) : Presentation(activity, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCancelable(false)
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setContent {
                BibleTheme(palette(vm.themeId)) { SecondScreen(vm) }
            }
        }
        window?.decorView?.let { d ->
            d.setViewTreeLifecycleOwner(activity)
            d.setViewTreeViewModelStoreOwner(activity)
            d.setViewTreeSavedStateRegistryOwner(activity)
        }
        setContentView(view)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (activity.handlePadKey(event)) return true
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) activity.onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
