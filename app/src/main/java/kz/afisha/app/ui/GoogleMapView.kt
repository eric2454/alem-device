package kz.afisha.app.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.MarkerOptions
import kz.afisha.app.BuildConfig
import kz.afisha.app.data.Event

/**
 * Google картасы. API кілті болса, барлық орынның нүктесі бірге көрінеді.
 * Кілт жоқта таңдалған бір орын Google Maps-тің кірістірілген картасымен көрсетіледі.
 */
@Composable
fun GoogleMapView(
    places: List<Place>,
    selected: String?,
    dark: Boolean,
    interactive: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (BuildConfig.HAS_MAPS_KEY) {
        SdkMap(places, selected, dark, interactive, onSelect, modifier)
    } else {
        val place = places.firstOrNull { it.key == selected } ?: places.firstOrNull()
        if (place != null) EmbeddedMap(place, dark, modifier)
    }
}

@Composable
private fun SdkMap(
    places: List<Place>, selected: String?, dark: Boolean, interactive: Boolean,
    onSelect: (String) -> Unit, modifier: Modifier,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val click by rememberUpdatedState(onSelect)
    val view = remember { MapView(context, GoogleMapOptions().liteMode(!interactive).mapToolbarEnabled(false)) }
    var map by remember { mutableStateOf<GoogleMap?>(null) }

    DisposableEffect(lifecycle) {
        var destroyed = false
        // Кеш қосылған бақылаушыға ON_CREATE..ON_RESUME ретімен қайта жіберіледі
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> view.onCreate(null)
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                Lifecycle.Event.ON_DESTROY -> {
                    destroyed = true
                    view.onDestroy()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        view.getMapAsync { map = it }
        onDispose {
            lifecycle.removeObserver(observer)
            if (!destroyed) {
                view.onPause()
                view.onStop()
                view.onDestroy()
            }
        }
    }

    LaunchedEffect(map, places, selected, dark, s) {
        val google = map ?: return@LaunchedEffect
        google.setMapStyle(if (dark) MapStyleOptions(NIGHT_STYLE) else null)
        google.clear()
        for (place in places) {
            val hue = if (place.key == selected) BitmapDescriptorFactory.HUE_YELLOW else BitmapDescriptorFactory.HUE_CYAN
            google.addMarker(
                MarkerOptions().position(LatLng(place.lat, place.lng))
                    .title(s.venue(place.event))
                    .icon(BitmapDescriptorFactory.defaultMarker(hue))
            )?.tag = place.key
        }
        google.setOnMarkerClickListener { marker ->
            (marker.tag as? String)?.let(click)
            true
        }
    }
    LaunchedEffect(map, selected) {
        val google = map ?: return@LaunchedEffect
        val place = places.firstOrNull { it.key == selected }
        when {
            place == null -> google.moveCamera(CameraUpdateFactory.newLatLngZoom(KAZAKHSTAN, 4.3f))
            interactive -> google.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(place.lat, place.lng), 14f))
            else -> google.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(place.lat, place.lng), 15f))
        }
    }
    AndroidView(factory = { view }, modifier = modifier)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedMap(place: Place, dark: Boolean, modifier: Modifier) {
    val language = if (LocalStrings.current.russian) "ru" else "kk"
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                // wrap_content болса, WebView ішіндегі 100% биіктік нөлге тең болып қалады
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        // Карта ішіндегі сілтеме Google Maps қосымшасында ашылады
                        if (request.isForMainFrame) openLink(view.context, request.url.toString())
                        return request.isForMainFrame
                    }
                }
            }
        },
        onRelease = { it.destroy() },
        update = { web ->
            val html = embedHtml(place, dark, language)
            if (web.tag != html) {
                web.tag = html
                web.setBackgroundColor(if (dark) 0xFF111E23.toInt() else 0xFFDFE8EB.toInt())
                web.loadDataWithBaseURL("https://kz.afisha.app/", html, "text/html", "utf-8", null)
            }
        },
    )
}

private fun embedHtml(place: Place, dark: Boolean, language: String): String {
    val filter = if (dark) "filter:invert(.9) hue-rotate(180deg)" else ""
    val source = "https://www.google.com/maps?q=${place.lat},${place.lng}&z=15&hl=$language&output=embed"
    return """<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>html,body{margin:0;height:100%;overflow:hidden}iframe{position:fixed;inset:0;border:0;width:100%;height:100%;$filter}</style>
        <iframe src="${source.replace("&", "&amp;")}"></iframe>"""
}

private fun target(event: Event, s: Strings): String =
    if (event.lat != null && event.lng != null) "${event.lat},${event.lng}"
    else Uri.encode("${s.venue(event)}, ${s.city(event)}")

fun openMap(context: Context, event: Event, s: Strings) =
    openLink(context, "https://www.google.com/maps/search/?api=1&query=${target(event, s)}")

fun openRoute(context: Context, event: Event, s: Strings) =
    openLink(context, "https://www.google.com/maps/dir/?api=1&destination=${target(event, s)}")

fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (ignored: ActivityNotFoundException) {
    }
}

private val KAZAKHSTAN = LatLng(48.2, 72.0)

private const val NIGHT_STYLE = """[
{"elementType":"geometry","stylers":[{"color":"#15252b"}]},
{"elementType":"labels.text.fill","stylers":[{"color":"#a3b7bf"}]},
{"elementType":"labels.text.stroke","stylers":[{"color":"#0b171b"}]},
{"featureType":"road","elementType":"geometry","stylers":[{"color":"#2a3f47"}]},
{"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#16332c"}]},
{"featureType":"water","elementType":"geometry","stylers":[{"color":"#06303b"}]}
]"""
