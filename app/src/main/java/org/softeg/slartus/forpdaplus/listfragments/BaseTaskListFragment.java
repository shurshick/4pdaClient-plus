package org.softeg.slartus.forpdaplus.listfragments;


import android.os.AsyncTask;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Filterable;
import android.widget.Toast;

import org.softeg.slartus.forpdaapi.IListItem;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.BuildConfig;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.prefs.Preferences;

import java.util.ArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import io.paperdb.Paper;

/**
 * Created by slartus on 19.02.14.
 */
public abstract class BaseTaskListFragment extends BaseListFragment {

    private static final Executor CACHE_EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Executor CACHE_WRITER = Executors.newSingleThreadExecutor();
    private final Object loadLock = new Object();
    private Boolean pendingCacheRefresh;

    protected ArrayList<? extends IListItem> mLoadResultList;
    protected ArrayList<IListItem> mCacheList = new ArrayList<>();

    public BaseTaskListFragment() {
        super();
    }

    public void filter(CharSequence text) {
        if (getAdapter() instanceof Filterable) {
            ((Filterable) getAdapter()).getFilter().filter(text);
        }
    }

    public void loadCache() {
        mCacheList = new ArrayList<>();
        mCacheList.addAll(
                Paper.book().read(getCacheKey(), new ArrayList<>())
        );
    }

    protected String getCacheKey() {
        return getListName();
    }

    public void saveCache() {
        ArrayList<IListItem> snapshot = new ArrayList<>(getMData());
        String key = getCacheKey();
        CACHE_WRITER.execute(() -> {
            try {
                Paper.book().write(key, snapshot);
            } catch (Exception ex) {
                timber.log.Timber.tag("ListCache").e("Cache write failed for %s: %s", key, ex.toString());
            }
        });
    }

    public void trySaveCache() {
        try {
            saveCache();
        } catch (Throwable e) {
            AppLog.toastE(getContext(), e);
        }
    }

