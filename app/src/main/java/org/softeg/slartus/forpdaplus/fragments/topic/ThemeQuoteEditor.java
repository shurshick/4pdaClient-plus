package org.softeg.slartus.forpdaplus.fragments.topic;

import android.app.Dialog;
import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import androidx.fragment.app.DialogFragment;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.afollestad.materialdialogs.MaterialDialog;

import org.jetbrains.annotations.NotNull;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;
import org.softeg.slartus.forpdaplus.common.HtmlUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by radiationx on 29.10.15.
 */
public class ThemeQuoteEditor extends DialogFragment implements View.OnClickListener{
    private static final String QUOTE_URL_KEY = "QUOTE_TEXT_KEY";
    private static final String QUOTE_TEXT_KEY = "QUOTE_TEXT_KEY";
    private static final String EDITOR_TEXT_KEY = "EDITOR_TEXT_KEY";
    private static String parentTag;

    public static DialogFragment newInstance(CharSequence quoteUrl, String t) {
        parentTag = t;
        ThemeQuoteEditor  fragment = new ThemeQuoteEditor ();
        Bundle args = new Bundle();
        args.putString(QUOTE_URL_KEY, quoteUrl.toString());
        fragment.setArguments(args);
        return fragment;
    }

    EditText txtBody;

    protected Bundle args = new Bundle();
    private String m_Author, m_Text;
    private View progressBar;
    private LinearLayout buttons;

