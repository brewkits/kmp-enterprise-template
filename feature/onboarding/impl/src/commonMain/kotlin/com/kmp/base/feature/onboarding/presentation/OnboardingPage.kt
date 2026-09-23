package com.kmp.base.feature.onboarding.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.component.PrimaryButton
import com.kmp.base.feature.onboarding.api.OnboardingStep

@Composable
fun OnboardingPage(
    viewModel: OnboardingViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState = viewModel.state.collectAsState()
    val steps = uiState.value.steps
    val currentIndex = uiState.value.currentIndex
    val isLastStep = uiState.value.isLastStep
    val isCompleting = uiState.value.isCompleting

    val currentStep: OnboardingStep = steps.getOrNull(currentIndex) ?: return

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (!isLastStep) {
                    TextButton(onClick = viewModel::onSkipClick) {
                        Text("Skip")
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Animated step content
            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it } + fadeOut())
                    } else {
                        (slideInHorizontally { -it } + fadeIn()) togetherWith
                            (slideOutHorizontally { it } + fadeOut())
                    }
                },
                label = "OnboardingStep",
            ) { _ ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Illustration placeholder
                    Surface(
                        modifier = Modifier.size(220.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {}

                    Spacer(Modifier.height(40.dp))

                    Text(
                        text = currentStep.titleKey,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = currentStep.descriptionKey,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Step dots indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.wrapContentHeight(),
            ) {
                steps.forEachIndexed { index, _ ->
                    val isSelected = index == currentIndex
                    Surface(
                        modifier = Modifier.size(if (isSelected) 12.dp else 8.dp),
                        shape = CircleShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ) {}
                }
            }

            Spacer(Modifier.height(32.dp))

            PrimaryButton(
                title = if (isLastStep) "Get Started" else "Next",
                onClicked = viewModel::onNextClick,
                modifier = Modifier.fillMaxWidth(),
                isLoading = isCompleting,
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
