package com.manihq.tripmate.android.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.R
import com.manihq.tripmate.android.components.CollectEffects
import com.manihq.tripmate.android.components.FormTextField
import com.manihq.tripmate.android.theme.Brand
import com.manihq.tripmate.android.viewmodel.OnboardingEffect
import com.manihq.tripmate.android.viewmodel.OnboardingEvent
import com.manihq.tripmate.android.viewmodel.OnboardingState
import com.manihq.tripmate.android.viewmodel.OnboardingViewModel
import com.manihq.tripmate.android.viewmodel.SplashEffect
import com.manihq.tripmate.android.viewmodel.SplashEvent
import com.manihq.tripmate.android.viewmodel.SplashViewModel
import com.manihq.tripmate.core.AppInfo
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun SplashScreen(onOnboarding: () -> Unit, onHome: () -> Unit, demoName: String? = null, viewModel: SplashViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.onEvent(SplashEvent.Start(demoName)) }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            SplashEffect.GoToOnboarding -> onOnboarding()
            SplashEffect.GoToHome -> onHome()
        }
    }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(600)) }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Brand.Ocean, Brand.OceanDark))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(fade.value).padding(32.dp)) {
            Icon(painterResource(R.drawable.ic_splash_mark), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(120.dp))
            Text(AppInfo.NAME, style = MaterialTheme.typography.displaySmall, color = Color.White, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            Text(AppInfo.TAGLINE, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            val error = state.error
            if (error != null) {
                Text(error, color = Color.White, textAlign = TextAlign.Center)
                TextButton(onClick = { viewModel.onEvent(SplashEvent.Retry) }) { Text("Try again", color = Brand.Gold) }
            } else {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        }
    }
}

private data class OnboardingPage(val icon: ImageVector, val title: String, val body: String)

private val pages = listOf(
    OnboardingPage(Icons.Outlined.Route, "Plan every day", "Build day-by-day itineraries, reorder activities and keep every booking in one timeline."),
    OnboardingPage(Icons.Outlined.ReceiptLong, "Track and split costs", "Log expenses in any currency, watch your budget and see exactly who owes whom."),
    OnboardingPage(Icons.Outlined.Explore, "Discover and save", "Browse hand-picked destinations and save the places you dream about. Everything works offline."),
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { if (it == OnboardingEffect.Finished) onFinished() }
    OnboardingContent(state, viewModel::onEvent)
}

@Composable
private fun OnboardingContent(state: OnboardingState, onEvent: (OnboardingEvent) -> Unit) {
    val pagerState = rememberPagerState { OnboardingState.PAGE_COUNT }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pagerState.currentPage) { onEvent(OnboardingEvent.PageChanged(pagerState.currentPage)) }
    LaunchedEffect(state.page) { if (pagerState.currentPage != state.page) pagerState.animateScrollToPage(state.page) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
            if (!state.isLastPage) {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(OnboardingState.PAGE_COUNT - 1) } }) { Text("Skip") }
            }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(160.dp).background(
                        Brush.linearGradient(listOf(Brand.Ocean, Brand.Lagoon)),
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(page.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(72.dp))
                }
                Spacer(Modifier.height(40.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(12.dp))
                Text(page.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                if (index == OnboardingState.PAGE_COUNT - 1) {
                    Spacer(Modifier.height(28.dp))
                    FormTextField(
                        value = state.name,
                        onValueChange = { onEvent(OnboardingEvent.NameChanged(it)) },
                        label = "What should we call you?",
                        leadingIcon = Icons.Outlined.Person,
                        imeAction = ImeAction.Done,
                        error = state.error,
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(OnboardingState.PAGE_COUNT) { index ->
                    val selected = index == pagerState.currentPage
                    Box(
                        Modifier
                            .height(8.dp)
                            .width(if (selected) 24.dp else 8.dp)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    )
                }
            }
            Button(
                onClick = { if (state.isLastPage) onEvent(OnboardingEvent.Finish) else onEvent(OnboardingEvent.Next) },
                enabled = !state.isSaving,
            ) { Text(if (state.isLastPage) "Get started" else "Next") }
        }
    }
}
