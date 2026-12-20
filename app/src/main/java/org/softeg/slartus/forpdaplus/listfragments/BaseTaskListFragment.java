package org.softeg.slartus.forpdaplus.listfragments;


import android.os.AsyncTask;
import android.os.Bundle;
import android.widget.Filterable;
import android.widget.Toast;

import org.softeg.slartus.forpdaapi.IListItem;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.prefs.Preferences;

import java.util.ArrayList;

import io.paperdb.Paper;

/**
 * Created by slartus on 19.02.14.
 */
public abstract class BaseTaskListFragment extends BaseListFragment {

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
                Paper.book().read(getListName(), new ArrayList<>())
        );
    }

    public void saveCache() {
        if (getMData() != null)
            Paper.book().write(getListName(), getMData());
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
            mCacheTask.execute();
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
        super.onDestroyView();
    }

    private Task mTask = null;
    private LoadCacheTask mCacheTask = null;


    public void startLoad() {

        if (mTask != null)
            return;
        loadData(true);
    }

    protected Task createTask(Boolean isRefresh) {
        return new Task(this, isRefresh);
    }


    public void loadData(final boolean isRefresh) {

        saveListViewScrollPosition();
        if (mTask != null && mTask.getStatus() != AsyncTask.Status.FINISHED)
            mTask.cancelLoading(isRefresh);
        else startTask(isRefresh);
    }

    private void startTask(boolean refresh) {
        if (getView() == null || !isAdded()) return;
        if (needLogin()) {
            Client.getInstance().checkLoginByCookies();
            if (!Client.getInstance().getLogined()) {
                Client.getInstance().showLoginForm(getContext());
                return;
            }
        }
        mTask = createTask(refresh);
        mTask.execute();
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
        new Thread(this::trySaveCache).start();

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
        private Boolean pendingRefresh;
        Throwable mEx;

        Task(BaseTaskListFragment fragment, Boolean refresh) {
            owner = new java.lang.ref.WeakReference<>(fragment);
            mRefresh = refresh;
        }

        @Override
        protected void onPreExecute() {
            BaseTaskListFragment fragment = owner.get();
            if (fragment != null) fragment.setLoading(true);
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
                return fragment.inBackground(mRefresh);
            } catch (Throwable ex) {
                mEx = ex;
                return false;
            }
        }

        @Override
        protected void onPostExecute(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment == null || fragment.getView() == null || !fragment.isAdded() || isCancelled()) return;
            if (result) {
                fragment.beforeDeliveryResult();
                fragment.deliveryResult(mRefresh);
                fragment.afterDeliveryResult();
            }
            fragment.setLoading(false);
            if (mEx != null)
                AppLog.e(fragment.requireContext(), mEx, () -> {
                    BaseTaskListFragment current = owner.get();
                    if (current != null && current.isAdded() && current.getView() != null) current.loadData(mRefresh);
                });
            else if (!result) fragment.onFailureResult();
        }

        @Override
        protected void onCancelled(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            Boolean refresh = pendingRefresh;
            pendingRefresh = null;
            if (fragment != null && refresh != null && fragment.getView() != null && fragment.isAdded())
                fragment.startTask(refresh);
        }
    }

    public static class LoadCacheTask extends AsyncTask<Boolean, Void, Boolean> {
        private final java.lang.ref.WeakReference<BaseTaskListFragment> owner;
        private Throwable error;

        LoadCacheTask(BaseTaskListFragment fragment) {
            owner = new java.lang.ref.WeakReference<>(fragment);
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
                fragment.loadCache();
                return true;
            } catch (Throwable ex) {
                error = ex;
                return false;
            }
        }

        @Override
        protected void onPostExecute(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment == null || fragment.getView() == null || !fragment.isAdded() || isCancelled()) return;
            if (error != null)
                Toast.makeText(fragment.requireContext(), AppLog.getLocalizedMessage(error, App.getContext().getString(R.string.cache_load_error)), Toast.LENGTH_SHORT).show();
            fragment.deliveryCache();
            fragment.restoreListViewScrollPosition();
            if (fragment.getMData().size() == 0 || Preferences.Lists.isRefresh())
                fragment.startLoad();
            else fragment.setLoading(false);
        }

        @Override
        protected void onCancelled(Boolean result) {
            BaseTaskListFragment fragment = owner.get();
            if (fragment != null && fragment.getView() != null) fragment.setLoading(false);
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
