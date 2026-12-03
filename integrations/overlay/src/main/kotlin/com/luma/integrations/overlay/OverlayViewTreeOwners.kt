package com.luma.integrations.overlay

import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * The two view-tree owners Compose insists on when it is composed into a window that has
 * no Activity (a `TYPE_APPLICATION_OVERLAY`): `AndroidComposeView` throws
 * "Composed into the View which doesn't propagate ViewTreeLifecycleOwner!" / "…
 * ViewTreeSavedStateRegistryOwner!" otherwise.
 *
 * There is nothing to save — the floating controls hold no user state across process
 * death — so the saved-state registry is a real, empty one rather than a fake, and the
 * lifecycle is driven by the window: CREATED on attach, RESUMED once attached, DESTROYED
 * on removal (which disposes the composition).
 *
 * Main thread only, like everything that touches views.
 */
internal class OverlayViewTreeOwners : LifecycleOwner, SavedStateRegistryOwner {

    private val registry: LifecycleRegistry = LifecycleRegistry(this)
    private val controller: SavedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    init {
        controller.performAttach()
        controller.performRestore(null)
    }

    /** Publishes both owners on the window's root view so Compose can find them. */
    fun installOn(root: View) {
        root.setViewTreeLifecycleOwner(this)
        root.setViewTreeSavedStateRegistryOwner(this)
    }

    fun onAttached() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun onRemoved() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
