package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SearchCitation
import com.example.ui.MarketHistoryItem
import com.example.ui.MarketQueryState
import com.example.ui.theme.LocalFinanceColors

private val QUICK_PROMPTS = listOf(
    "قیمت روز طلای ۱۸ عیار و سکه امامی امروز در ایران چقدر است؟" to "نرخ روز طلا و سکه",
    "نرخ روز دلار و یورو در بازار آزاد ایران امروز چقدر است؟" to "نرخ روز ارز",
    "سود سپرده بانکی و صندوق‌های درآمد ثابت در ایران الان چند درصد است؟" to "سود بانکی و صندوق",
    "بهترین روش مطمئن برای حفظ ارزش پس‌انداز ماهانه یک مغازه‌دار چیست؟" to "حفظ ارزش پس‌انداز",
    "آخرین نرخ تورم و تغییرات قیمت کالاهای اساسی در ایران چیست؟" to "تورم و کالاهای اساسی",
    "بر اساس خلاصه بودجه ماهانه من، چه پیشنهادی برای کنترل هزینه و رسیدن به هدف پس‌انداز داری؟" to "تحلیل بودجه من"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketSearchScreen(
    queryState: MarketQueryState,
    history: List<MarketHistoryItem>,
    onAsk: (question: String, includeBudgetContext: Boolean) -> Unit,
    onDismissError: () -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val financeColors = LocalFinanceColors.current
    var input by remember { mutableStateOf("") }
    var shareBudgetContext by remember { mutableStateOf(false) }
    val isBusy = queryState is MarketQueryState.Loading || queryState is MarketQueryState.Streaming

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "market_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TravelExplore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "استعلام لحظه‌ای بازار",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "متصل به جستجوی زنده گوگل برای نرخ روز طلا، ارز، کالاها و راهنمای پس‌انداز",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (history.isNotEmpty() && !isBusy) {
                        IconButton(onClick = onClearHistory) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "پاک کردن تاریخچه استعلام")
                        }
                    }
                }
            }

            // Input card
            item(key = "market_input") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it.take(400) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("market_query_input"),
                            label = { Text("قیمت یا سؤال مالی خود را بپرسید") },
                            placeholder = { Text("مثلاً قیمت روز طلای ۱۸ عیار یا نرخ سود بانکی...") },
                            enabled = !isBusy,
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (input.isNotBlank() && !isBusy) {
                                        onAsk(input, shareBudgetContext)
                                        input = ""
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = shareBudgetContext,
                                onClick = { shareBudgetContext = !shareBudgetContext },
                                label = {
                                    Text(
                                        text = "ضمیمه خلاصه بودجه من",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                            Button(
                                onClick = {
                                    if (input.isNotBlank()) {
                                        onAsk(input, shareBudgetContext)
                                        input = ""
                                    }
                                },
                                enabled = input.isNotBlank() && !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("market_send_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("استعلام")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for ((fullQuery, label) in QUICK_PROMPTS) {
                                AssistChip(
                                    onClick = {
                                        if (!isBusy) {
                                            val autoContext = label == "تحلیل بودجه من" || shareBudgetContext
                                            onAsk(fullQuery, autoContext)
                                        }
                                    },
                                    enabled = !isBusy,
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            // Active loading / streaming / error state
            when (queryState) {
                is MarketQueryState.Loading -> {
                    item(key = "state_loading") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "در حال جستجوی اطلاعات به‌روز در گوگل...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                is MarketQueryState.Streaming -> {
                    item(key = "state_streaming") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = queryState.question,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                HorizontalDivider(color = financeColors.hairline)
                                Text(
                                    text = queryState.partialText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
                is MarketQueryState.Error -> {
                    item(key = "state_error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = financeColors.dangerContainer
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = financeColors.danger)
                                    Text(
                                        text = "خطا در دریافت اطلاعات",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = financeColors.danger
                                    )
                                }
                                Text(
                                    text = queryState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = financeColors.danger
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { onAsk(queryState.question, shareBudgetContext) }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("تلاش مجدد", color = financeColors.danger)
                                    }
                                    TextButton(onClick = onDismissError) {
                                        Text("بستن", color = financeColors.danger)
                                    }
                                }
                            }
                        }
                    }
                }
                MarketQueryState.Idle -> Unit
            }

            if (history.isEmpty() && queryState is MarketQueryState.Idle) {
                item(key = "market_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, financeColors.hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "برای استعلام زنده یکی از گزینه‌ها را بزنید",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "تمام پاسخ‌ها با منابع معتبر جستجوی گوگل نمایش داده می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(history, key = { it.id }) { item ->
                    MarketAnswerCard(
                        item = item,
                        onOpenUrl = { url ->
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(intent)
                            }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketAnswerCard(
    item: MarketHistoryItem,
    onOpenUrl: (String) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.hairline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = item.question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (item.usedBudgetContext) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(financeColors.savingsContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "با بودجه شما",
                            style = MaterialTheme.typography.labelSmall,
                            color = financeColors.savings
                        )
                    }
                }
            }
            HorizontalDivider(color = financeColors.hairline)
            Text(
                text = item.answer,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (item.citations.isNotEmpty()) {
                HorizontalDivider(color = financeColors.hairline)
                Text(
                    text = "منابع جستجوی گوگل:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (cite in item.citations.take(6)) {
                        CitationPill(citation = cite, onClick = { onOpenUrl(cite.url) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CitationPill(citation: SearchCitation, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = citation.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp)
            )
        }
    }
}
