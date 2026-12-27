package kz.afisha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kz.afisha.app.BuildConfig
import kz.afisha.app.R

/** Барлық орын картада, төменде олардың фотолы карточкалары. Екеуі бір-бірімен байланысты. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(state: UiState, vm: AppViewModel, dark: Boolean) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var listing by rememberSaveable { mutableStateOf<String?>(null) }
    val cards = rememberLazyListState()

    if (state.places.isEmpty()) {
        if (state.ready) EmptyState(R.drawable.ic_map, s.noPlaces)
        return
    }
    // Кілтсіз карта бір орынды ғана көрсетеді, сондықтан бірден біріншісін таңдаймыз
    val current = selected ?: if (BuildConfig.HAS_MAPS_KEY) null else state.places.first().key
    // Нүкте басылса, соның карточкасы көрінетін жерге келеді
    LaunchedEffect(selected) {
        val index = state.places.indexOfFirst { it.key == selected }
        if (index >= 0) cards.animateScrollToItem(index)
    }

    Column(Modifier.fillMaxSize()) {
        GoogleMapView(
            places = state.places, selected = current, dark = dark, interactive = true,
            onSelect = { selected = it }, modifier = Modifier.fillMaxWidth().weight(1f),
        )
        LazyRow(
            Modifier.padding(vertical = 12.dp),
            state = cards,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.places, key = { it.key }) { place ->
                PlaceCard(
                    place = place,
                    selected = place.key == current,
                    onSelect = { selected = place.key },
                    onList = { if (place.events.size == 1) vm.open(place.event.id) else listing = place.key },
                    onRoute = { openRoute(context, place.event, s) },
                )
            }
        }
    }

    val place = state.places.firstOrNull { it.key == listing }
    if (place != null) {
        ModalBottomSheet(
            onDismissRequest = { listing = null },
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { Text(s.venue(place.event), style = posterStyle(24)) }
                items(place.events, key = { it.id }) { event ->
                    EventTicketCard(event, showDate = true, onClick = {
                        listing = null
                        vm.open(event.id)
                    })
                }
            }
        }
    }
}

@Composable
private fun PlaceCard(
    place: Place, selected: Boolean, onSelect: () -> Unit, onList: () -> Unit, onRoute: () -> Unit,
) {
    val s = LocalStrings.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.width(264.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(2.dp, if (selected) MaterialTheme.colorScheme.tertiary else Color.Transparent, shape)
            .clickable(onClick = onSelect)
    ) {
        Box(Modifier.height(104.dp)) {
            VenuePhoto(place.event, Modifier.fillMaxSize().photoScrim())
            Text(
                s.city(place.event), color = Color.White, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            )
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)) {
            Text(
                s.venue(place.event), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onList) { Text(s.eventCount(place.events.size)) }
                Box(Modifier.weight(1f))
                IconButton(onClick = onRoute) {
                    Icon(
                        painterResource(R.drawable.ic_route), contentDescription = s.route,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
