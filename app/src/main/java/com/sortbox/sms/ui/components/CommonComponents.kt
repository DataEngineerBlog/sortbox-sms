package com.sortbox.sms.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sortbox.sms.core.database.ThreadEntity
import com.sortbox.sms.core.model.SmsCategory
import com.sortbox.sms.core.util.Formatters
import com.sortbox.sms.ui.theme.AvatarPalette
import com.sortbox.sms.ui.theme.SemanticBillBg
import com.sortbox.sms.ui.theme.SemanticBillFg
import com.sortbox.sms.ui.theme.SemanticCreditBg
import com.sortbox.sms.ui.theme.SemanticCreditFg
import com.sortbox.sms.ui.theme.SemanticDebitBg
import com.sortbox.sms.ui.theme.SemanticDebitFg
import com.sortbox.sms.ui.theme.SemanticOfferBg
import com.sortbox.sms.ui.theme.SemanticOfferFg
import com.sortbox.sms.ui.theme.SemanticOtpBg
import com.sortbox.sms.ui.theme.SemanticOtpFg
import com.sortbox.sms.ui.theme.SemanticTravelBg
import com.sortbox.sms.ui.theme.SemanticTravelFg
import kotlin.math.abs

fun copyTextWithToast(context: Context, label: String, text: String) {
    val cb = context.getSystemService(ClipboardManager::class.java)
    cb?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

@Composable
fun SenderAvatar(
    displayName: String,
    category: SmsCategory = SmsCategory.PERSONAL,
    isAlphanumeric: Boolean = false,
    badgeType: String? = null,
    selected: Boolean = false,
    size: Dp = 46.dp
) {
    val color = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        AvatarPalette[abs(displayName.hashCode()) % AvatarPalette.size]
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        when {
            selected -> Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(size * 0.56f)
            )
            badgeType == "OTP" -> Icon(
                Icons.Outlined.Shield,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
            badgeType == "TRAVEL" -> Icon(
                Icons.Outlined.Flight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
            badgeType == "BILL" -> Icon(
                Icons.AutoMirrored.Outlined.ReceiptLong,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
            isAlphanumeric && category == SmsCategory.TRANSACTIONS -> Icon(
                Icons.Outlined.AccountBalance,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
            isAlphanumeric && category == SmsCategory.PROMOTIONS -> Icon(
                Icons.Outlined.LocalOffer,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.48f)
            )
            displayName.none { it.isLetter() } -> Icon(
                Icons.Outlined.Person,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.54f)
            )
            else -> Text(
                text = Formatters.senderInitials(displayName),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.34f).sp
            )
        }
    }
}

@Composable
fun SmartBadgeChip(
    text: String,
    badgeType: String?,
    onClick: (() -> Unit)? = null,
    showCopyIcon: Boolean = false
) {
    val (bg, fg) = when (badgeType) {
        "OTP" -> MaterialTheme.colorScheme.primary to Color.White
        "OTP_SOFT" -> SemanticOtpBg to SemanticOtpFg
        "TXN_CREDIT" -> SemanticCreditBg to SemanticCreditFg
        "TXN_DEBIT" -> SemanticDebitBg to SemanticDebitFg
        "BILL" -> SemanticBillBg to SemanticBillFg
        "TRAVEL" -> SemanticTravelBg to SemanticTravelFg
        "OFFER" -> SemanticOfferBg to SemanticOfferFg
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val shape = if (badgeType == "OTP") RoundedCornerShape(999.dp) else RoundedCornerShape(8.dp)
    Surface(
        color = bg,
        shape = shape,
        modifier = if (onClick != null) {
            Modifier.clip(shape).clickable { onClick() }
        } else Modifier
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (badgeType == "OTP") 12.dp else 8.dp,
                vertical = if (badgeType == "OTP") 5.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showCopyIcon && badgeType == "OTP") {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy",
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showCopyIcon && badgeType != "OTP") {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy",
                    tint = fg,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SwipeableThreadRow(
    thread: ThreadEntity,
    isSelected: Boolean,
    enableSwipe: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeArchive: () -> Unit,
    onSwipeToggleRead: () -> Unit
) {
    val context = LocalContext.current
    val rowContent: @Composable () -> Unit = {
        val rowBg = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        }
        val isUnread = thread.unreadCount > 0
        val hasFreshOtp = !thread.latestOtpCode.isNullOrBlank() &&
            (System.currentTimeMillis() - thread.latestOtpTimestamp) < 24L * 3600_000L

        Surface(
            color = rowBg,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .semantics {
                    contentDescription = "${thread.displayName}, ${if (isUnread) "unread" else "read"}"
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                SenderAvatar(
                    displayName = thread.displayName,
                    category = thread.category,
                    isAlphanumeric = thread.address.any { it.isLetter() },
                    badgeType = if (hasFreshOtp) "OTP" else thread.latestBadgeType,
                    selected = isSelected,
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatPhoneDisplay(thread.displayName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (thread.isPinned) {
                            Icon(
                                Icons.Outlined.PushPin,
                                contentDescription = "Pinned",
                                modifier = Modifier.size(14.dp).padding(end = 2.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (thread.isMuted) {
                            Icon(
                                Icons.Outlined.NotificationsOff,
                                contentDescription = "Muted",
                                modifier = Modifier.size(14.dp).padding(end = 2.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (thread.isStarred) {
                            Icon(
                                Icons.Outlined.Star,
                                contentDescription = "Starred",
                                modifier = Modifier.size(14.dp).padding(end = 2.dp),
                                tint = SemanticBillFg
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = Formatters.formatListTimestamp(thread.lastTimestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (thread.draftText.isNotBlank()) "Draft: ${thread.draftText}" else thread.snippet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (thread.draftText.isNotBlank()) {
                                SemanticDebitFg
                            } else if (isUnread) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (isUnread && thread.draftText.isBlank()) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isUnread) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(if (thread.unreadCount > 9) 24.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (thread.unreadCount > 99) "99+" else thread.unreadCount.toString(),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (hasFreshOtp) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val otp = thread.latestOtpCode!!
                        SmartBadgeChip(
                            text = "Copy OTP  $otp",
                            badgeType = "OTP",
                            showCopyIcon = true,
                            onClick = { copyTextWithToast(context, "OTP", otp) }
                        )
                    } else if (!thread.latestBadgeText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        SmartBadgeChip(
                            text = thread.latestBadgeText,
                            badgeType = thread.latestBadgeType
                        )
                    }
                }
            }
        }
    }

    if (!enableSwipe) {
        rowContent()
        return
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeArchive()
                    false
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSwipeToggleRead()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { it * 0.35f }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.primary
                    SwipeToDismissBoxValue.StartToEnd -> SemanticCreditFg
                    else -> Color.Transparent
                },
                label = "swipeBg"
            )
            val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                Alignment.CenterStart
            } else {
                Alignment.CenterEnd
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color)
                    .padding(horizontal = 24.dp),
                contentAlignment = alignment
            ) {
                if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Icon(Icons.Outlined.Archive, contentDescription = "Archive", tint = Color.White)
                } else if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Icon(
                        if (thread.unreadCount > 0) Icons.Outlined.MarkEmailRead else Icons.Outlined.Drafts,
                        contentDescription = "Toggle read",
                        tint = Color.White
                    )
                }
            }
        },
        content = { rowContent() }
    )
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(20.dp))
            action()
        }
    }
}
