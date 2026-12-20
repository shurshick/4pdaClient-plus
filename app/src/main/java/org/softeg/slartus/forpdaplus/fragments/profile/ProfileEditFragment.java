package org.softeg.slartus.forpdaplus.fragments.profile;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.afollestad.materialdialogs.MaterialDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.softeg.slartus.forpdacommon.PatternExtensions;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.MainActivity;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.classes.AdvWebView;
import org.softeg.slartus.forpdaplus.classes.HtmlBuilder;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.fragments.WebViewFragment;
import org.softeg.slartus.forpdaplus.prefs.Preferences;
import org.softeg.slartus.forpdaplus.tabs.TabsManager;
import org.softeg.slartus.hosthelper.HostHelper;

import java.io.IOException;
import java.net.HttpCookie;
import java.net.URI;
import ru.slartus.http.Http;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;

/**
 * Created by radiationx on 07.11.15.
 */
public class ProfileEditFragment extends WebViewFragment {
    private AdvWebView m_WebView;

    public final static String m_Title = "Изменить личные данные";
    private final String parentTag = TabsManager.getInstance().getCurrentFragmentTag();
    private final static String url = "https://"+ HostHelper.getHost() +"/forum/index.php?act=UserCP&CODE=01";

    public static void editProfile() {
        MainActivity.addTab(m_Title, url, new ProfileEditFragment());
    }


    @Override
    public AdvWebView getWebView() {
        return m_WebView;
    }


    @Override
    public WebViewClient getWebViewClient() {
        return new WebViewClient();
    }

    @Override
    public String getTitle() {
        return m_Title;
    }

    @Override
    public String getUrl() {
        return url;
    }

    @Override
    public void reload() {
        asyncTask = new getEditProfileTask(ProfileEditFragment.this).execute("".replace("|", ""));
    }

    @Override
    public String Prefix() {
        return "edit_profile";
    }

    AsyncTask asyncTask = null;

    @Override
    public AsyncTask getAsyncTask() {
        return asyncTask;
    }

    @Override
    public void onDestroyView() {
        if (asyncTask instanceof editProfileTask) ((editProfileTask) asyncTask).closeDialog();
        super.onDestroyView();
    }

    @Override
    public boolean closeTab() {
        return false;
    }

    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        view = inflater.inflate(R.layout.profile_edit_activity, container, false);
        initSwipeRefreshLayout();
        assert view != null;
        m_WebView = (AdvWebView) findViewById(R.id.wvBody);
        registerForContextMenu(m_WebView);

        m_WebView.getSettings();
        m_WebView.getSettings().setDomStorageEnabled(true);

        m_WebView.getSettings().setAllowFileAccess(true);

