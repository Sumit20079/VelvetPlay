package com.music.velvet

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.music.bitchord.R
import com.music.velvet.ui.LogoPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun LogoHost(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var crop by remember { mutableStateOf(Logo.crop) }
    var name by remember { mutableStateOf(Logo.name) }
    var inside by remember { mutableStateOf(Logo.inside) }
    var placed by remember { mutableStateOf(Logo.placed(context)) }
    LaunchedEffect(Unit) { photo = Logo.photo(context) }
    // Placing it happens on the home screen's own card.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { placed = Logo.placed(context) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { Logo.take(context, uri)?.let { photo = it; crop = Logo.crop } ?: Toast.makeText(context, R.string.logo_failed, Toast.LENGTH_SHORT).show() }
    }
    // Written once a finger has rested, not for every step of a drag.
    LaunchedEffect(crop, photo) { val now = photo ?: return@LaunchedEffect; delay(250); Logo.crop(crop); if (inside) Logo.wearInside(true, now, crop) }
    LogoPage(
        remember(photo) { photo?.asImageBitmap() }, crop, { crop = it }, name, { name = it; Logo.name(it) },
        inside, { on -> inside = on; photo?.let { Logo.wearInside(on, it, crop) } }, placed, contentPadding,
        onPick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onPut = {
            val now = photo
            if (now != null) {
                Logo.crop(crop)
                val was = placed
                val done = Logo.put(context, now, crop)
                if (!done) Toast.makeText(context, R.string.logo_refused, Toast.LENGTH_LONG).show() else if (was) Toast.makeText(context, R.string.logo_changed, Toast.LENGTH_SHORT).show()
            }
        },
    )
}
