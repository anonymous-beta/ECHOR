
package com.anonymousbeta.echor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymousbeta.echor.ui.theme.EchorPalette
import com.anonymousbeta.echor.ui.theme.EchorThemeController

@Composable
fun ThemeScreen() {

    val context = LocalContext.current
    val selected = EchorThemeController.selectedPalette

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(28.dp))

        Text(
            text = "Appearance",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Make ECHOR yours. Choose your visual identity.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(25.dp))

        Text(
            text = "LIVE PREVIEW",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.7.sp,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(12.dp))

        ChatPreview(
            palette = selected
        )

        Spacer(Modifier.height(27.dp))

        Text(
            text = "AVAILABLE THEMES",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.7.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(13.dp))

        EchorPalette.entries.forEach { palette ->

            ThemeOption(
                palette = palette,
                selected = selected == palette,
                onClick = {
                    EchorThemeController.select(
                        context,
                        palette
                    )
                }
            )

            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Your theme is saved automatically on this device.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ThemeOption(
    palette: EchorPalette,
    selected: Boolean,
    onClick: () -> Unit
) {

    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(palette.background),
            contentAlignment = Alignment.Center
        ) {

            Box(
                modifier = Modifier
                    .size(27.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = palette.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = palette.description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (selected) {

            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected theme",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun ChatPreview(
    palette: EchorPalette
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(19.dp))
            .background(palette.background)
            .border(
                1.dp,
                palette.accent.copy(alpha = 0.25f),
                RoundedCornerShape(19.dp)
            )
            .padding(15.dp)
    ) {

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(35.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "A",
                    color = palette.accent,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(10.dp))

            Column {
                Text(
                    text = "Alex",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )

                Text(
                    text = "Direct conversation",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {

            Box(
                modifier = Modifier
                    .widthIn(max = 230.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 14.dp,
                            bottomEnd = 14.dp,
                            bottomStart = 14.dp
                        )
                    )
                    .background(palette.surfaceVariant)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Hey! Are you connected?",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {

            Box(
                modifier = Modifier
                    .widthIn(max = 230.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 14.dp,
                            topEnd = 4.dp,
                            bottomEnd = 14.dp,
                            bottomStart = 14.dp
                        )
                    )
                    .background(palette.accent)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Connection established.",
                    color = Color(0xFF080B08),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(17.dp))

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Message...",
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(29.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "↑",
                        color = Color(0xFF080B08),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
