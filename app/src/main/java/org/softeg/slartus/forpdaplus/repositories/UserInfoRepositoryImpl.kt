package org.softeg.slartus.forpdaplus.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.softeg.slartus.forpdaplus.App
import org.softeg.slartus.forpdaplus.R
import org.softeg.slartus.forpdaplus.core.entities.MentionsCount
import org.softeg.slartus.forpdaplus.core.entities.UserInfo
import org.softeg.slartus.forpdaplus.core.interfaces.Parser
import org.softeg.slartus.forpdaplus.core.repositories.UserInfoRepository
import org.softeg.slartus.forpdaplus.core_lib.coroutines.AppIOScope
import org.softeg.slartus.forpdaplus.domain_qms.parsers.MentionsCountParser
import org.softeg.slartus.forpdaplus.domain_qms.parsers.QmsCountParser
import ru.slartus.http.Http
import ru.slartus.http.PersistentCookieStore
import ru.softeg.slartus.qms.api.models.QmsCount
import ru.softeg.slartus.qms.api.repositories.QmsCountRepository

class UserInfoRepositoryImpl(
    cookieStore: PersistentCookieStore,
    private val qmsCountParser: Parser<QmsCount>,
    private val mentionsCountParser: Parser<MentionsCount>,
) : UserInfoRepository {
    private object Holder {
        val INSTANCE = UserInfoRepositoryImpl(Http.instance.cookieStore, QmsCountParser(), MentionsCountParser())
    }

    private val _userInfo =
        MutableStateFlow(UserInfo(name = App.getInstance().getString(R.string.guest)))
    override val userInfo: Flow<UserInfo>
        get() = _userInfo

    override suspend fun isLogined(): Boolean {
        return _userInfo.value.logined
    }

    init {
        App.getInstance().addToDisposable(
            cookieStore
                .memberId
                .subscribe { memberId ->
                    _userInfo.update { current ->
                        if (memberId == "deleted" || memberId.isNullOrEmpty() || memberId == "0")
                            UserInfo(name = App.getInstance().getString(R.string.guest))
                        else current.copy(id = memberId, logined = true)
                    }
                })
        AppIOScope().launch {
            qmsCountParser.data
                .distinctUntilChanged()
                .collect { item ->
                    item.count?.let(::setQmsCount)
                }
        }
        AppIOScope().launch {
            mentionsCountParser.data
                .distinctUntilChanged()
                .collect { item ->
                    item.count?.let(::setMentionsCount)
                }
        }
    }

    fun getLogined() = _userInfo.value.logined

    fun getId() = _userInfo.value.id

    fun getName() = _userInfo.value.name

    fun getQmsCount() = _userInfo.value.qmsCount

    fun setMentionsCount(value: Int?) {
        _userInfo.update { it.copy(mentionsCount = value) }
    }

    override fun setQmsCount(value: Int?) {
        _userInfo.update { it.copy(qmsCount = value) }
    }

    fun setName(value: String) {
        _userInfo.update { it.copy(name = value) }
    }

    fun setLoggedIn(id: String, name: String) {
        _userInfo.update { it.copy(id = id, name = name, logined = true) }
    }

    fun clear() {
        _userInfo.value = UserInfo(name = App.getInstance().getString(R.string.guest))
    }

    companion object {
        const val TAG = "UserInfoRepository"

        @JvmStatic
        @Deprecated("use hilt interface UserInfoRepository")
        val instance by lazy { Holder.INSTANCE }
    }
}

internal fun Flow<UserInfo>.loginChanges(): Flow<String> =
    map { if (it.logined) it.id.takeIf(String::isNotEmpty) else null }
        .distinctUntilChanged()
        .drop(1)
        .filterNotNull()

