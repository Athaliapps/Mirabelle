package com.mirabelle.app.images

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityOptionsCompat
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MultipleImagePickerTest {
    private class EmptyApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit

        override fun insertBottomUp(index: Int, instance: Unit) = Unit

        override fun remove(index: Int, count: Int) = Unit

        override fun move(from: Int, to: Int, count: Int) = Unit

        override fun onClear() = Unit
    }

    @Test
    fun pendingLibraryResultKeepsItsRequestAfterCompositionRestoration() {
        var requestCode = 0
        val registry =
            object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    code: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    requestCode = code
                }
            }
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        val recomposer = Recomposer(Dispatchers.Unconfined)
        var launcher: MultipleImagePickerLauncher? = null
        val failures = mutableListOf<Pair<Long, ImageSelectionError>>()
        fun compose(
            saved: Map<String, List<Any?>>? = null
        ): Pair<Composition, androidx.compose.runtime.saveable.SaveableStateRegistry> {
            val state = SaveableStateRegistry(saved) { true }
            val composition = Composition(EmptyApplier(), recomposer)
            composition.setContent {
                CompositionLocalProvider(
                    LocalContext provides RuntimeEnvironment.getApplication(),
                    LocalActivityResultRegistryOwner provides owner,
                    LocalSaveableStateRegistry provides state,
                ) {
                    launcher =
                        rememberMultipleImagePickerLauncher(
                            1,
                            { _, _ -> error("too many photos") },
                            { id, error -> failures.add(id to error) },
                        )
                }
            }
            return composition to state
        }
        val first = compose()
        launcher!!.pickFromLibrary(42L)
        val saved = first.second.performSave()
        first.first.dispose()
        val restored = compose(saved)
        val data = ClipData.newRawUri("first", Uri.parse("content://photos/1"))
        data.addItem(ClipData.Item(Uri.parse("content://photos/2")))
        registry.dispatchResult(requestCode, Activity.RESULT_OK, Intent().apply { clipData = data })
        assertEquals(listOf(42L to ImageSelectionError.Count), failures)
        restored.first.dispose()
        recomposer.close()
    }
}
