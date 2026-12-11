package cz.opicebot.akvarko.ui.species

import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SetMeal
import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Autor a licence fotky (Wikimedia Commons). */
@Serializable
data class PhotoCredit(
    val file: String = "",
    val page: String = "",
    val license: String = "",
    val licenseUrl: String = "",
    val author: String = "",
)

/** Fotky druhů přibalené v aplikaci: assets/species_img/<id>.webp */
object SpeciesImages {
    private val cache = LruCache<String, ImageBitmap>(80)
    @Volatile private var credits: Map<String, PhotoCredit>? = null

    fun cached(id: String): ImageBitmap? = cache.get(id)

    suspend fun load(context: Context, id: String): ImageBitmap? = withContext(Dispatchers.IO) {
        cache.get(id) ?: runCatching {
            context.assets.open("species_img/$id.webp").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.asImageBitmap()?.also { cache.put(id, it) }
    }

    fun credit(context: Context, id: String): PhotoCredit? {
        val c = credits ?: runCatching {
            val text = context.assets.open("species_img/credits.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString<Map<String, PhotoCredit>>(text)
        }.getOrDefault(emptyMap()).also { credits = it }
        return c[id]
    }
}

@Composable
fun SpeciesImage(id: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val context = LocalContext.current
    val bmp by produceState(initialValue = SpeciesImages.cached(id), id) {
        if (value == null) value = SpeciesImages.load(context, id)
    }
    val b = bmp
    if (b != null) {
        Image(b, contentDescription = null, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SetMeal, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
