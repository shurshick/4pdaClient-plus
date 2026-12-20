package org.softeg.slartus.forpdaplus.common;

import android.content.Context;
import android.os.AsyncTask;
import android.widget.Toast;

import com.afollestad.materialdialogs.MaterialDialog;

import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.R;

import java.io.IOException;
import java.net.URISyntaxException;
import java.text.ParseException;

/**
 * User: slinkin
 * Date: 10.10.11
 * Time: 9:09
 */
public class HelpTask extends AsyncTask<HelpTask.OnMethodListener, String, Boolean> {

    public interface OnMethodListener {
        Object onMethod(Object param) throws IOException, ParseException, URISyntaxException;
    }


    private MaterialDialog dialog;
    private final java.lang.ref.WeakReference<Context> contextRef;

    public HelpTask(Context context, String processMessage) {
        contextRef = new java.lang.ref.WeakReference<>(context);

        dialog = new MaterialDialog.Builder(context)
                .progress(true,0)
                .cancelable(false)
                .content(processMessage)
                .build();
    }

    @Override
    protected void onProgressUpdate(String... progress) {
        if (dialog != null && dialog.isShowing()) dialog.setContent(progress[0]);
    }

    public void progressUpdate(String... progress) {
        publishProgress(progress);
    }

    private OnMethodListener m_OnPostMethod;

    public void setOnPostMethod(OnMethodListener onPostMethod) {
        m_OnPostMethod = onPostMethod;
    }

    public Boolean Success;
    public Object Result;

    @Override
    protected Boolean doInBackground(HelpTask.OnMethodListener... params) {
        try {
            Result = params[0].onMethod(null);
            return true;
        } catch (Exception e) {
            AppLog.e(App.getInstance(), e);
            ex = e;
            return false;
        }
    }


    protected void onPreExecute() {
        this.dialog.show();
    }

    protected void onCancelled() {
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        dialog = null;
        m_OnPostMethod = null;
        Context context = contextRef.get();
        if (context != null) Toast.makeText(context, R.string.Canceled, Toast.LENGTH_SHORT).show();
        contextRef.clear();
    }

    public Exception ex;


    protected void onPostExecute(final Boolean success) {
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        dialog = null;
        Success = success;
        Context context = contextRef.get();
        try {
            if (m_OnPostMethod != null && context != null &&
                    (!(context instanceof android.app.Activity) || !((android.app.Activity) context).isDestroyed()))
                m_OnPostMethod.onMethod(Result);
        } catch (Exception ex) {
            AppLog.e(context, ex);
        } finally {
            m_OnPostMethod = null;
            contextRef.clear();
        }
    }

}