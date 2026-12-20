package org.softeg.slartus.forpdaplus.fragments.profile;

import android.app.Activity;
import android.content.Context;
import android.os.AsyncTask;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.afollestad.materialdialogs.DialogAction;
import com.afollestad.materialdialogs.MaterialDialog;

import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.Client;
import org.softeg.slartus.forpdaplus.MainActivity;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.common.AppLog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by radiationx on 07.11.15.
 */
public class DeviceEdit {
    private String requestText="";
    private final ArrayList<String> deviceNames = new ArrayList<String>();
    private final ArrayList<String> deviceIds = new ArrayList<String>();
    private final AutoCompleteTextView autoComplete;
    private ArrayAdapter<String> autoCompleteAdapter;

    private final EditText accessories;
    private final Spinner spinner;
    private final ProgressBar loadingResult;
    private final ProgressBar loadingContent;
    private final LinearLayout content;
    private String url = "";


    private String deviceId = "";
    private String mdId = "";
    private String deviceName="";
    private String accessoriesText = "";
    private int deviceStatus=1;

    private final boolean isEditDevice;

    private final Context mContext;

    private String parentTag = "";

    public DeviceEdit(Context context, String url, boolean isEdit, String tag) {
        this.url = url;
        isEditDevice = isEdit;
        parentTag = tag;
        mContext = context;
        LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        View mView = org.softeg.slartus.forpdaplus.controls.WindowContent.inflate(inflater, R.layout.device_edit);

        final long[] lastTimeStamp = {System.currentTimeMillis()};

        autoComplete = mView.findViewById(R.id.autoComplete);
        accessories = mView.findViewById(R.id.accessories);
        spinner = mView.findViewById(R.id.spinner);
        loadingResult = mView.findViewById(R.id.loadingResult);
        loadingContent = mView.findViewById(R.id.loadingContent);
        content = mView.findViewById(R.id.content);

        String[] data = {"Владею", "Был", "Продаю", "Продано"};
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, data);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setPrompt("Статус");
        spinner.setSelection(1);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                deviceStatus = position;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {

            }
        });

        if(isEditDevice) {
            new GetInfoTask(this).execute();
        }else {
            content.setVisibility(View.VISIBLE);
            loadingContent.setVisibility(View.GONE);
        }

        autoCompleteAdapter = new ArrayAdapter<String>(mContext, android.R.layout.simple_dropdown_item_1line, deviceNames);
        autoComplete.setAdapter(autoCompleteAdapter);
        autoComplete.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (System.currentTimeMillis() - lastTimeStamp[0] > 1000) {
                    if (s.length() > 1) {
                        requestText = autoComplete.getText().toString();
                        if (!requestText.equals(deviceName)) new GetDevicesTask(DeviceEdit.this, requestText).execute();
                        //Log.e("lel", requestText + " " + deviceName);

                        lastTimeStamp[0] = System.currentTimeMillis();
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        autoComplete.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                deviceId = deviceIds.get(position);
                deviceName = deviceNames.get(position);
            }
        });
        autoComplete.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    InputMethodManager inputMethodManager = (InputMethodManager) mContext.getSystemService(Activity.INPUT_METHOD_SERVICE);
                    inputMethodManager.hideSoftInputFromWindow(v.getWindowToken(), 0);
                    return true;
                }
                return false;
            }
        });
        accessories.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                accessoriesText = s.toString();
            }
            public void afterTextChanged(Editable s) {}
        });


        final MaterialDialog dialog = new MaterialDialog.Builder(context)
                .title((isEditDevice ? "Изменить":"Добавить")+" устройство")
                .customView(mView, true)
                .negativeText("Отмена")
                .build();

        dialog.setActionButton(DialogAction.POSITIVE, "Применить");
        dialog.getActionButton(DialogAction.POSITIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (deviceId.equals("")) {
                            Toast.makeText(mContext, "Введите название устройства", Toast.LENGTH_SHORT).show();
                        } else {
                            new EditDeviceTask(DeviceEdit.this).execute();
                            dialog.dismiss();
                        }
                    }
                });
        dialog.show();

    }


    private static boolean isActive(Context context) {
        return context instanceof Activity && !((Activity) context).isFinishing() &&
                !((Activity) context).isDestroyed();
    }

    private static class GetDevicesTask extends AsyncTask<Void, Void, Exception> {
        private final java.lang.ref.WeakReference<DeviceEdit> ownerRef;
        private final String query;
        private final ArrayList<String> ids = new ArrayList<>();
        private final ArrayList<String> names = new ArrayList<>();

        GetDevicesTask(DeviceEdit owner, String query) {
            ownerRef = new java.lang.ref.WeakReference<>(owner);
            this.query = query;
        }

        @Override
        protected void onPreExecute() {
            DeviceEdit owner = ownerRef.get();
            if (owner == null || !isActive(owner.mContext)) { cancel(false); return; }
            owner.loadingResult.setVisibility(View.VISIBLE);
            owner.autoComplete.dismissDropDown();
        }

        @Override
        protected Exception doInBackground(Void... params) {
            try {
                String url = "https://" + App.Host + "/forum/index.php?act=profile-xhr&action=dev-autocomplete&q=" +
                        android.net.Uri.encode(query) + "&limit=150";
                Matcher matcher = Pattern.compile("(\\d+)\\|\\|(.*)(\\n|$)")
                        .matcher(Client.getInstance().performGet(url).getResponseBody());
                while (matcher.find()) {
                    ids.add(matcher.group(1));
                    names.add(matcher.group(2));
                }
                return null;
            } catch (Exception ex) {
                return ex;
            }
        }

        @Override
        protected void onPostExecute(Exception error) {
            DeviceEdit owner = ownerRef.get();
            if (owner == null || !isActive(owner.mContext) || !owner.autoComplete.isAttachedToWindow()) return;
            if (!query.equals(owner.requestText)) return;
            owner.loadingResult.setVisibility(View.INVISIBLE);
            if (error != null) {
                AppLog.e(owner.mContext, error);
                return;
            }
            owner.deviceIds.clear();
            owner.deviceIds.addAll(ids);
            owner.deviceNames.clear();
            owner.deviceNames.addAll(names);
            owner.autoCompleteAdapter = new ArrayAdapter<>(owner.mContext, android.R.layout.simple_dropdown_item_1line, owner.deviceNames);
            owner.autoComplete.setAdapter(owner.autoCompleteAdapter);
            owner.autoComplete.showDropDown();
        }
    }

    private static class GetInfoTask extends AsyncTask<Void, Void, Exception> {
        private final java.lang.ref.WeakReference<DeviceEdit> ownerRef;
        private final String url;
        private String mdId = "0";
        private String accessoriesText = "";
        private String deviceId = "";
        private int deviceStatus = 1;
        private String deviceName = "";

        GetInfoTask(DeviceEdit owner) {
            ownerRef = new java.lang.ref.WeakReference<>(owner);
            url = owner.url;
        }

        @Override
        protected Exception doInBackground(Void... params) {
            try {
                String result = Client.getInstance().performGet(url).getResponseBody();
                Matcher matcher = Pattern.compile("md_id_(\\d+)").matcher(result);
                if (matcher.find()) mdId = matcher.group(1);
                matcher = Pattern.compile("<text.*>(.*)<[\\S\\s]*getDev\\((\\d+)").matcher(result);
                if (matcher.find()) {
                    accessoriesText = matcher.group(1);
                    deviceId = matcher.group(2);
                    matcher = Pattern.compile("value=\"(\\d)\" selected").matcher(result);
                    if (matcher.find()) deviceStatus = Integer.parseInt(matcher.group(1));
                    result = Client.getInstance().performGet("https://" + App.Host +
                            "/forum/index.php?act=profile-xhr&action=dev-id-mod&dev_id=" + deviceId + "&dev_mod=").getResponseBody();
                    matcher = Pattern.compile("\\d+\\|\\|(.*)").matcher(result);
                    if (matcher.find()) deviceName = matcher.group(1);
                }
                return null;
            } catch (Exception ex) { return ex; }
        }

        @Override
        protected void onPostExecute(Exception error) {
            DeviceEdit owner = ownerRef.get();
            if (owner == null || !isActive(owner.mContext) || !owner.autoComplete.isAttachedToWindow()) return;
            owner.loadingContent.setVisibility(View.GONE);
            if (error != null) {
                AppLog.e(owner.mContext, error);
                return;
            }
            owner.mdId = mdId;
            owner.accessoriesText = accessoriesText;
            owner.deviceId = deviceId;
            owner.deviceStatus = deviceStatus;
            owner.deviceName = deviceName;
            owner.autoComplete.setText(deviceName);
            owner.accessories.setText(accessoriesText);
            owner.spinner.setSelection(deviceStatus);
            owner.content.setVisibility(View.VISIBLE);
        }
    }

    private static class EditDeviceTask extends AsyncTask<Void, Void, Exception> {
        private final java.lang.ref.WeakReference<MainActivity> activityRef;
        private final String parentTag;
        private final Map<String, String> additionalHeaders = new HashMap<>();
        private MaterialDialog dialog;

        EditDeviceTask(DeviceEdit owner) {
            activityRef = new java.lang.ref.WeakReference<>((MainActivity) owner.mContext);
            parentTag = owner.parentTag;
            additionalHeaders.put("auth_key", Client.getInstance().getAuthKey());
            additionalHeaders.put("md_id", owner.mdId);
            additionalHeaders.put("dev_id", owner.deviceId);
            additionalHeaders.put("dev_mod", "");
            additionalHeaders.put("accessories", owner.accessories.getText().toString());
            additionalHeaders.put("status", String.valueOf(owner.spinner.getSelectedItemPosition()));
            additionalHeaders.put("dochange", owner.isEditDevice
                    ? "%C8%E7%EC%E5%ED%E8%F2%FC+%F3%F1%F2%F0%EE%E9%F1%F2%E2%EE"
                    : "%C4%EE%E1%E0%E2%E8%F2%FC+%F3%F1%F2%F0%EE%E9%F1%F2%E2%EE");
        }

        @Override
        protected void onPreExecute() {
            MainActivity activity = activityRef.get();
            if (!isActive(activity)) { cancel(false); return; }
            dialog = new MaterialDialog.Builder(activity).progress(true, 0).content("Отправка данных").build();
            dialog.show();
        }

        @Override
        protected Exception doInBackground(Void... params) {
            try {
                ru.slartus.http.AppResponse response = Client.getInstance().performPost("https://" + App.Host +
                        "/forum/index.php?act=profile-xhr&action=device", additionalHeaders);
                if (response.getCode() < 200 || response.getCode() >= 300)
                    throw new java.io.IOException("HTTP " + response.getCode());
                return null;
            } catch (Exception ex) { return ex; }
        }

        @Override
        protected void onPostExecute(Exception error) {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
            dialog = null;
            MainActivity activity = activityRef.get();
            if (!isActive(activity)) return;
            if (error != null) {
                AppLog.e(activity, error);
                return;
            }
            Toast.makeText(activity, "Данные отправлены", Toast.LENGTH_SHORT).show();
            androidx.fragment.app.Fragment fragment = activity.getSupportFragmentManager().findFragmentByTag(parentTag);
            if (fragment instanceof ProfileFragment) ((ProfileFragment) fragment).startLoadData();
        }

        @Override
        protected void onCancelled() {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
            dialog = null;
        }
    }
}
