package org.softeg.slartus.forpdaplus

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.softeg.slartus.forpdaplus.forum.data.AssetsForumDataSource
import org.softeg.slartus.forpdaplus.forum.data.ForumRepositoryImpl
import org.softeg.slartus.forpdaplus.forum.data.LocalForumDataSource
import org.softeg.slartus.forpdaplus.forum.data.db.ForumDao
import org.softeg.slartus.forpdaplus.forum.data.db.ForumEntity
import org.softeg.slartus.forpdaplus.forum.data.db.mapToDb
import ru.softeg.slartus.forum.api.ForumItem
import ru.softeg.slartus.forum.api.ForumService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class ForumLoadingTest {
    @Test
    fun cachedForumDoesNotRequestRemoteDataUntilExplicitRefresh() = runBlocking {
        val cached = ForumItem("1", "Cached", "", false, true, null, null)
        val refreshed = cached.copy(title = "Updated")
        val dao = object : ForumDao() {
            private var items = listOf(cached.mapToDb())
            override suspend fun getAll() = items
            override suspend fun insertAll(vararg items: ForumEntity) {
                this.items += items.toList()
            }
            override suspend fun deleteAll() {
                items = emptyList()
            }
        }
        val started = CompletableDeferred<Unit>()
        val response = CompletableDeferred<List<ForumItem>>()
        var calls = 0
        val service = object : ForumService {
            override suspend fun getGithubForum(): List<ForumItem> {
                calls++
                started.complete(Unit)
                return response.await()
            }
            override suspend fun getSlartusForum(): List<ForumItem> = error("Unexpected fallback")
            override suspend fun markAsRead(forumId: String) = Unit
            override fun getForumUrl(forumId: String?): String = ""
        }
        val repository = ForumRepositoryImpl(service, LocalForumDataSource(dao),
            AssetsForumDataSource(RuntimeEnvironment.getApplication()))
        withTimeout(5_000) { repository.load() }
        assertEquals(listOf(cached), repository.forum.first())
        assertEquals(0, calls)
        val firstLoad = async { repository.load(force = true) }
        withTimeout(5_000) { started.await() }
        assertEquals(listOf(cached), repository.forum.first())
        val concurrentLoad = async { repository.load() }
        response.complete(listOf(refreshed))
        firstLoad.await()
        concurrentLoad.await()
        assertEquals(1, calls)
        assertEquals(listOf(refreshed), repository.forum.first())
        repository.load(force = true)
        assertEquals(2, calls)
    }
}
