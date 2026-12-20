package org.softeg.slartus.forpdaplus.fragments.qms;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.afollestad.materialdialogs.MaterialDialog;

import org.softeg.slartus.forpdaapi.ProfileApi;
import org.softeg.slartus.forpdaapi.qms.QmsApi;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.MainActivity;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.controls.quickpost.PopupPanelView;
import org.softeg.slartus.forpdaplus.fragments.GeneralFragment;
import org.softeg.slartus.forpdaplus.tabs.TabsManager;

import java.util.HashMap;
import java.util.Map;

/**
 * Created by radiationx on 15.11.15.
 */
public class QmsNewThreadFragment extends GeneralFragment {
    private static final String USER_ID_KEY = "user_id";
    private static final String USER_NICK_KEY = "user_nick";
    private EditText username, title, message;
    private String m_Id;
    private String m_Nick;
    private boolean emptyText = true;
    private PopupPanelView mPopupPanelView;

    @Override
    public void hidePopupWindows() {
        super.hidePopupWindows();
        mPopupPanelView.hidePopupWindow();
    }

    @Override
    public boolean closeTab() {
        return false;
    }

    public static QmsNewThreadFragment newInstance(Bundle args) {
        QmsNewThreadFragment fragment = new QmsNewThreadFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public static void showUserNewThread(String userId, String userNick) {
        Bundle args = new Bundle();
        args.putString(USER_ID_KEY, userId);
        args.putString(USER_NICK_KEY, userNick);
        MainActivity.addTab(userNick, newInstance(args));
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mPopupPanelView != null)
            mPopupPanelView.pause();
    }

