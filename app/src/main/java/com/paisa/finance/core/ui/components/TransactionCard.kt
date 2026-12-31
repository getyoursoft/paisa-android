package com.paisa.finance.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.domain.model.TransactionType

data class TransactionCardItem(
    val id: String,
    val title: String,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val accountName: String,
    val toAccountName: String? = null,
    val amountPaise: Long,
    val type: TransactionType,
    val dateMillis: Long,
    val notes: String? = null,
    val hasReceipt: Boolean = false
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionCard(
    item: TransactionCardItem,
    currencyCode: String,
    hideBalances: Boolean,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    expandable: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onEdit: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onViewDetails: (() -> Unit)? = null
) {
    val colors = PaisaTheme.colors
    var expanded by remember(item.id) { mutableStateOf(false) }
    val amountColor = when (item.type) {
        TransactionType.INCOME -> colors.income
        TransactionType.EXPENSE -> colors.expense
        TransactionType.TRANSFER -> colors.transfer
    }
    val signedPaise = when (item.type) {
        TransactionType.INCOME -> item.amountPaise
        TransactionType.EXPENSE -> -item.amountPaise
        TransactionType.TRANSFER -> item.amountPaise
    }
    val iconColor = if (item.type == TransactionType.TRANSFER) {
        colors.transfer
    } else {
        Color(item.categoryColor)
    }

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isSelected) colors.emeraldAccent.copy(alpha = 0.14f) else colors.glassSurface
            )
            .border(
                width = 1.dp,
                color = if (isSelected) colors.emeraldAccent.copy(alpha = 0.65f) else colors.glassBorderTop.copy(alpha = 0.55f),
                shape = shape
            )
            .combinedClickable(
                onClick = {
                    if (selectionMode) {
                        onClick()
                    } else if (expandable) {
                        expanded = !expanded
                    } else {
                        onClick()
                    }
                },
                onLongClick = onLongClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (selectionMode) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) colors.emeraldAccent else colors.glassSurfaceSubtle
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = Color(0xFF042216),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else {
                    CategoryIcon(
                        iconKey = if (item.type == TransactionType.TRANSFER) "transfer" else item.categoryIcon,
                        tintColor = iconColor,
                        size = 42.dp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.title.ifBlank { item.categoryName },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.hasReceipt) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.Receipt,
                                contentDescription = "Receipt attached",
                                tint = colors.emeraldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val accountLabel = if (item.type == TransactionType.TRANSFER && !item.toAccountName.isNullOrBlank()) {
                        "${item.accountName} → ${item.toAccountName}"
                    } else {
                        "${item.categoryName} • ${item.accountName}"
                    }
                    Text(
                        text = "$accountLabel • ${DateUtils.formatRelativeDate(item.dateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = CurrencyFormatter.format(
                        amountPaise = signedPaise,
                        currencyCode = currencyCode,
                        includeSign = item.type != TransactionType.TRANSFER,
                        masked = hideBalances
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = amountColor,
                    maxLines = 1
                )
            }

            AnimatedVisibility(
                visible = expanded && !selectionMode,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(color = colors.glassBorderTop.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${DateUtils.formatFullDate(item.dateMillis)} at ${DateUtils.formatTime(item.dateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                    if (!item.notes.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        onViewDetails?.let {
                            TextButton(onClick = it) {
                                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Details", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        onEdit?.let {
                            TextButton(onClick = it) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        onDuplicate?.let {
                            TextButton(onClick = it) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        onDelete?.let {
                            TextButton(onClick = it) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.expense,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", style = MaterialTheme.typography.labelMedium, color = colors.expense)
                            }
                        }
                    }
                }
            }
        }
    }
}
