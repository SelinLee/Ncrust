package com.takahashirinta.ncrust.library

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 写入按序执行；每次意图有独立身份，旧响应不能确认新操作。 */
/** [currentSession] 是账号代次提供者；credential 只作为请求载荷，不再承担身份判据。 */
internal class PendingLikeWrites(
    initial: Map<Long, Boolean> = emptyMap(),
    private val currentSession: () -> Int = { 0 },
) {
    data class Intent(val songId: Long, val desired: Boolean, val revision: Long,
        val credential: String, val accountEpoch: Int = 0)

    private val lock = Any()
    private val writer = Mutex()
    private var revision = 0L
    private val pending = run {
        val restoredEpoch = currentSession()
        initial.mapValuesTo(linkedMapOf<Long, Intent>()) { (id, desired) ->
            Intent(id, desired, revision, "", restoredEpoch)
        }
    }

    fun snapshot(): Map<Long, Boolean> = synchronized(lock) {
        pending.mapValues { it.value.desired }
    }

    /** 云端合并只能看请求账号的意图；持久化仍使用包含所有账号的 [snapshot]。 */
    fun snapshotForSession(accountEpoch: Int): Map<Long, Boolean> = synchronized(lock) {
        pending.filterValues { it.accountEpoch == accountEpoch }.mapValues { it.value.desired }
    }

    fun revision(): Long = synchronized(lock) { revision }

    /** 没有网络副作用的本地变更（例如专辑订阅）也必须使早先的云端快照失效。 */
    fun noteLocalMutation(): Unit = synchronized(lock) {
        revision++
    }

    fun applySnapshotIfUnchanged(
        expected: Long,
        expectedSession: Int = currentSession(),
        apply: (Map<Long, Boolean>) -> Unit
    ): Boolean = synchronized(lock) {
        if (revision != expected || expectedSession != currentSession()) false else {
            apply(snapshotForSession(expectedSession))
            true
        }
    }

    fun record(songId: Long, desired: Boolean, credential: String,
        accountEpoch: Int = currentSession()): Intent = synchronized(lock) {
        Intent(songId, desired, ++revision, credential, accountEpoch).also { pending[songId] = it }
    }

    fun retry(songId: Long, desired: Boolean, credential: String,
        accountEpoch: Int = currentSession()): Intent? = synchronized(lock) {
        val session = currentSession()
        val existing = pending[songId]
        if (accountEpoch != session || existing == null || existing.desired != desired ||
            existing.accountEpoch != session) {
            null
        } else {
            record(songId, desired, credential, session)
        }
    }

    suspend fun submit(
        intent: Intent,
        currentCredential: () -> String,
        write: suspend (Intent) -> Boolean,
        verify: suspend (Intent) -> Boolean
    ): Boolean = writer.withLock {
        fun current() = synchronized(lock) { pending[intent.songId] == intent } &&
            intent.accountEpoch == currentSession()

        // 轮换 cookie 不改变 accountEpoch；请求拿最新凭据，身份、revision 和读回
        // 校验仍属于原 intent，不允许另一个方向或另一个账号的结果来清理它。
        val request = intent.copy(credential = currentCredential())
        if (!current() || !write(request) || !current()) return@withLock false
        if (!verify(request)) return@withLock false
        synchronized(lock) {
            if (!current()) false else {
                pending.remove(intent.songId)
                revision++
                true
            }
        }
    }
}

/** 待确认收藏仍显示为本地意图；读取延迟不能抹掉待同步项或恢复待取消项。 */
internal fun mergePendingLikeIds(cloud: List<Long>, pending: Map<Long, Boolean>): List<Long> =
    (pending.filterValues { it }.keys + cloud).distinct().filter { pending[it] != false }
