
package com.anonymousbeta.echor.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymousbeta.echor.data.StoredChatMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConversationBubble(
    message: StoredChatMessage,
    modifier: Modifier = Modifier
) {

    val outgoing = message.outgoing

    val bubbleColor = if (outgoing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = if (outgoing) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {

        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(
                    bubbleColor,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (outgoing) 18.dp else 5.dp,
                        bottomEnd = if (outgoing) 5.dp else 18.dp
                    )
                )
                .padding(
                    horizontal = 15.dp,
                    vertical = 11.dp
                )
        ) {

            Text(
                text = message.content,
                color = textColor,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )

            Spacer(Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.align(Alignment.End)
            ) {

                Text(
                    text = SimpleDateFormat(
                        "HH:mm",
                        Locale.getDefault()
                    ).format(Date(message.timestamp)),
                    fontSize = 10.sp,
                    color = textColor.copy(alpha = 0.65f)
                )

                if (outgoing) {

                    Spacer(Modifier.width(5.dp))

                    Icon(
                        imageVector = Icons.Default.Done,
                        contentDescription = "Sent",
                        tint = textColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
