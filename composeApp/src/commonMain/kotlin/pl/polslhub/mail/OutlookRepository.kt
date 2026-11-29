package pl.polslhub.mail

import app.cash.sqldelight.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import pl.polslhub.db.Mail_message
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.model.MailMessage
import pl.polslhub.model.SyncResult
import pl.polslhub.platform.OAuth2CallbackResult
import kotlin.coroutines.CoroutineContext

/**
 * Offline-first repository for `@student.polsl.pl` Microsoft 365 / Outlook mail.
 *
 * Manages PKCE OAuth 2.0 state via [OutlookAuthClient], fetches read-only inbox & message
 * details via [OutlookGraphClient], and caches messages in SQLDelight `mail_message`.
 */
class OutlookRepository(
    private val database: PolslHubDatabase,
    private val authClient: OutlookAuthClient,
    private val graphClient: OutlookGraphClient,
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val queryContext: CoroutineContext = Dispatchers.IO,
) {
    private val mailQueries get() = database.mailQueries

    // ---------------------------------------------------------------------
    // Reactive & offline SQLite queries
    // ---------------------------------------------------------------------

    fun observeInboxMessages(folder: String = FOLDER_INBOX): Flow<List<MailMessage>> =
        mailQueries.selectMessagesByFolder(folder).observeList(queryContext) { it.toDomain() }

    fun observeUnreadCount(folder: String = FOLDER_INBOX): Flow<Long> =
        mailQueries.selectUnreadCount(folder).observeOne(queryContext)

    fun getInboxMessages(folder: String = FOLDER_INBOX): List<MailMessage> =
        mailQueries.selectMessagesByFolder(folder).executeAsList().map { it.toDomain() }

    fun getMessageById(id: String): MailMessage? =
        mailQueries.selectMessageById(id).executeAsOneOrNull()?.toDomain()

    // ---------------------------------------------------------------------
    // Auth & account metadata
    // ---------------------------------------------------------------------

    suspend fun getClientId(): String? = authClient.getClientId()

    suspend fun setClientId(clientId: String) = authClient.setClientId(clientId)

    suspend fun isLoggedIn(): Boolean = authClient.isLoggedIn()

    suspend fun getAccountEmail(): String? = authClient.getAccountEmail()

    suspend fun getAccountName(): String? = authClient.getAccountName()

    fun buildAuthorizeUrl(
        clientId: String,
        redirectUri: String,
        codeChallenge: String,
        state: String,
        loginHint: String? = null,
    ): String = authClient.buildAuthorizeUrl(
        clientId = clientId,
        redirectUri = redirectUri,
        codeChallenge = codeChallenge,
        state = state,
        loginHint = loginHint,
    )

    fun extractAuthorizationCode(
        result: OAuth2CallbackResult,
        expectedState: String? = null,
    ): String = authClient.extractAuthorizationCode(result, expectedState)

    /**
     * Completes PKCE OAuth 2.0 login: exchanges [code] for tokens, fetches `/me` profile,
     * saves account email/name in `SecretStore`, and runs the initial [syncInbox].
     *
     * Throws [OutlookAdminConsentRequiredException] if Entra ID indicates tenant admin consent is required.
     */
    suspend fun completeOAuthLogin(
        clientId: String,
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): SyncResult {
        val tokenSet = authClient.exchangeCodeForTokens(
            clientId = clientId,
            code = code,
            redirectUri = redirectUri,
            codeVerifier = codeVerifier,
        )
        val profile = graphClient.getMe(tokenSet.accessToken)
        authClient.saveAccountInfo(
            email = profile.resolvedEmail(),
            name = profile.displayName,
        )
        return syncInbox()
    }

    /**
     * Fetches the latest [top] inbox messages from Microsoft Graph, refreshing the token once
     * on 401, and persists them transactionally while preserving already-cached `body_text`.
     */
    suspend fun syncInbox(top: Int = DEFAULT_INBOX_TOP): SyncResult {
        if (!authClient.isLoggedIn()) {
            return SyncResult.AuthRequired(
                provider = PROVIDER_OUTLOOK,
                reason = "Zaloguj się do poczty @student.polsl.pl.",
            )
        }

        return try {
            val messages = executeWithTokenRefresh { token ->
                graphClient.listInboxMessages(token, top = top)
            }
            val fetchedAt = clockMillis()

            mailQueries.transaction {
                val existingBodies = mailQueries.selectMessagesByFolder(FOLDER_INBOX)
                    .executeAsList()
                    .associate { it.id to it.body_text }

                mailQueries.deleteMessagesByFolder(FOLDER_INBOX)
                for (msg in messages) {
                    mailQueries.upsertMailMessage(
                        id = msg.id,
                        folder = FOLDER_INBOX,
                        subject = msg.subject,
                        sender_name = msg.senderName,
                        sender_email = msg.senderEmail,
                        preview = msg.preview,
                        body_text = existingBodies[msg.id],
                        received_epoch_ms = msg.receivedEpochMs,
                        is_read = if (msg.isRead) 1L else 0L,
                        has_attachments = if (msg.hasAttachments) 1L else 0L,
                        web_link = msg.webLink,
                        importance = msg.importance,
                        fetched_at = fetchedAt,
                    )
                }
            }

            SyncResult.Success(
                syncedAtEpochMs = fetchedAt,
                itemsUpdated = messages.size,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutlookAdminConsentRequiredException) {
            SyncResult.AuthRequired(
                provider = PROVIDER_OUTLOOK_ADMIN_CONSENT,
                reason = e.details,
            )
        } catch (e: OutlookAuthExpiredException) {
            SyncResult.AuthRequired(
                provider = PROVIDER_OUTLOOK,
                reason = e.message ?: "Sesja Outlook wygasła. Zaloguj się ponownie.",
            )
        } catch (e: OutlookApiException) {
            SyncResult.Error(
                message = e.message ?: "Nie udało się pobrać poczty z Microsoft Graph.",
                isNetworkOrServerError = e.httpStatus == null || e.httpStatus >= 500,
            )
        } catch (e: Throwable) {
            SyncResult.Error(
                message = e.message ?: "Błąd synchronizacji poczty.",
                isNetworkOrServerError = true,
            )
        }
    }

    /**
     * Loads the full plain-text body for [messageId] from Microsoft Graph if not already cached
     * locally (`bodyText == null`), saves it to `mail_message` for offline reading, and returns
     * the updated [MailMessage].
     */
    suspend fun fetchMessageBody(messageId: String): Result<MailMessage> {
        val cleanId = messageId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(OutlookApiException("Brak identyfikatora wiadomości."))
        }

        val cached = getMessageById(cleanId)
        if (cached != null && cached.bodyText != null) {
            return Result.success(cached)
        }

        return try {
            val fullMsg = executeWithTokenRefresh { token ->
                graphClient.getMessageBody(token, cleanId)
            }
            val fetchedAt = clockMillis()
            val bodyText = fullMsg.bodyText.orEmpty()

            if (cached != null) {
                mailQueries.updateMessageBody(
                    body_text = bodyText,
                    fetched_at = fetchedAt,
                    id = cleanId,
                )
            } else {
                mailQueries.upsertMailMessage(
                    id = fullMsg.id,
                    folder = FOLDER_INBOX,
                    subject = fullMsg.subject,
                    sender_name = fullMsg.senderName,
                    sender_email = fullMsg.senderEmail,
                    preview = fullMsg.preview,
                    body_text = bodyText,
                    received_epoch_ms = fullMsg.receivedEpochMs,
                    is_read = if (fullMsg.isRead) 1L else 0L,
                    has_attachments = if (fullMsg.hasAttachments) 1L else 0L,
                    web_link = fullMsg.webLink,
                    importance = fullMsg.importance,
                    fetched_at = fetchedAt,
                )
            }

            val updated = getMessageById(cleanId) ?: MailMessage(
                id = fullMsg.id,
                folder = FOLDER_INBOX,
                subject = fullMsg.subject,
                senderName = fullMsg.senderName,
                senderEmail = fullMsg.senderEmail,
                preview = fullMsg.preview,
                bodyText = bodyText,
                receivedEpochMs = fullMsg.receivedEpochMs,
                isRead = fullMsg.isRead,
                hasAttachments = fullMsg.hasAttachments,
                webLink = fullMsg.webLink,
                importance = fullMsg.importance,
                fetchedAtEpochMs = fetchedAt,
            )
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun logout(clearClientId: Boolean = false) {
        authClient.logout(clearClientId = clearClientId)
        mailQueries.deleteAllMessages()
    }

    private suspend fun <T> executeWithTokenRefresh(block: suspend (accessToken: String) -> T): T {
        val token = authClient.getValidAccessToken()
        return try {
            block(token)
        } catch (_: OutlookAuthExpiredException) {
            val refreshed = authClient.refreshAccessToken()
            block(refreshed)
        }
    }

    private fun Mail_message.toDomain(): MailMessage = MailMessage(
        id = id,
        folder = folder,
        subject = subject,
        senderName = sender_name,
        senderEmail = sender_email,
        preview = preview,
        bodyText = body_text,
        receivedEpochMs = received_epoch_ms,
        isRead = is_read != 0L,
        hasAttachments = has_attachments != 0L,
        webLink = web_link,
        importance = importance,
        fetchedAtEpochMs = fetched_at,
    )

    private fun <T : Any, R> Query<T>.observeList(
        context: CoroutineContext,
        mapper: (T) -> R,
    ): Flow<List<R>> = callbackFlow {
        val listener = Query.Listener { trySend(Unit) }
        addListener(listener)
        trySend(Unit)
        awaitClose { removeListener(listener) }
    }.conflate().map {
        withContext(context) { executeAsList().map(mapper) }
    }

    private fun <T : Any> Query<T>.observeOne(
        context: CoroutineContext,
    ): Flow<T> = callbackFlow {
        val listener = Query.Listener { trySend(Unit) }
        addListener(listener)
        trySend(Unit)
        awaitClose { removeListener(listener) }
    }.conflate().map {
        withContext(context) { executeAsOne() }
    }

    companion object {
        const val FOLDER_INBOX: String = "inbox"
        const val DEFAULT_INBOX_TOP: Int = 40
        const val PROVIDER_OUTLOOK: String = "outlook"
        const val PROVIDER_OUTLOOK_ADMIN_CONSENT: String = "outlook_admin_consent"
        const val OUTLOOK_WEB_URL: String = pl.polslhub.mail.OUTLOOK_WEB_URL
    }
}