    @Override
    public void onResume() {
        super.onResume();
        setArrow();
        if (mPopupPanelView != null)
            mPopupPanelView.resume();
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        setArrow();
        view = inflater.inflate(R.layout.qms_new_thread, container, false);

        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setHomeButtonEnabled(true);

        username = (EditText) findViewById(R.id.username);
        title = (EditText) findViewById(R.id.title);
        message = (EditText) findViewById(R.id.message);
        final Button send_button = view.findViewById(R.id.btnSendPost);
        send_button.setOnClickListener(view1 -> send());
        message.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (s.toString().isEmpty()) {
                    if (!emptyText) {
                        send_button.setTextColor(ContextCompat.getColor(App.getContext(), R.color.accentGray));
                        emptyText = true;
                    }
                } else {
                    if (emptyText) {
                        send_button.setTextColor(ContextCompat.getColor(App.getContext(), R.color.accent));
                        emptyText = false;
                    }
                }
            }
        });
        if (mPopupPanelView == null)
            mPopupPanelView = new PopupPanelView(PopupPanelView.VIEW_FLAG_EMOTICS | PopupPanelView.VIEW_FLAG_BBCODES);
        mPopupPanelView.createView(LayoutInflater.from(getContext()), (ImageButton) findViewById(R.id.advanced_button), message);
        mPopupPanelView.activityCreated(getMainActivity(), view);

        Bundle extras = getArguments();

        assert extras != null;
        m_Id = extras.getString(USER_ID_KEY);
        m_Nick = extras.getString(USER_NICK_KEY);
        if (!TextUtils.isEmpty(m_Nick)) {
            username.setText(m_Nick);
            username.setVisibility(View.GONE);
            setTitle(m_Nick + ":" + getString(R.string.qms_title_new_thread));
            TabsManager.getInstance().getTabByTag(getTag()).setTitle(m_Nick + ":" + getString(R.string.qms_title_new_thread));

        } else if (!TextUtils.isEmpty(m_Id)) {
            setTitle(getString(R.string.qms_title_new_thread));
            TabsManager.getInstance().getTabByTag(getTag()).setTitle(getString(R.string.qms_title_new_thread));
            loadUserNick(m_Id);
        } else {
            setTitle(getString(R.string.qms_title_new_thread));
            TabsManager.getInstance().getTabByTag(getTag()).setTitle(getString(R.string.qms_title_new_thread));
        }
        getMainActivity().notifyTabAdapter();
        return view;
    }

    @Override
    public void onDestroy() {
        if (mPopupPanelView != null) {
            mPopupPanelView.destroy();
            mPopupPanelView = null;
        }
        super.onDestroy();
    }


    @Override
    public void onSaveInstanceState(android.os.Bundle outState) {
        outState.putString(USER_ID_KEY, m_Id);
        outState.putString(USER_NICK_KEY, m_Nick);
        outState.putString("USER_NAME_TEXT", username.getText().toString());
        outState.putString("TITLE_TEXT", title.getText().toString());
        outState.putString("MESSAGE_TEXT", message.getText().toString());
        super.onSaveInstanceState(outState);
    }

    private GetUserTask getUserTask;
    private SendTask sendTask;

    private void loadUserNick(String userId) {
        if (getUserTask != null) getUserTask.cancel(false);
        getUserTask = new GetUserTask(this, userId);
        getUserTask.execute();
    }

    @Override
    public void onDestroyView() {
        if (getUserTask != null) {
            getUserTask.cancel(false);
            getUserTask = null;
        }
        if (sendTask != null) {
            sendTask.closeDialog();
            sendTask.cancel(false);
            sendTask = null;
        }
        super.onDestroyView();
    }

    private void send() {
        m_Nick = username.getText().toString();
        String theme = title.getText().toString();
        String post = message.getText().toString();

        if (TextUtils.isEmpty(m_Nick)) {
            username.setVisibility(View.VISIBLE);
            Toast toast = Toast.makeText(getContext(), R.string.enter_nick, Toast.LENGTH_SHORT);
            toast.setGravity(Gravity.TOP, 0, (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 64, App.getInstance().getResources().getDisplayMetrics()));
            toast.show();
            return;
        }

        if (TextUtils.isEmpty(post)) {
            Toast toast = Toast.makeText(getContext(), R.string.enter_message, Toast.LENGTH_SHORT);
            toast.setGravity(Gravity.TOP, 0, (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 64, App.getInstance().getResources().getDisplayMetrics()));
            toast.show();
            return;
        }
        if (sendTask != null && sendTask.getStatus() != AsyncTask.Status.FINISHED) return;
        sendTask = new SendTask(this, getMainActivity(), m_Id, m_Nick, theme, post);
        sendTask.execute();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }

        return true;
    }

    private static class GetUserTask extends AsyncTask<String, Void, Boolean> {
        private final java.lang.ref.WeakReference<QmsNewThreadFragment> ownerRef;

        private final String userId;
        private String userNick;

        public GetUserTask(QmsNewThreadFragment fragment, String userId) {
            ownerRef = new java.lang.ref.WeakReference<>(fragment);
            this.userId = userId;
        }

        @Override
        protected Boolean doInBackground(String... params) {
            try {
                userNick = ProfileApi.getUserNick(Client.getInstance(), userId);
                return true;
            } catch (Exception e) {
                ex = e;
                return false;
            }
        }

        protected void onPreExecute() {
            QmsNewThreadFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { cancel(false); return; }
            fragment.username.setVisibility(View.GONE);
            Toast.makeText(fragment.getContext(), R.string.getting_user_nick, Toast.LENGTH_SHORT).show();
            //setSupportProgressBarIndeterminateVisibility(true);
        }

        private Exception ex;

        protected void onPostExecute(final Boolean success) {
            QmsNewThreadFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { return; }
            //setSupportProgressBarIndeterminateVisibility(false);
            if (success && !TextUtils.isEmpty(userNick)) {
                fragment.m_Nick = userNick;
                Toast.makeText(fragment.getContext(), App.getContext().getString(R.string.nick_received) + ": " + fragment.m_Nick, Toast.LENGTH_SHORT).show();
                fragment.username.setText(fragment.m_Nick);
                fragment.username.setVisibility(View.GONE);
                fragment.setTitle(fragment.m_Nick + ":" + App.getContext().getString(R.string.qms_title_new_thread));
                TabsManager.getInstance().getTabByTag(fragment.getTag()).setTitle(fragment.m_Nick + ":" + App.getContext().getString(R.string.qms_title_new_thread));
                fragment.getMainActivity().notifyTabAdapter();
            } else {
                fragment.username.setVisibility(View.VISIBLE);
                if (ex != null)
                    AppLog.e(fragment.getMainActivity(), ex, () -> fragment.loadUserNick(userId));
                else if (TextUtils.isEmpty(userNick))
                    Toast.makeText(fragment.getMainActivity(), R.string.error_getting_nick,
                            Toast.LENGTH_SHORT).show();
                else
                    Toast.makeText(fragment.getMainActivity(), R.string.unknown_error,
                            Toast.LENGTH_SHORT).show();
            }
        }
    }

    private static class SendTask extends AsyncTask<String, Void, Boolean> {
        private final java.lang.ref.WeakReference<QmsNewThreadFragment> ownerRef;

        private MaterialDialog dialog;
        public String m_ChatBody;
        private final String userId;
        private final String userNick;
        private final String title;
        private final String body;


        public SendTask(QmsNewThreadFragment fragment, Context context, String userId, String userNick, String title, String body) {
            ownerRef = new java.lang.ref.WeakReference<>(fragment);
            this.userId = userId;
            this.userNick = userNick;
            this.title = title;
            this.body = body;

            dialog = new MaterialDialog.Builder(context)
                    .progress(true, 0)
                    .content(App.getContext().getString(R.string.sending_message))
                    .build();
        }

        private Map<String, String> outParams;

        @Override
        protected Boolean doInBackground(String... params) {
            try {
                outParams = new HashMap<>();
                m_ChatBody = QmsApi.INSTANCE.createThread(Client.getInstance(), userId, userNick, title, body,
                        outParams, QmsChatFragment.Companion.getEncoding());

                return true;
            } catch (Exception e) {
                ex = e;
                return false;
            }
        }

        protected void onPreExecute() {
            QmsNewThreadFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { cancel(false); return; }
            this.dialog.show();
        }

        private Exception ex;

        protected void onPostExecute(final Boolean success) {
            closeDialog();
            QmsNewThreadFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { return; }
            if (success) {
                fragment.getMainActivity().tryRemoveTab(fragment.getTag());
                String userId = outParams.get("mid");
                String tId = outParams.get("t");
                if (TextUtils.isEmpty(userId)) {
                    Toast.makeText(fragment.getActivity(), "Идентификатор пользователя не найден", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (TextUtils.isEmpty(tId)) {
                    Toast.makeText(fragment.getActivity(), "Идентификатор темы не найден", Toast.LENGTH_SHORT).show();
                    return;
                }

                QmsChatFragment.Companion.openChat(userId, outParams.get("user"),
                        tId, outParams.get("title"), m_ChatBody);
            } else {
                if (ex != null)
                    AppLog.e(fragment.getMainActivity(), ex);
                else
                    Toast.makeText(fragment.getMainActivity(), R.string.unknown_error,
                            Toast.LENGTH_SHORT).show();
            }
        }

        void closeDialog() {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
            dialog = null;
        }

        @Override
        protected void onCancelled() {
            closeDialog();
        }
    }


}