        m_WebView.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);

        m_WebView.addJavascriptInterface(this, "HTMLOUT");
        m_WebView.getSettings().setDefaultFontSize(Preferences.Topic.getFontSize());

        asyncTask = new getEditProfileTask(ProfileEditFragment.this).execute();
        return view;
    }

    @JavascriptInterface
    public void sendProfile(final String json) {
        getMainActivity().runOnUiThread(() -> asyncTask = new editProfileTask(ProfileEditFragment.this, getMainActivity(), json).execute());
    }

    private static class editProfileTask extends AsyncTask<String, Void, Void> {
        private final java.lang.ref.WeakReference<ProfileEditFragment> ownerRef;

        Map<String, String> additionalHeaders = new HashMap<>();
        MaterialDialog dialog;
        Exception error;

        editProfileTask(ProfileEditFragment fragment, Context context, String json) {
            ownerRef = new java.lang.ref.WeakReference<>(fragment);
            dialog = new MaterialDialog.Builder(context)
                    .progress(true, 0)
                    .content("Отправка данных")
                    .build();

            try {
                JSONArray jr = new JSONArray(json);
                JSONObject jb;
                for (int i = 0; i < jr.length(); i++) {
                    jb = jr.getJSONObject(i);
                    if (!jb.getString("name").equals("null")) {
                        additionalHeaders.put(jb.getString("name"), jb.getString("value"));
                    }
                }
                additionalHeaders.put("auth_key", Client.getInstance().getAuthKey());
                additionalHeaders.put("act", "UserCP");
                additionalHeaders.put("CODE", "21");
                additionalHeaders.put("ed-0_wysiwyg_used", "0");
                additionalHeaders.put("editor_ids[]", "ed-0");

            } catch (JSONException e) {
                e.printStackTrace();
            }
        }

        @Override
        protected void onPreExecute() {
            ProfileEditFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { cancel(false); return; }
            try {
                this.dialog.show();
            } catch (Exception ex) {
                this.cancel(true);
            }
        }

        @Override
        protected Void doInBackground(String... urls) {
            try {
                ru.slartus.http.AppResponse response = Client.getInstance().performPost("https://"+ HostHelper.getHost() +"/forum/index.php", additionalHeaders);
                if (response.getCode() < 200 || response.getCode() >= 300) throw new IOException("HTTP " + response.getCode());
            } catch (Exception e) {
                error = e;
            }
            return null;
        }

        @Override
        protected void onPostExecute(Void result) {
            closeDialog();
            ProfileEditFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { return; }
            if (error != null) {
                AppLog.e(fragment.requireContext(), error);
                return;
            }
            Toast.makeText(fragment.getContext(), "Данные отправлены", Toast.LENGTH_SHORT).show();
            if (TabsManager.getInstance().isContainsByTag(fragment.parentTag)) {
                ((ProfileFragment) TabsManager.getInstance().getTabByTag(fragment.parentTag).getFragment()).startLoadData();
            }
            fragment.getMainActivity().tryRemoveTab(fragment.getTag());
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

    private void showThemeBody(String body) {
        try {
            setTitle(m_Title);
            m_WebView.loadDataWithBaseURL("https://"+ HostHelper.getHost() +"/forum/", body, "text/html", "UTF-8", null);
        } catch (Exception ex) {
            AppLog.e(getMainActivity(), ex);
        }
    }

    private static class getEditProfileTask extends AsyncTask<String, String, Boolean> {
        private final java.lang.ref.WeakReference<ProfileEditFragment> ownerRef;


        getEditProfileTask(ProfileEditFragment fragment) {
            ownerRef = new java.lang.ref.WeakReference<>(fragment);
        }

        private String m_ThemeBody;

        @Override
        protected Boolean doInBackground(String... forums) {
            try {
                if (isCancelled()) return false;
                Client client = Client.getInstance();
                m_ThemeBody = transformBody(client.performGet(url).getResponseBody());

                return true;
            } catch (Throwable e) {
                ex = e;
                return false;
            }
        }

        private String transformBody(String body) {
            HtmlBuilder builder = new HtmlBuilder();
            builder.beginHtml(m_Title);
            builder.beginBody("edit_profile");

            builder.append(parseBody(body));

            builder.endBody();
            builder.endHtml();
            return builder.getHtml().toString();
        }

        private String parseBody(String body) {
            Matcher m = PatternExtensions.compile("br \\/>\\s*(<fieldset>[\\S\\s]*<.form>)").matcher(body);
            if (m.find()) {
                body = "<form>" + m.group(1);
                //body =  + "</form><input type=\"button\" value=\"asdghjk\" onclick=\"jsonElem();\">";
                body = body.replaceAll("<td class=\"row1\" width=\"30%\"><b>О себе:</b>[\\s\\S]*?</td>",
                        "<td class=\"row1\" width=\"30%\"><b>О себе</b></td>");
                body = body.replaceAll("<td width=\"30%\" class=\"row1\" style='padding:6px;'><b>Город</b>[\\s\\S]*?</td>",
                        "<td class=\"row1\" width=\"30%\" style='padding:6px;'><b>Город</b></td>");
                body = body.replaceAll("legend", "h2").replaceAll("<fieldset>", "<div class=\"field\">").replaceAll("</fieldset>", "</div>");
                Document doc = Jsoup.parse(body);
                doc.select(".formbuttonrow .button").remove();
                doc.select(".formbuttonrow").append("<input type=\"button\" value=\"Сохранить\" onclick=\"jsonElem();\">");
                doc.select("textarea").first().attr("maxlength", "500");
                body = doc.html();
            }
            return body;
        }


        protected void onPreExecute() {
            ProfileEditFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { cancel(false); return; }
            fragment.setLoading(true);
        }

        private Throwable ex;

        protected void onPostExecute(final Boolean success) {
            ProfileEditFragment fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getView() == null) { return; }
            fragment.setLoading(false);

            if (isCancelled()) return;

            if (success) {
                fragment.showThemeBody(m_ThemeBody);
            } else {
                fragment.getSupportActionBar().setTitle(ex.getMessage());
                fragment.m_WebView.loadDataWithBaseURL("https://"+ HostHelper.getHost() +"/forum/", m_ThemeBody, "text/html", "UTF-8", null);
                AppLog.e(fragment.getMainActivity(), ex);
            }

            CookieManager cookieManager = CookieManager.getInstance();
            String forumUrl = "https://" + HostHelper.getHost() + "/forum/";
            for (HttpCookie cookie : Http.Companion.getInstance().getCookieStore().get(URI.create(forumUrl))) {
                if (cookie.getName().startsWith("4pda.")) continue;
                String value = cookie.getName() + "=" + cookie.getValue() + "; Secure";
                if (cookie.getPath() != null) value += "; Path=" + cookie.getPath();
                if ("pass_hash".equals(cookie.getName()) || "member_id".equals(cookie.getName()) ||
                        "session_id".equals(cookie.getName()) ||
                        (android.os.Build.VERSION.SDK_INT >= 24 && cookie.isHttpOnly())) value += "; HttpOnly";
                cookieManager.setCookie(forumUrl, value);
            }
            cookieManager.flush();
        }
    }
}
