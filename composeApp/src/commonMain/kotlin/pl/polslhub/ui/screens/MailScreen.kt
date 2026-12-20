package pl.polslhub.ui.screens

import pl.polslhub.platform.PlatformBackHandler
import pl.polslhub.ui.components.SkeletonLine
import pl.polslhub.ui.components.SkeletonListRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import pl.polslhub.mail.OUTLOOK_WEB_URL
import pl.polslhub.model.MailMessage
import pl.polslhub.platform.EmbeddedOutlookWebView
import pl.polslhub.platform.OutlookWebViewSession
import pl.polslhub.platform.openOutlookStandaloneWindow
import pl.polslhub.platform.supportsEmbeddedOutlookWebView
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.SubtleSearchField
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

@Composable
fun MailScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onStartOutlookLogin: (String) -> Unit,
    onRefreshMail: () -> Unit,
    onSelectMessage: (MailMessage?) -> Unit,
    onUnreadOnlyChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenOutlookWeb: () -> Unit,
    onOpenMailInBrowser: (String?) -> Unit,
) {
    if (!state.isOutlookLoggedIn) {
        var showGraphSetup by remember { mutableStateOf(false) }
        val embeddedAvailable = !state.isDemoMode &&
            supportsEmbeddedOutlookWebView &&
            !OutlookWebViewSession.isRuntimeInitFailed
        if (embeddedAvailable && !showGraphSetup) {
            MailEmbeddedWebViewPane(
                isWide = isWide,
                contentBottomPadding = contentBottomPadding,
                onOpenOutlookWeb = onOpenOutlookWeb,
                onExternalUrl = { extUrl -> onOpenMailInBrowser(extUrl) },
                onShowGraphSetup = { showGraphSetup = true },
            )
        } else {
            MailNotConnectedView(
                state = state,
                isWide = isWide,
                contentBottomPadding = contentBottomPadding,
                onStartOutlookLogin = onStartOutlookLogin,
                onOpenOutlookWeb = onOpenOutlookWeb,
                fallbackNotice = if (!embeddedAvailable) OutlookWebViewSession.fallbackNotice else null,
                onBackToWebView = if (embeddedAvailable) {
                    { showGraphSetup = false }
                } else {
                    null
                },
            )
        }
        return
    }

    val filteredMessages = remember(state.mailMessages, state.mailUnreadOnlyFilter, state.mailSearchQuery) {
        val query = state.mailSearchQuery.trim().lowercase()
        state.mailMessages.filter { msg ->
            val unreadOk = !state.mailUnreadOnlyFilter || !msg.isRead
            val queryOk = query.isEmpty() ||
                msg.subject.lowercase().contains(query) ||
                msg.senderName.lowercase().contains(query) ||
                msg.senderEmail.lowercase().contains(query) ||
                msg.preview.lowercase().contains(query)
            unreadOk && queryOk
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useSplitLayout = maxWidth >= 840.dp
        PlatformBackHandler(enabled = !useSplitLayout && state.selectedMailMessage != null) {
            onSelectMessage(null)
        }

        if (!useSplitLayout && state.selectedMailMessage != null) {
            MailReaderPane(
                message = state.selectedMailMessage,
                isLoadingBody = state.isLoadingMailBody,
                showBackButton = true,
                contentBottomPadding = contentBottomPadding,
                onBack = { onSelectMessage(null) },
                onOpenInBrowser = { onOpenMailInBrowser(state.selectedMailMessage.webLink) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            )
            return@BoxWithConstraints
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (useSplitLayout) {
                        Modifier
                    } else {
                        Modifier.padding(
                            start = if (isWide) 24.dp else 16.dp,
                            end = if (isWide) 24.dp else 16.dp,
                            top = 12.dp,
                        )
                    },
                ),
            verticalArrangement = if (useSplitLayout) Arrangement.Top else Arrangement.spacedBy(12.dp),
        ) {
            MailConnectedTopBar(
                email = state.outlookEmail,
                unreadCount = state.unreadMailCount,
                unreadOnly = state.mailUnreadOnlyFilter,
                searchQuery = state.mailSearchQuery,
                isRefreshing = state.isRefreshingMail || state.isSyncing,
                isWide = isWide,
                onUnreadOnlyChange = onUnreadOnlyChange,
                onSearchQueryChange = onSearchQueryChange,
                onRefreshMail = onRefreshMail,
                onOpenOutlookWeb = onOpenOutlookWeb,
                modifier = if (useSplitLayout) {
                    Modifier.padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 12.dp)
                } else {
                    Modifier
                },
            )

            if (useSplitLayout) {
                val colors = LocalPolslColors.current
                val activeMessage = state.selectedMailMessage ?: filteredMessages.firstOrNull()
                HairlineDivider()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .width(360.dp)
                            .fillMaxHeight(),
                    ) {
                        if (filteredMessages.isEmpty() && state.mailMessages.isEmpty() && (state.isRefreshingMail || state.isSyncing)) {
                            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                repeat(8) { SkeletonListRow() }
                            }
                        } else if (filteredMessages.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                MailEmptyInboxNotice(
                                    hasAnyMessages = state.mailMessages.isNotEmpty(),
                                    unreadOnly = state.mailUnreadOnlyFilter,
                                    onRefreshMail = onRefreshMail,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
                                ),
                            ) {
                                items(filteredMessages, key = { it.id }) { message ->
                                    MailMessageListRow(
                                        message = message,
                                        selected = message.id == activeMessage?.id,
                                        hairline = true,
                                        onClick = { onSelectMessage(message) },
                                        onOpenInBrowser = { onOpenMailInBrowser(message.webLink) },
                                        isWide = true,
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (activeMessage == null) {
                            EmptyState(
                                icon = Icons.Outlined.Mail,
                                title = "Wybierz wiadomość",
                                message = "Kliknij dowolną wiadomość z listy po lewej, aby przeczytać jej treść.",
                            )
                        } else {
                            MailReaderPane(
                                message = activeMessage,
                                isLoadingBody = state.isLoadingMailBody && state.selectedMailMessage?.id == activeMessage.id,
                                showBackButton = false,
                                flat = true,
                                contentBottomPadding = contentBottomPadding,
                                onBack = {},
                                onOpenInBrowser = { onOpenMailInBrowser(activeMessage.webLink) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            } else {
                if (filteredMessages.isEmpty() && state.mailMessages.isEmpty() && (state.isRefreshingMail || state.isSyncing)) {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        repeat(7) { SkeletonListRow() }
                    }
                } else if (filteredMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = contentBottomPadding.calculateBottomPadding() + 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MailEmptyInboxNotice(
                            hasAnyMessages = state.mailMessages.isNotEmpty(),
                            unreadOnly = state.mailUnreadOnlyFilter,
                            onRefreshMail = onRefreshMail,
                        )
                    }
                } else {
                    MailPhoneInbox(
                        messages = filteredMessages,
                        contentBottomPadding = contentBottomPadding,
                        onSelectMessage = onSelectMessage,
                        onOpenMailInBrowser = onOpenMailInBrowser,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MailEmbeddedWebViewPane(
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onOpenOutlookWeb: () -> Unit,
    onExternalUrl: (String) -> Unit,
    onShowGraphSetup: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val scope = rememberCoroutineScope()
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var backTrigger by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    PlatformBackHandler(enabled = canGoBack) { backTrigger++ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                // Phone: align with the global floating cluster (34dp buttons starting at 12dp).
                top = if (isWide) 10.dp else 12.dp,
                bottom = contentBottomPadding.calculateBottomPadding(),
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isWide) Modifier else Modifier.height(34.dp))
                .padding(
                    start = if (isWide) 24.dp else 12.dp,
                    end = (if (isWide) 24.dp else 12.dp) + LocalCompactTopEndReserve.current,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 6.dp),
        ) {
            if (canGoBack) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Wstecz",
                    onClick = { backTrigger++ },
                    size = 34.dp,
                )
            }
            Text(
                text = "Poczta (@student.polsl.pl)",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "Odśwież pocztę",
                onClick = { reloadTrigger++ },
                isLoading = isLoading,
                size = 34.dp,
            )
            GlassIconButton(
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Otwórz w przeglądarce",
                onClick = onOpenOutlookWeb,
                size = 34.dp,
            )
            GlassIconButton(
                icon = Icons.Outlined.Tune,
                contentDescription = "Konfiguracja Microsoft Graph",
                onClick = onShowGraphSetup,
                size = 34.dp,
            )
            if (OutlookWebViewSession.onClearSession != null) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = "Wyloguj z Outlooka",
                    onClick = { showLogoutConfirm = true },
                    size = 34.dp,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (isWide) 24.dp else 12.dp)
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surfaceCard)
                .border(0.75.dp, colors.borderTop, RoundedCornerShape(18.dp)),
        ) {
            EmbeddedOutlookWebView(
                url = OUTLOOK_WEB_URL,
                reloadTrigger = reloadTrigger,
                backTrigger = backTrigger,
                modifier = Modifier.fillMaxSize(),
                onLoadingChanged = { isLoading = it },
                onCanGoBackChanged = { canGoBack = it },
                onExternalUrl = onExternalUrl,
            )
            if (isLoading) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = colors.accent,
                    trackColor = colors.accent.copy(alpha = 0.14f),
                )
            }
        }
    }

    GlassDialog(
        visible = showLogoutConfirm,
        onDismissRequest = { showLogoutConfirm = false },
        title = "Wylogować z Outlooka?",
        subtitle = "Usunie zapisaną sesję i dane logowania wbudowanego widoku poczty.",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassActionButton(
                text = "Anuluj",
                onClick = { showLogoutConfirm = false },
                modifier = Modifier.weight(1f),
            )
            GlassActionButton(
                text = "Wyloguj",
                icon = Icons.AutoMirrored.Outlined.Logout,
                onClick = {
                    showLogoutConfirm = false
                    scope.launch { OutlookWebViewSession.clear() }
                },
                accent = colors.accentCoral.copy(alpha = if (colors.isLight) 0.18f else 0.28f),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MailNotConnectedView(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onStartOutlookLogin: (String) -> Unit,
    onOpenOutlookWeb: () -> Unit,
    fallbackNotice: String? = null,
    onBackToWebView: (() -> Unit)? = null,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    var clientIdInput by remember { mutableStateOf(state.outlookClientId) }
    var showAdvancedSync by remember(onBackToWebView != null) { mutableStateOf(onBackToWebView != null) }

    LaunchedEffect(state.outlookClientId) {
        if (clientIdInput.isBlank() && state.outlookClientId.isNotBlank()) {
            clientIdInput = state.outlookClientId
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = if (isWide) 24.dp else 16.dp,
                end = if (isWide) 24.dp else 16.dp,
                top = 12.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onBackToWebView != null) {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .then(if (isWide) Modifier else Modifier.height(34.dp))
                    .padding(end = LocalCompactTopEndReserve.current),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassPill(
                    onClick = onBackToWebView,
                    tint = colors.surfaceElevated,
                    strongBorder = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Wróć do poczty",
                        style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        } else if (!isWide) {
            GlassHeader(
                eyebrow = "MICROSOFT 365",
                title = "Poczta",
                subtitle = "@student.polsl.pl",
            )
            Spacer(modifier = Modifier.height(6.dp))
        } else {
            Spacer(modifier = Modifier.height(18.dp))
        }

        GlassGroupCard(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mail,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Poczta studencka",
                        style = MaterialTheme.typography.headlineMedium.copy(color = colors.textPrimary),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "@student.polsl.pl (Microsoft 365 / Outlook)",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Otwórz swoją uczelnianą skrzynkę w osobnym oknie aplikacji lub w domyślnej przeglądarce.",
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            )

            if (!fallbackNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.glassSubtleTint)
                        .border(0.75.dp, colors.divider, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = fallbackNotice,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            GlassActionButton(
                text = "Otwórz Outlook (osobne okno)",
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                onClick = {
                    if (state.isDemoMode) {
                        onOpenOutlookWeb()
                    } else {
                        openOutlookStandaloneWindow(OUTLOOK_WEB_URL) { onOpenOutlookWeb() }
                    }
                },
                accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.34f),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            GlassActionButton(
                text = "Otwórz w przeglądarce",
                icon = Icons.Outlined.Language,
                onClick = onOpenOutlookWeb,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.outlookAdminConsentBlocked) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accentAmber.copy(alpha = if (colors.isLight) 0.14f else 0.18f))
                        .border(1.dp, colors.accentAmber.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(13.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = colors.accentAmber,
                        modifier = Modifier.size(19.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Wymagana zgoda administratora uczelni",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "Dział IT uczelni wymaga zatwierdzenia dostępu aplikacji do Graph API dla kont @student.polsl.pl. Korzystaj z przycisków Outlook powyżej.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .interactiveClick { showAdvancedSync = !showAdvancedSync }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Zaawansowane: natywna synchronizacja (Microsoft Graph)",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (showAdvancedSync) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (showAdvancedSync) "Zwiń" else "Rozwiń",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(visible = showAdvancedSync) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accentAmber.copy(alpha = if (colors.isLight) 0.14f else 0.18f))
                            .border(1.dp, colors.accentAmber.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = colors.accentAmber,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = "Wymaga bezpłatnej rejestracji aplikacji na osobistym koncie Microsoft (konto studenckie PŚ ma zablokowany dostęp do Azure Portal).",
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.divider, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Konfiguracja Client ID (Microsoft Entra):",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        MailSetupBullet(
                            number = "1",
                            text = "Zaloguj się osobistym kontem Microsoft na portal.azure.com → Rejestracje aplikacji → Nowa rejestracja (typ konta: dowolny katalog organizacyjny).",
                        )
                        MailSetupBullet(
                            number = "2",
                            text = "Platforma: Aplikacja mobilna i desktopowa → URI przekierowania: http://localhost (PC) oraz polslhub://outlook-oauth (Android).",
                        )
                        MailSetupBullet(
                            number = "3",
                            text = "Skopiuj Identyfikator aplikacji (klienta) — Client ID i wklej go poniżej.",
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassTextField(
                        value = clientIdInput,
                        onValueChange = { clientIdInput = it },
                        label = "Identyfikator aplikacji (Client ID)",
                        placeholder = "np. 11111111-2222-3333-4444-555555555555",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus(force = true)
                                if (clientIdInput.isNotBlank() && !state.outlookAuthInProgress) {
                                    onStartOutlookLogin(clientIdInput)
                                }
                            },
                        ),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassActionButton(
                        text = "Zaloguj przez Outlook",
                        icon = Icons.AutoMirrored.Outlined.Login,
                        isLoading = state.outlookAuthInProgress,
                        enabled = clientIdInput.isNotBlank(),
                        onClick = { onStartOutlookLogin(clientIdInput) },
                        accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.32f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MailSetupBullet(
    number: String,
    text: String,
) {
    val colors = LocalPolslColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MailConnectedTopBar(
    email: String?,
    unreadCount: Int,
    unreadOnly: Boolean,
    searchQuery: String,
    isRefreshing: Boolean,
    isWide: Boolean,
    onUnreadOnlyChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshMail: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = buildString {
        append(email?.takeIf { it.isNotBlank() } ?: "@student.polsl.pl")
        if (unreadCount > 0) {
            append(" · ")
            append("$unreadCount nieprzeczyt.")
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isWide) {
            LargeTitleHeader(
                eyebrow = "SKRZYNKA",
                title = "Poczta",
                subtitle = if (unreadCount > 0) {
                    "$unreadCount ${unreadLabel(unreadCount)}"
                } else {
                    "Wszystko przeczytane"
                },
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .padding(end = LocalCompactTopEndReserve.current),
            )
        } else {
            LargeTitleHeader(
                eyebrow = "SKRZYNKA",
                title = "Poczta",
                subtitle = subtitle,
                modifier = Modifier.padding(end = LocalCompactTopEndReserve.current),
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SubtleSegmentSwitch(
                            options = listOf(false to "Wszystkie", true to "Nieprzeczytane"),
                            selected = unreadOnly,
                            onSelect = onUnreadOnlyChange,
                        )
                        WideHeaderIconButton(
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Otwórz w przeglądarce",
                            onClick = onOpenOutlookWeb,
                        )
                        WideHeaderIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Odśwież pocztę",
                            onClick = onRefreshMail,
                            isLoading = isRefreshing,
                        )
                    }
                },
            )
        }

        if (isWide) {
            SubtleSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Szukaj w skrzynce (nadawca, temat, treść)...",
            )
        } else {
            SubtleSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Szukaj w poczcie...",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SubtleSegmentSwitch(
                    options = listOf(false to "Wszystkie", true to "Nowe"),
                    selected = unreadOnly,
                    onSelect = onUnreadOnlyChange,
                )
                val colors = LocalPolslColors.current
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .interactiveClick(onClick = onOpenOutlookWeb)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Otwórz w przeglądarce",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "W przeglądarce",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MailReaderPane(
    message: MailMessage,
    isLoadingBody: Boolean,
    showBackButton: Boolean,
    contentBottomPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenInBrowser: () -> Unit,
    modifier: Modifier = Modifier,
    flat: Boolean = showBackButton,
) {
    val colors = LocalPolslColors.current
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .padding(
                top = if (showBackButton) 12.dp else 0.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showBackButton) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = LocalCompactTopEndReserve.current),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassPill(
                    onClick = onBack,
                    tint = colors.surfaceElevated,
                    strongBorder = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Skrzynka",
                        style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                    )
                }
            }
        }

        MailReaderSurface(
            flat = flat,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        when {
                            showBackButton -> PaddingValues(
                                start = 4.dp,
                                end = 4.dp,
                                top = 6.dp,
                                bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
                            )
                            flat -> PaddingValues(
                                start = 28.dp,
                                end = 28.dp,
                                top = 20.dp,
                                bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
                            )
                            else -> PaddingValues(22.dp)
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!message.isRead) {
                                GlassBadge(
                                    text = "Nieprzeczytana",
                                    backgroundColor = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.24f),
                                    textColor = colors.accent,
                                )
                            }
                            if (message.hasAttachments) {
                                GlassBadge(
                                    text = "Załącznik",
                                    icon = Icons.Outlined.AttachFile,
                                )
                            }
                        }
                        if (!message.isRead || message.hasAttachments) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            text = message.subject,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = colors.textPrimary,
                                fontWeight = if (showBackButton) FontWeight.ExtraBold else null,
                                fontSize = if (showBackButton) 24.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                                lineHeight = if (showBackButton) 30.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (flat) {
                                Modifier
                            } else {
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.glassSubtleTint)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (flat) {
                        MailAvatar(message.senderName, 40.dp, !message.isRead)
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (message.senderEmail.isNotBlank()) {
                            Text(
                                text = message.senderEmail,
                                style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = DateTimeFormatters.formatShortDateTime(message.receivedEpochMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                HairlineDivider()

                if (isLoadingBody) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SkeletonLine(height = 13.dp)
                        SkeletonLine(height = 13.dp, modifier = Modifier.fillMaxWidth(0.92f))
                        SkeletonLine(height = 13.dp, modifier = Modifier.fillMaxWidth(0.85f))
                        SkeletonLine(height = 13.dp, modifier = Modifier.fillMaxWidth(0.6f))
                        Spacer(modifier = Modifier.height(6.dp))
                        SkeletonLine(height = 13.dp, modifier = Modifier.fillMaxWidth(0.95f))
                        SkeletonLine(height = 13.dp, modifier = Modifier.fillMaxWidth(0.4f))
                    }
                } else {
                    val bodyDisplay = message.bodyText?.takeIf { it.isNotBlank() }
                        ?: message.preview.ifBlank { "(Brak treści tekstowej wiadomości)" }
                    Text(
                        text = bodyDisplay,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = colors.textPrimary,
                            lineHeight = 22.sp,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    GlassActionButton(
                        text = "Otwórz w Outlooku",
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        onClick = onOpenInBrowser,
                        accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.30f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MailEmptyInboxNotice(
    hasAnyMessages: Boolean,
    unreadOnly: Boolean,
    onRefreshMail: () -> Unit,
) {
    EmptyState(
        icon = if (unreadOnly) Icons.Outlined.MarkEmailRead else Icons.Outlined.Mail,
        title = when {
            unreadOnly && hasAnyMessages -> "Brak nieprzeczytanych wiadomości"
            hasAnyMessages -> "Brak wyników wyszukiwania"
            else -> "Skrzynka odbiorcza jest pusta"
        },
        message = when {
            unreadOnly && hasAnyMessages -> "Wszystkie pobrane wiadomości zostały już przeczytane."
            hasAnyMessages -> "Spróbuj zmienić frazę wyszukiwania."
            else -> "Odśwież pocztę, aby pobrać najnowsze wiadomości z @student.polsl.pl."
        },
        actionLabel = if (!hasAnyMessages) "Odśwież pocztę" else null,
        onAction = if (!hasAnyMessages) onRefreshMail else null,
    )
}
