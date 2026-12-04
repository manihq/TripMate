package com.manihq.tripmate.android.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.manihq.tripmate.android.BuildConfig

/**
 * Google Map with a marker when a Maps API key is configured (MAPS_API_KEY in local.properties). Without a
 * key it shows a card that opens the location in the user's maps app, so the screen still works.
 */
@Composable
fun DestinationMap(name: String, latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val openInMaps = {
        val uri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(name)})")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show()
        }
    }
    if (BuildConfig.HAS_MAPS_KEY) {
        val position = remember(latitude, longitude) { LatLng(latitude, longitude) }
        val camera = rememberCameraPositionState { this.position = CameraPosition.fromLatLngZoom(position, 11f) }
        Column(modifier) {
            GoogleMap(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(MaterialTheme.shapes.large)
                    .semantics { contentDescription = "Map of $name" },
                cameraPositionState = camera,
                uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
            ) {
                Marker(state = remember(position) { MarkerState(position) }, title = name)
            }
            FilledTonalButton(onClick = openInMaps, modifier = Modifier.padding(top = 8.dp)) { Text("Open in Maps") }
        }
    } else {
        Card(onClick = openInMaps, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("View $name on the map", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                Text("Opens your maps app", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
