package com.manihq.tripmate.android.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.manihq.tripmate.android.theme.Brand
import com.manihq.tripmate.android.util.Formatters
import com.manihq.tripmate.domain.model.BudgetSummary
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripStatus

/** Remote or local image with a branded gradient while loading or when there is no image. */
@Composable
fun TravelImage(url: String?, contentDescription: String?, modifier: Modifier = Modifier) {
    val placeholder: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Brand.Ocean, Brand.Lagoon, Brand.Gold))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Landscape, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(40.dp))
        }
    }
    if (url.isNullOrBlank()) {
        Box(modifier) { placeholder() }
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = { placeholder() },
            error = { placeholder() },
        )
    }
}

/** Darkens the bottom of an image so white text on top stays readable. */
val ScrimBrush = Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))

@Composable
fun StatusBadge(status: TripStatus, modifier: Modifier = Modifier) {
    val (label, color) = when (status) {
        TripStatus.UPCOMING -> "Upcoming" to Brand.Ocean
        TripStatus.ONGOING -> "On the road" to Brand.Sunset
        TripStatus.COMPLETED -> "Completed" to Color(0xFF55605F)
    }
    Surface(color = color, contentColor = Color.White, shape = CircleShape, modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@Composable
fun TripCard(trip: Trip, onClick: () -> Unit, modifier: Modifier = Modifier, imageUrl: String? = trip.coverImage) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(180.dp)) {
            TravelImage(imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(ScrimBrush))
            StatusBadge(trip.status, Modifier.align(Alignment.TopStart).padding(12.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text(trip.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(trip.destination, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), maxLines = 1)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(Formatters.tripDates(trip), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                Formatters.moneyCompact(trip.totalBudget),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DestinationCard(
    destination: Destination,
    onClick: () -> Unit,
    onToggleSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClickLabel = "Open ${destination.name}", role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.78f).clip(MaterialTheme.shapes.large)) {
            TravelImage(destination.imageUrl, contentDescription = "Photo of ${destination.name}", modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(ScrimBrush))
            SaveButton(destination.isSaved, destination.name, onToggleSaved, Modifier.align(Alignment.TopEnd).padding(6.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text(destination.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(destination.country, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
            }
            RatingPill(destination.rating, Modifier.align(Alignment.TopStart).padding(10.dp))
        }
    }
}

@Composable
fun SaveButton(isSaved: Boolean, name: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (isSaved) 1.1f else 1f, label = "save-scale")
    IconButton(
        onClick = onToggle,
        modifier = modifier
            .size(40.dp)
            .background(Color.Black.copy(alpha = 0.28f), CircleShape)
            .semantics {
                contentDescription = if (isSaved) "Remove $name from saved" else "Save $name"
                stateDescription = if (isSaved) "Saved" else "Not saved"
            },
    ) {
        Icon(
            if (isSaved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = if (isSaved) Brand.Sunset else Color.White,
            modifier = Modifier.size((22 * scale).dp),
        )
    }
}

@Composable
fun RatingPill(rating: Double, modifier: Modifier = Modifier) {
    Surface(color = Color.White.copy(alpha = 0.92f), shape = CircleShape, modifier = modifier.semantics { contentDescription = "Rated $rating out of 5" }) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = Brand.Gold, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text("$rating", style = MaterialTheme.typography.labelMedium, color = Brand.Ink)
        }
    }
}

@Composable
fun BudgetCard(budget: BudgetSummary, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val progress by animateFloatAsState(budget.usageFraction.toFloat().coerceIn(0f, 1f), label = "budget")
    val barColor = when {
        budget.isOverBudget -> MaterialTheme.colorScheme.error
        budget.usageFraction > 0.85 -> Brand.Sunset
        else -> MaterialTheme.colorScheme.primary
    }
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Spent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.money(budget.spent), style = MaterialTheme.typography.headlineSmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("of ${Formatters.money(budget.budget)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${budget.usagePercent}% used", style = MaterialTheme.typography.labelLarge, color = barColor)
                }
            }
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(10.dp).semantics { stateDescription = "${budget.usagePercent} percent of budget used" },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (budget.isOverBudget) "Over budget by ${Formatters.money(budget.spent - budget.budget)}"
                else "${Formatters.money(budget.remaining)} remaining",
                style = MaterialTheme.typography.bodyMedium,
                color = if (budget.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) { content() }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) { content() }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
