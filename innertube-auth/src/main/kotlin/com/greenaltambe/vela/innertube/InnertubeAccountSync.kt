package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.SubscriptionRepository
import com.greenaltambe.vela.data.db.VelaDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

class InnertubeAccountSync(
    private val accounts: AccountManager,
    private val governors: GovernorRegistry,
    private val db: VelaDatabase,
    private val transport: AuthTransport = OkHttpAuthTransport(),
    private val web: WebClient = WebClient.bundled(),
    private val clock: Clock = Clock.System,
    private val base: String = "https://www.youtube.com/youtubei/v1",
    /** The chosen profile per account (null = never a non-default one). */
    private val profiles: com.greenaltambe.vela.auth.ProfileStore? = null,
    /** Changes not yet sent: a channel waiting to be unsubscribed is not brought back. */
    private val pending: PendingWrites = DbPendingWrites(db),
) : AccountSync {
    override suspend fun pullSubscriptions(removeMissing: Boolean, beforeRemoving: suspend () -> Unit): SyncResult {
        val account = accounts.active.value
        if (!account.isSignedIn) return SyncResult(0, 0, "No signed-in account.")
        val jar = accounts.cookies(account.id) ?: return SyncResult(0, 0, "Credentials are missing; sign in again.")
        val remote = try {
            val session = AuthSession(jar, governors.forAccount(account.id), transport, clock, onCookiesChanged = { accounts.saveCookies(account.id, it) }, pageId = { profiles?.pageId(account.id) })
            withContext(Dispatchers.IO) { InnertubeClient(session, web, base).subscriptionList() }
        } catch (e: AuthFailure.LoggedOut) {
            accounts.setAuthState(account.id, AuthState.NEEDS_RELOGIN); return SyncResult(0, 0, "Signed out; sign in again.")
        } catch (e: GovernorDenied) {
            return SyncResult(0, 0, e.message ?: "Account traffic is paused.")
        } catch (e: Exception) {
            return SyncResult(0, 0, Redaction.redact(e.message ?: e.javaClass.simpleName))
        }
        val listed = remote.channels
        if (listed.isEmpty()) return SyncResult(0, 0, "The account returned no subscriptions; local data was kept.")
        val repo = SubscriptionRepository(db, account.id)
        val now = clock.now()
        var added = 0
        db.transaction {
            val leaving = pending.unsubscribing(account.id)
            for (c in listed) if (c.channelId !in leaving && !repo.isSubscribed(c.channelId)) { repo.subscribe(c.channelId, c.title, c.avatarUrl, now); added++ }
            // The bell as set on YouTube (the subscriptions page shows it), except where a change made here is still waiting to be sent.
            val bellsWaiting = pending.bellsPending(account.id)
            val levels = repo.notifyLevels()
            for (c in listed) {
                val bell = c.bell ?: continue
                if (c.channelId in bellsWaiting || c.channelId in leaving || !repo.isSubscribed(c.channelId)) continue
                if ((levels[c.channelId] ?: com.greenaltambe.vela.data.NotifyLevel.PERSONALIZED) != bell) repo.setNotifyLevel(c.channelId, bell)
            }
        }
        val had = listed.size - added
        if (!removeMissing) return SyncResult(added, had)
        if (!remote.complete) return SyncResult(added, had, note = "Nothing was removed: the list from YouTube was not read to its end.")
        val there = listed.mapTo(HashSet()) { it.channelId }
        val waiting = pending.all().filter { it.accountId == account.id && it.key.startsWith(PendingWrite.SUBSCRIPTION) }.mapTo(HashSet()) { it.key.removePrefix(PendingWrite.SUBSCRIPTION) }
        val local = repo.all()
        // Only real channel ids can be compared; one just subscribed may not be in YouTube's list yet.
        val gone = local.filter { it.channelId.startsWith("UC") && it.channelId !in there && it.channelId !in waiting && now - it.subscribedAt >= JUST_SUBSCRIBED }
        if (gone.isEmpty()) return SyncResult(added, had)
        if (gone.size > MANY && gone.size * 2 > local.size) {
            return SyncResult(added, had, note = "Nothing was removed: it would take away ${gone.size} of ${local.size} channels, which looks like a list that did not load.")
        }
        try { beforeRemoving() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            return SyncResult(added, had, note = "Nothing was removed: the safety backup could not be made first.")
        }
        db.transaction { gone.forEach { repo.unsubscribe(it.channelId) } }
        return SyncResult(added, had, removed = gone.size)
    }

    private companion object {
        val JUST_SUBSCRIBED = 10.minutes
        const val MANY = 10
    }
}
