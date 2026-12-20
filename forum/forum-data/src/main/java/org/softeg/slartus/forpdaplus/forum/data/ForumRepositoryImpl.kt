package org.softeg.slartus.forpdaplus.forum.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.softeg.slartus.forum.api.ForumItem
import ru.softeg.slartus.forum.api.ForumRepository
import ru.softeg.slartus.forum.api.ForumService
import javax.inject.Inject

class ForumRepositoryImpl @Inject constructor(
    private val forumService: ForumService,
    private val forumTable: LocalForumDataSource,
    private val assetsForumDataSource: AssetsForumDataSource
) : ForumRepository {

    private val _forum = MutableStateFlow<List<ForumItem>>(emptyList())
    override val forum
        get() = _forum.asStateFlow()

    private val loadMutex = Mutex()
    private var initialized = false

    override suspend fun load(force: Boolean) = loadMutex.withLock {
        if (_forum.value.isEmpty()) {
            _forum.value = forumTable.getAll().ifEmpty { assetsForumDataSource.getAll() }
        }
        if (initialized && !force) return@withLock

        val forums = fetch(forumService::getGithubForum).ifEmpty {
            fetch(forumService::getSlartusForum)
        }
        if (forums.isNotEmpty()) {
            forumTable.merge(forums)
            _forum.value = forumTable.getAll()
        }
        initialized = true
    }

    private suspend fun fetch(source: suspend () -> List<ForumItem>): List<ForumItem> = try {
        source()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (ex: Exception) {
        ex.printStackTrace()
        emptyList()
    }

    override suspend fun markAsRead(forumId: String) {
        forumService.markAsRead(forumId)
    }

    override fun getForumUrl(forumId: String?): String {
        return forumService.getForumUrl(forumId)
    }

}

fun <T> List<T>?.getNullIfEmpty(): List<T>? {
    return if (this?.isEmpty() == true) null else this
}