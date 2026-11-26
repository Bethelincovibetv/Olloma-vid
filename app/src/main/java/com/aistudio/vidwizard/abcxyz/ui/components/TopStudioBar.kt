package com.aistudio.vidwizard.abcxyz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aistudio.vidwizard.abcxyz.R
import com.aistudio.vidwizard.abcxyz.model.AppPhase
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo400
import com.aistudio.vidwizard.abcxyz.ui.theme.Indigo600
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate400
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate700
import com.aistudio.vidwizard.abcxyz.ui.theme.Slate800

@Composable
fun TopStudioBar(
    phase: AppPhase,
    onBackClick: () -> Unit
) {
    val canGoBack = phase == AppPhase.STORYBOARD || phase == AppPhase.EDITOR || phase == AppPhase.FINISHED
    val stepLabel = when (phase) {
        AppPhase.INPUT -> stringResource(R.string.step_config)
        AppPhase.GENERATING_SCRIPT -> stringResource(R.string.step_scripting)
        AppPhase.STORYBOARD -> stringResource(R.string.step_storyboard)
        AppPhase.EDITOR -> stringResource(R.string.step_editor)
        AppPhase.COMPILING -> stringResource(R.string.step_compiling)
        AppPhase.FINISHED -> stringResource(R.string.step_finished)
    }

    Surface(
        color = Slate800,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canGoBack) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Indigo600),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(stringResource(R.string.brand_vidwizard))
                        }
                        append(" ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Light, color = Indigo400)) {
                            append(stringResource(R.string.brand_ai))
                        }
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, Slate700, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = stepLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Slate400
                )
            }
        }
    }
    HorizontalDivider(color = Slate700, thickness = 1.dp)
}
