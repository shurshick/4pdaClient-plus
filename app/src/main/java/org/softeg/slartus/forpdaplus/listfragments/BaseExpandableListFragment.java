package org.softeg.slartus.forpdaplus.listfragments;/*
 * Created by slinkin on 10.04.2014.
 */

import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import android.view.KeyEvent;
import android.view.View;
import android.widget.BaseExpandableListAdapter;
import android.widget.ExpandableListAdapter;
import android.widget.ExpandableListView;
import android.widget.Filterable;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.jetbrains.annotations.NotNull;
import org.softeg.slartus.forpdaapi.IListItem;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.AppTheme;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.listfragments.adapters.ExpandableMyListAdapter;
import org.softeg.slartus.forpdaplus.prefs.Preferences;

import java.util.ArrayList;

public abstract class BaseExpandableListFragment extends BaseBrickFragment implements
        ExpandableListView.OnChildClickListener {
    protected ArrayList<ExpandableGroup> mData = new ArrayList<>();
    protected ArrayList<ExpandableGroup> mLoadResultList;
    protected ArrayList<ExpandableGroup> mCacheList = new ArrayList<>();

    @SuppressWarnings("unused")
    private static final String TAG = "BaseExListFragment";

    public static final String FIRST_VISIBLE_ROW_KEY = "FIRST_VISIBLE_ROW_KEY";
    public static final String TOP_KEY = "TOP_KEY";

    protected Handler mHandler = new Handler();
    private int m_FirstVisibleRow = 0;
    private int m_Top = 0;

    protected void createMenu() {

    }

    public BaseExpandableListFragment() {
super();
    }

    protected Bundle args;

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (!Preferences.Lists.getScrollByButtons())
            return false;

        int action = event.getAction();

        ListView scrollView = getListView();
        int visibleItemsCount = scrollView.getLastVisiblePosition() - scrollView.getFirstVisiblePosition();

        int keyCode = event.getKeyCode();
        if(Preferences.System.isScrollUpButton(keyCode)){
            if (action == KeyEvent.ACTION_DOWN)
                scrollView.setSelection(Math.max(scrollView.getFirstVisiblePosition() - visibleItemsCount, 0));
            return true;// true надо обязательно возвращать даже если не ACTION_DOWN иначе звук нажатия
        }
        if(Preferences.System.isScrollDownButton(keyCode)){
            if (action == KeyEvent.ACTION_DOWN)
                scrollView.setSelection(Math.min(scrollView.getLastVisiblePosition(), scrollView.getCount() - 1));
            return true;// true надо обязательно возвращать даже если не ACTION_DOWN иначе звук нажатия
        }

        return false;
    }
    @Override
    public void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        createMenu();
        if (getArguments() != null) {
            args = getArguments();
        }
        if (savedInstanceState != null) {
            args = savedInstanceState;
        }
        if (savedInstanceState != null) {

            m_FirstVisibleRow = savedInstanceState.getInt(FIRST_VISIBLE_ROW_KEY, m_FirstVisibleRow);
            m_Top = savedInstanceState.getInt(TOP_KEY, m_Top);
        }
    }

    private ExpandableListView mListView;
    private TextView mEmptyTextView;

    protected int getViewId() {
        return R.layout.expandable_list_fragment;
    }

    @Override
    public android.view.View onCreateView(@NotNull android.view.LayoutInflater inflater,
                                          android.view.ViewGroup container, android.os.Bundle savedInstanceState) {

        view = inflater.inflate(getViewId(), container, false);
        assert view != null;
        mListView = (ExpandableListView) findViewById(android.R.id.list);
        mListView.setOnChildClickListener(this);
        mEmptyTextView = (TextView) findViewById(android.R.id.empty);
        mListView.setEmptyView(mEmptyTextView);
        return view;
    }

    @Override
    public void onSaveInstanceState(android.os.Bundle outState) {
        if (args != null)
            outState.putAll(args);

        outState.putInt(FIRST_VISIBLE_ROW_KEY, m_FirstVisibleRow);
        outState.putInt(TOP_KEY, m_Top);
        super.onSaveInstanceState(outState);
    }

    protected BaseExpandableListAdapter mAdapter;


    public Context getContext() {
        return getActivity();
    }

    protected SwipeRefreshLayout mSwipeRefreshLayout;

    protected void saveListViewScrollPosition() {
        m_FirstVisibleRow = getListView().getFirstVisiblePosition();
        View v = getListView().getChildAt(0);
        m_Top = (v == null) ? 0 : v.getTop();
    }

    protected void restoreListViewScrollPosition() {
        getListView().setSelectionFromTop(m_FirstVisibleRow, m_Top);
    }

    protected ExpandableListView getListView() {
        return mListView;
    }

    @Override
    public boolean onChildClick(ExpandableListView parent, View v, int groupPosition, int childPosition,
                                long id) {
        return false;
    }

    @Override
    public void onViewCreated(@NotNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mSwipeRefreshLayout = createSwipeRefreshLayout(view);
    }

    protected SwipeRefreshLayout createSwipeRefreshLayout(View view) {
        SwipeRefreshLayout swipeRefreshLayout = view.findViewById(R.id.ptr_layout);
        swipeRefreshLayout.setOnRefreshListener(() -> loadData(true));
        swipeRefreshLayout.setColorSchemeResources(AppTheme.getMainAccentColor());
        swipeRefreshLayout.setProgressBackgroundColorSchemeResource(AppTheme.getSwipeRefreshBackground());
        return swipeRefreshLayout;
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);


        registerForContextMenu(getListView());
        setListShown(false);
        mAdapter = createAdapter();


        setListAdapter(mAdapter);

        deliveryCache();
        restoreListViewScrollPosition();
        startLoad();
    }

    private void setListAdapter(ExpandableListAdapter mAdapter) {
        getListView().setAdapter(mAdapter);
    }

    @SuppressWarnings("unused")
    protected void setListShown(boolean b) {
        //mListView.setVisibility(b?);
    }

    public ExpandableListAdapter getAdapter() {
        return mAdapter;
    }



    protected BaseExpandableListAdapter createAdapter() {
        return new ExpandableMyListAdapter(getActivity(), mData);
    }

    protected void setLoading(final Boolean loading) {
        try {
            if (getActivity() == null) return;

            //mSwipeRefreshLayout.setRefreshing(loading);
            mSwipeRefreshLayout.post(() -> mSwipeRefreshLayout.setRefreshing(loading));
            if (loading) {
                setEmptyText(App.getContext().getString(R.string.loading));
            } else {
                setEmptyText(App.getContext().getString(R.string.no_data));
            }
        } catch (Throwable ex) {
            timber.log.Timber.tag(TAG).e("%s", ex.toString());
        }
    }

    protected void setEmptyText(String s) {
        mEmptyTextView.setText(s);
    }

    public void filter(CharSequence text) {
        if (getAdapter() instanceof Filterable) {
            ((Filterable) getAdapter()).getFilter().filter(text);
        }
    }

    public void loadCache() {

    }

    public void saveCache()  {

    }



    public void trySaveCache() {
        try {
            saveCache();
        } catch (Throwable e) {
            AppLog.eToast(getContext(), e);
        }
    }


    @Override
    public void onDestroyView() {

        if (mTask != null)
            mTask.cancelLoading(null);
        mTask = null;
        super.onDestroyView();
    }

    private Task mTask = null;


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

    private void afterDeliveryResult() {

        setListShown(true);
        mAdapter.notifyDataSetChanged();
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
        protected final java.lang.ref.WeakReference<BaseExpandableListFragment> owner;
        final Boolean mRefresh;
        private Boolean pendingRefresh;
        Throwable mEx;

        Task(BaseExpandableListFragment fragment, Boolean refresh) {
            owner = new java.lang.ref.WeakReference<>(fragment);
            mRefresh = refresh;
        }

        @Override
        protected void onPreExecute() {
            BaseExpandableListFragment fragment = owner.get();
            if (fragment != null) fragment.setLoading(true);
        }

        void cancelLoading(Boolean refresh) {
            pendingRefresh = refresh;
            cancel(false);
        }

        @Override
        protected Boolean doInBackground(Boolean[] params) {
            BaseExpandableListFragment fragment = owner.get();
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
            BaseExpandableListFragment fragment = owner.get();
            if (fragment == null || fragment.getView() == null || !fragment.isAdded() || isCancelled()) return;
            if (result) {
                fragment.beforeDeliveryResult();
                fragment.deliveryResult(mRefresh);
                fragment.afterDeliveryResult();
            }
            fragment.setLoading(false);
            if (mEx != null)
                AppLog.e(fragment.requireContext(), mEx, () -> {
                    BaseExpandableListFragment current = owner.get();
                    if (current != null && current.isAdded() && current.getView() != null) current.loadData(mRefresh);
                });
            else if (!result) fragment.onFailureResult();
        }

        @Override
        protected void onCancelled(Boolean result) {
            BaseExpandableListFragment fragment = owner.get();
            Boolean refresh = pendingRefresh;
            pendingRefresh = null;
            if (fragment != null && refresh != null && fragment.getView() != null && fragment.isAdded())
                fragment.startTask(refresh);
        }
    }

    protected void deliveryCache() {
        mData.clear();
        if (mCacheList != null) {
            mData.addAll(mCacheList);
            mCacheList.clear();
        }

        mAdapter.notifyDataSetChanged();
    }

    public static class ExpandableGroup {
        private final String mTitle;
        private final ArrayList<IListItem> mData = new ArrayList<>();

        public ExpandableGroup(String title) {
            mTitle = title;
        }

        public ArrayList<IListItem> getChildren() {
            return mData;
        }

        public String getTitle() {
            return mTitle;
        }
    }
}
