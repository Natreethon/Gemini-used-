package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdvisorModelMode
import com.example.data.formatCompactTokens
import com.example.data.formatCurrency
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseEmerald
import com.example.ui.theme.PulseIndigo
import com.example.viewmodel.AdvisorMessage
import com.example.viewmodel.AdvisorUiState

@Composable
fun AdvisorChatScreen(
    advisorState: AdvisorUiState,
    currency: String,
    thbRate: Double,
    activeAccountLabel: String,
    onSelectMode: (AdvisorModelMode) -> Unit,
    onSendMessage: (String, AdvisorModelMode?) -> Unit,
    onClearChat: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(advisorState.messages.size, advisorState.messages.lastOrNull()?.text?.length) {
        if (advisorState.messages.isNotEmpty()) {
            listState.animateScrollToItem(advisorState.messages.lastIndex)
        }
    }

    val quickPrompts = listOf(
        "วิเคราะห์โควตาและแผนลดค่าใช้จ่าย API เชิงลึก" to AdvisorModelMode.HIGH_THINKING,
        "เปรียบเทียบการใช้งานและงบของทุกบัญชีตอนนี้" to AdvisorModelMode.INTERACTIVE,
        "สรุปสถานะโควตาคงเหลือวันนี้แบบเร็ว" to AdvisorModelMode.FAST
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Header + Clear button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ผู้ช่วย Gemini AI FinOps",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "บันทึก Token อัตโนมัติเข้า: $activeAccountLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onClearChat,
                modifier = Modifier.testTag("clear_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "ล้างประวัติแชท",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Model & High Thinking Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdvisorModelMode.entries.forEach { mode ->
                FilterChip(
                    selected = advisorState.selectedMode == mode,
                    onClick = { onSelectMode(mode) },
                    leadingIcon = if (mode.highThinking) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = "High Thinking",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    label = { Text(mode.displayTitle) },
                    modifier = Modifier.testTag("advisor_mode_${mode.name.lowercase()}")
                )
            }
        }

        if (advisorState.selectedMode.highThinking) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = PulseIndigo.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, PulseIndigo.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = "High Thinking Active",
                        tint = PulseIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "เปิดโหมด High Thinking (gemini-4-carbon • ThinkingLevel.HIGH) สำหรับวิเคราะห์งบประมาณและสถาปัตยกรรม API เชิงลึก",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick FinOps Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { (prompt, mode) ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !advisorState.busy) {
                            onSendMessage(prompt, mode)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (mode.highThinking) Icons.Rounded.Psychology else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (mode.highThinking) PulseIndigo else PulseCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Error banner if AI call failed
        if (advisorState.errorMessage != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = advisorState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Scrollable Multi-Turn Conversation History
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(advisorState.messages, key = { it.id }) { msg ->
                ChatBubbleItem(
                    message = msg,
                    currency = currency,
                    thbRate = thbRate
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("ถามเรื่องโควตา ค่าใช้จ่าย หรือแผนลด Token…") },
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("advisor_chat_input")
            )
            Surface(
                shape = CircleShape,
                color = if (!advisorState.busy && inputText.isNotBlank()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !advisorState.busy && inputText.isNotBlank()) {
                        val toSend = inputText.trim()
                        inputText = ""
                        onSendMessage(toSend, null)
                    }
                    .testTag("advisor_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (advisorState.busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = PulseCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "ส่งข้อความ",
                            tint = if (inputText.isNotBlank()) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: AdvisorMessage,
    currency: String,
    thbRate: Double
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 330.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = if (message.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!message.isUser && message.modelId != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (message.highThinking) "✦ ${message.modelId} • HIGH THINKING" else "✦ ${message.modelId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.highThinking) PulseIndigo else PulseCyan
                        )
                    }
                }

                if (message.streaming && message.text.isBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = if (message.highThinking) PulseIndigo else PulseCyan
                        )
                        Text(
                            text = if (message.highThinking) "กำลังคิดวิเคราะห์เชิงลึก…" else "กำลังสร้างคำตอบ…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isUser) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                if (!message.isUser && message.totalTokens != null) {
                    val costLabel = message.costUsd?.let { formatCurrency(it, currency, thbRate) } ?: ""
                    Text(
                        text = "บันทึกแล้ว: ${formatCompactTokens(message.totalTokens)} tok • ${message.latencyMs ?: 0}ms • $costLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = PulseEmerald
                    )
                }
            }
        }
    }
}