    /*
    Поддерживает ли загрузку состояния
     */
    protected Boolean isSavedInstanceStateEnabled() {
        return false;
    }


    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        // если не поддерживает загрузку состояния, то грузим по новой
        if (!isSavedInstanceStateEnabled() || savedInstanceState == null) {
            mCacheTask = new LoadCacheTask(this);
            mCacheTask.executeOnExecutor(CACHE_EXECUTOR);
        }

    }

    @Override
    public void onDestroyView() {

        if (mCacheTask != null)
            mCacheTask.cancel(false);
        if (mTask != null)
            mTask.cancelLoading(null);
        mTask = null;
        mCacheTask = null;
        pendingCacheRefresh = null;
        super.onDestroyView();
    }

    private Task mTask = null;
    private LoadCacheTask mCacheTask = null;


    public void startLoad() {

        if (mTask != null)
            return;
        startTask(true, getMData().isEmpty());
    }

    public void refreshIfIdle() {
        if (mCacheTask != null) {
            pendingCacheRefresh = true;
        } else if (mTask == null) {
            startLoad();
        }
    }

    protected Task createTask(Boolean isRefresh) {
        return new Task(this, isRefresh);
    }


    public void loadData(final boolean isRefresh) {

        saveListViewScrollPosition();
        if (mCacheTask != null) {
            pendingCacheRefresh = isRefresh;
            return;
        }
        if (mTask != null && mTask.getStatus() != AsyncTask.Status.FINISHED) {
            mTask.cancelLoading(isRefresh);
        } else startTask(isRefresh);
    }

    private void startTask(boolean refresh) {
        startTask(refresh, true);
    }

    private void startTask(boolean refresh, boolean showProgress) {
        if (getView() == null || !isAdded()) return;
        if (needLogin()) {
            Client.getInstance().checkLoginByCookies();
            if (!Client.getInstance().getLogined()) {
                setLoading(false);
                Client.getInstance().showLoginForm(getContext());
                return;
            }
        }
        mTask = createTask(refresh);
        mTask.showProgress = showProgress;
        mTask.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    protected abstract boolean inBackground(boolean isRefresh) throws Throwable;

    protected abstract void deliveryResult(boolean isRefresh);

    private void beforeDeliveryResult() {
        saveListViewScrollPosition();
    }

    protected void afterDeliveryResult() {
        setCount();
        setListShown(true);
        getAdapter().notifyDataSetChanged();
        setEmptyText(App.getContext().getString(R.string.no_data));
        trySaveCache();

        restoreListViewScrollPosition();
    }

    protected void onFailureResult() {

    }

    protected Boolean isCancelled() {
        return mTask == null || mTask.isCancelled();
    }


    public static class Task extends AsyncTask<Boolean, Void, Boolean> {
        protected final java.lang.ref.WeakReference<BaseTaskListFragment> owner;
        final Boolean mRefresh;
        private final long queuedAt = SystemClock.elapsedRealtime();
        private boolean showProgress = true;
        private Boolean pendingRefresh;
        Throwable mEx;

        Task(BaseTaskListFragment fragment, Boolean refresh) {
            owner = new java.lang.ref.WeakReference<>(fragment);
            mRefresh = refresh;
        }

        @Override
        protected void onPreExecute() {
            BaseTaskListFragment fragment = owner.get();
            if (fragment != null) fragment.setLoading(showProgress);
        }

        void cancelLoading(Boolean refresh) {
            pendingRefresh = refresh;
            cancel(false);
        }

        @Override
        protected Boolean doInBackground(Boolean[] params) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment == null || isCancelled()) return false;
            try {
                synchronized (fragment.loadLock) {
                    if (isCancelled()) return false;
                    long started = SystemClock.elapsedRealtime();
                    boolean result = load(fragment);
                    if (BuildConfig.DEBUG) timber.log.Timber.tag("ListLoad").d("%s queue=%dms load=%dms",
                            fragment.getListName(), started - queuedAt, SystemClock.elapsedRealtime() - started);
                    return result;
                }
            } catch (Throwable ex) {
                mEx = ex;
                return false;
            }
        }

        protected boolean load(BaseTaskListFragment fragment) throws Throwable {
            return fragment.inBackground(mRefresh);
        }

        @Override
        protected void onPostExecute(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment == null || fragment.getView() == null || !fragment.isAdded() || isCancelled() || fragment.mTask != this) return;
            fragment.mTask = null;
            try {
                if (result) {
                    fragment.beforeDeliveryResult();
                    fragment.deliveryResult(mRefresh);
                    fragment.afterDeliveryResult();
                }
            } catch (Throwable error) {
                mEx = error;
            } finally {
                fragment.setLoading(false);
            }
            if (mEx != null) {
                if (!showProgress && !fragment.getMData().isEmpty()
                        && !(mEx instanceof ru.softeg.slartus.common.api.exceptions.CheckHumanityException)) {
                    Toast.makeText(fragment.requireContext(), R.string.list_refresh_failed, Toast.LENGTH_SHORT).show();
                } else AppLog.e(fragment.requireContext(), mEx, () -> {
                    BaseTaskListFragment current = owner.get();
                    if (current != null && current.isAdded() && current.getView() != null) current.loadData(mRefresh);
                });
            }
            else if (!result) fragment.onFailureResult();
        }

        @Override
        protected void onCancelled(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            Boolean refresh = pendingRefresh;
            pendingRefresh = null;
            if (fragment != null && fragment.mTask == this) {
                fragment.mTask = null;
                if (refresh != null && fragment.getView() != null && fragment.isAdded()) fragment.startTask(refresh);
                else if (fragment.getView() != null) fragment.setLoading(false);
            }
        }
    }

    public static class LoadCacheTask extends AsyncTask<Boolean, Void, Boolean> {
        private final java.lang.ref.WeakReference<BaseTaskListFragment> owner;
        private final String cacheKey;
        private Throwable error;

        LoadCacheTask(BaseTaskListFragment fragment) {
            owner = new java.lang.ref.WeakReference<>(fragment);
            cacheKey = fragment.getCacheKey();
        }

        @Override
        protected void onPreExecute() {
            BaseTaskListFragment fragment = owner.get();
            if (fragment != null) fragment.setLoading(true);
        }

        @Override
        protected Boolean doInBackground(Boolean[] params) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment == null || isCancelled()) return false;
            try {
                synchronized (fragment.loadLock) {
                    if (isCancelled()) return false;
                    long started = SystemClock.elapsedRealtime();
                    fragment.loadCache();
                    if (BuildConfig.DEBUG) timber.log.Timber.tag("ListLoad").d("%s cache=%dms",
                            fragment.getListName(), SystemClock.elapsedRealtime() - started);
                }
                return true;
            } catch (Throwable ex) {
                error = ex;
                return false;
            }
        }

        @Override
        protected void onPostExecute(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment == null || fragment.getView() == null || !fragment.isAdded() || isCancelled() || fragment.mCacheTask != this) return;
            fragment.mCacheTask = null;
            if (error != null)
                Toast.makeText(fragment.requireContext(), AppLog.getLocalizedMessage(error, App.getContext().getString(R.string.cache_load_error)), Toast.LENGTH_SHORT).show();
            boolean sameCache = cacheKey.equals(fragment.getCacheKey());
            if (sameCache) fragment.deliveryCache();
            fragment.restoreListViewScrollPosition();
            Boolean requested = fragment.pendingCacheRefresh;
            fragment.pendingCacheRefresh = null;
            if (requested != null) fragment.loadData(requested);
            else if (!sameCache || fragment.getMData().isEmpty() || Preferences.Lists.isRefresh())
                fragment.startLoad();
            else fragment.setLoading(false);
        }

        @Override
        protected void onCancelled(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment != null && fragment.mCacheTask == this) {
                fragment.mCacheTask = null;
                if (fragment.getView() != null) fragment.setLoading(false);
            }
        }
    }

    protected void deliveryCache() {
        getMData().clear();
        if (mCacheList != null) {
            getMData().addAll(mCacheList);
            mCacheList.clear();
        }
        setCount();
        getAdapter().notifyDataSetChanged();
    }


}