    @Override
    public void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            args = getArguments();
        }
        if (savedInstanceState != null) {
            args = savedInstanceState;
            parseQuote();
        }
    }

    @Override
    public void onSaveInstanceState(android.os.Bundle outState) {
        if (args != null)
            outState.putAll(args);
        outState.putString(EDITOR_TEXT_KEY, txtBody.getText().toString());
    }

    @Override
    public void onViewCreated(@NotNull View view, Bundle savedInstanceState) {
        getDialog().getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        super.onViewCreated(view, savedInstanceState);
    }

    @NotNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {

        LayoutInflater inflater = (LayoutInflater) getActivity().getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        View v = org.softeg.slartus.forpdaplus.controls.WindowContent.inflate(inflater, R.layout.quote_editor);
        assert v != null;
        txtBody = v.findViewById(R.id.txtBody);
        progressBar = v.findViewById(R.id.progressBar);
        buttons = v.findViewById(R.id.relativeLayout);
        v.findViewById(R.id.btnAll).setOnClickListener(this);
        v.findViewById(R.id.btnAuthor).setOnClickListener(this);
        v.findViewById(R.id.btnAuthor).setOnClickListener(this);
        v.findViewById(R.id.btnText).setOnClickListener(this);
        v.findViewById(R.id.btnClear).setOnClickListener(this);


        MaterialDialog dialog = new MaterialDialog.Builder(getActivity())
                .customView(v,false)
                .positiveText(R.string.insert)
                .onPositive((dialog1, which) -> ((ThemeFragment) getActivity()
                        .getSupportFragmentManager().findFragmentByTag(parentTag)).insertTextToPost(txtBody.getText().toString(), -1))

                .negativeText(R.string.cancel)
                .build();

        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    @Override
    public void onActivityCreated(android.os.Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        loadQuote(args.getString(QUOTE_URL_KEY));
    }

    private QuoteLoader quoteLoader;

    private void loadQuote(String url) {
        if (quoteLoader != null) quoteLoader.cancel(false);
        quoteLoader = new QuoteLoader(this, url);
        quoteLoader.execute();
    }

    @Override
    public void onDestroyView() {
        if (quoteLoader != null) {
            quoteLoader.cancel(false);
            quoteLoader = null;
        }
        super.onDestroyView();
    }


    private void parseQuote() {
        m_Author = "";
        m_Text = "";
        Matcher m = Pattern.compile("(\\[quote name=\"[^\"]*\" date=\"[^\"]*\" post=\"\\d+\"\\])([\\s\\S]*?)\\[/quote\\]", Pattern.CASE_INSENSITIVE)
                .matcher(args.getString(QUOTE_TEXT_KEY));
        if (m.find()) {
            m_Author = m.group(1);
            m_Text = m.group(2);
            if (m_Text != null)
                m_Text = m_Text.trim();
        } else {
            Toast.makeText(getActivity(), App.getContext().getString(R.string.error_parsing_quote), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onClick(View view) {
        final int selectedId = view.getId();
        if (selectedId == R.id.btnAll) {
            txtBody.setText(args.getString(QUOTE_TEXT_KEY));
        } else if (selectedId == R.id.btnAuthor) {
            insertText(m_Author+"\n", "\n[/quote]");
        } else if (selectedId == R.id.btnText) {
            insertText(m_Text, "");
        } else if (selectedId == R.id.btnClear) {
            txtBody.setText("");
        }
    }

    private void insertText(String startText, String endText) {
        int selectionStart = txtBody.getSelectionStart();
        int selectionEnd = txtBody.getSelectionEnd();
        if (selectionEnd < selectionStart && selectionEnd != -1) {
            int c = selectionStart;
            selectionStart = selectionEnd;
            selectionEnd = c;
        }

        if (selectionStart == -1)
            selectionStart = 0;
        if (selectionEnd == -1)
            selectionEnd = 0;
        if (!TextUtils.isEmpty(endText))
            txtBody.getText().insert(selectionEnd, endText);
        txtBody.getText().insert(selectionStart, startText);

    }

    /**
     * A fragment that displays a menu.  This fragment happens to not
     * have a UI (it does not implement onCreateView), but it could also
     * have one if it wanted.
     */
    public static class QuoteLoader extends AsyncTask<String, String, Boolean> {
        private final java.lang.ref.WeakReference<ThemeQuoteEditor> ownerRef;



        private final String m_QuoteUrl;

        QuoteLoader(ThemeQuoteEditor fragment, String url) {
            ownerRef = new java.lang.ref.WeakReference<>(fragment);
            m_QuoteUrl = url;

        }

        protected void onPreExecute() {
            ThemeQuoteEditor fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getDialog() == null) { cancel(false); return; }
            fragment.progressBar.setVisibility(View.VISIBLE);
            fragment.buttons.setVisibility(View.GONE);
        }

        private String m_Quote = "";


        @Override
        protected Boolean doInBackground(String... strings) {
            try {


                String page = Client.getInstance().performGet(m_QuoteUrl).getResponseBody();
                Matcher m = Pattern.compile("<textarea name=\"post\"[^>]*>([\\s\\S]*?)</textarea>",Pattern.CASE_INSENSITIVE)
                        .matcher(page);
                if (m.find()) {
                    String quote = m.group(1);
                    if (quote != null)
                        quote = quote.trim();
                    m_Quote = HtmlUtils.modifyHtmlQuote(quote)
                    ;
                }
                return true;
            } catch (Throwable e) {
                // Log.e(ThemeActivity.this, e);
                ex = e;
                return false;
            }

        }

        private Throwable ex;

        protected void onPostExecute(final Boolean success) {
            ThemeQuoteEditor fragment = ownerRef.get();
            if (fragment == null || !fragment.isAdded() || fragment.getDialog() == null) { return; }
            try {
                fragment.progressBar.setVisibility(View.GONE);
            } catch (Exception ex) {
                AppLog.e(null, ex);
            }

            if (isCancelled()) return;

            if (success) {

                fragment.args.putString(QUOTE_TEXT_KEY, m_Quote);
                fragment.txtBody.setText(m_Quote);
                fragment.parseQuote();
                fragment.buttons.setVisibility(View.VISIBLE);
            } else {
                AppLog.e(fragment.getActivity(), ex, () -> fragment.loadQuote(m_QuoteUrl));
            }
        }
    }
}
