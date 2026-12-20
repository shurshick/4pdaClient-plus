package org.softeg.slartus.forpdaplus.listfragments.adapters;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.BaseAdapter;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import com.google.android.material.color.MaterialColors;

import org.softeg.slartus.forpdaapi.FavTopic;
import org.softeg.slartus.forpdaapi.IListItem;
import org.softeg.slartus.forpdaapi.Topic;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.R;

import java.util.ArrayList;

/*
 * Created by slartus on 21.02.14.
 */
public class ListAdapter extends BaseAdapter implements Filterable {
    private final LayoutInflater mInflater;
    protected ArrayList<? extends IListItem> mData;
    private final boolean showSubMain;


    public ListAdapter(Context context, ArrayList<? extends IListItem> data, boolean showSubMain) {
        mInflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        mData = data;
        this.showSubMain = showSubMain;
    }

    public void setData(ArrayList<? extends IListItem> data) {
        mData = data;

    }

    @Override
    public int getCount() {
        return mData == null ? 0 : mData.size();
    }

    @Override
    public Object getItem(int i) {
        return mData.get(i);
    }

    @Override
    public long getItemId(int i) {
        return i;
    }

    private final int ITEM_TYPE = 0;
    private final int ITEM_NEW_TYPE = 1;
    private final int ITEM_OLD_TYPE = 2;

    private final int ITEM_PROGRESS_TYPE = 3;
    private final int ITEM_PROGRESS_NEW_TYPE = 4;
    private final int ITEM_PROGRESS_OLD_TYPE = 5;

    @Override
    public int getItemViewType(int position) {
        IListItem topic = mData.get(position);
        if (topic.isInProgress()) {
            switch (topic.getState()) {
                case IListItem.STATE_GREEN:
                    return ITEM_PROGRESS_NEW_TYPE;
                case IListItem.STATE_RED:
                    return ITEM_PROGRESS_OLD_TYPE;
                default:
                    return ITEM_PROGRESS_TYPE;
            }
        } else {
            switch (topic.getState()) {
                case IListItem.STATE_GREEN:
                    return ITEM_NEW_TYPE;
                case IListItem.STATE_RED:
                    return ITEM_OLD_TYPE;
                default:
                    return ITEM_TYPE;
            }
        }
    }

    @Override
    public int getViewTypeCount() {
        return 6;
    }

    @Override
    public android.view.View getView(int position, android.view.View view, android.view.ViewGroup parent) {
        final ViewHolder holder;
        if (view == null) {
            switch (getItemViewType(position)) {
                case ITEM_TYPE:
                    view = mInflater.inflate(R.layout.list_item, parent, false);
                    break;
                case ITEM_NEW_TYPE:
                    view = mInflater.inflate(R.layout.list_item_green, parent, false);
                    break;
                case ITEM_OLD_TYPE:
                    view = mInflater.inflate(R.layout.list_item_red, parent, false);
                    break;
                case ITEM_PROGRESS_TYPE:
                    view = mInflater.inflate(R.layout.list_item_progress, parent, false);
                    break;
                case ITEM_PROGRESS_NEW_TYPE:
                    view = mInflater.inflate(R.layout.list_item_progress_green, parent, false);
                    break;
                case ITEM_PROGRESS_OLD_TYPE:
                    view = mInflater.inflate(R.layout.list_item_progress_red, parent, false);
                    break;
            }

            holder = new ViewHolder();
            assert view != null;
            holder.Flag = view.findViewById(R.id.imgFlag);
            holder.TopLeft = view.findViewById(R.id.txtTopLeft);
            holder.TopRight = view.findViewById(R.id.txtTopRight);
            holder.Main = view.findViewById(R.id.txtMain);
            holder.defaultTextColor = holder.Main.getTextColors();
            holder.defaultTypeface = holder.Main.getTypeface();
            holder.SubMain = view.findViewById(R.id.txtSubMain);
            holder.progress = view.findViewById(R.id.progressBar);
            holder.isPinned = view.findViewById(R.id.pinned);
            view.setTag(holder);

        } else {
            holder = (ViewHolder) view.getTag();
        }
        IListItem topic = mData.get(position);
        holder.TopLeft.setText(topic.getTopLeft());
        holder.TopRight.setText(topic.getTopRight());
        holder.Main.setText(topic.getMain());

        if (topic instanceof Topic) {
            boolean unread = topic.getState() == IListItem.STATE_GREEN;
            int accent = MaterialColors.getColor(view, androidx.appcompat.R.attr.colorPrimary);
            int readColor = MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurfaceVariant);
            holder.Main.setTextColor(unread ? accent : readColor);
            holder.Main.setTypeface(holder.defaultTypeface, unread ? Typeface.BOLD : Typeface.NORMAL);
            view.setBackgroundColor(unread ? ColorUtils.setAlphaComponent(accent, 28) : Color.TRANSPARENT);
            ViewCompat.setStateDescription(holder.Main, view.getContext().getString(unread
                    ? R.string.topic_unread : R.string.topic_read));
        } else {
            holder.Main.setTextColor(holder.defaultTextColor);
            holder.Main.setTypeface(holder.defaultTypeface);
            view.setBackgroundColor(Color.TRANSPARENT);
            ViewCompat.setStateDescription(holder.Main, null);
        }

        if (showSubMain && TextUtils.isEmpty(topic.getSubMain())) {
            holder.SubMain.setVisibility(View.GONE);
        } else {
            holder.SubMain.setVisibility(View.VISIBLE);
            holder.SubMain.setText(topic.getSubMain());
        }
        setVisibility(holder.progress, topic.isInProgress() ? View.VISIBLE : View.INVISIBLE);
        setVisibility(holder.isPinned, topic instanceof FavTopic && Boolean.TRUE.equals(((FavTopic) topic).isPinned())
                ? View.VISIBLE : View.GONE);

        switch (topic.getState()) {
            case IListItem.STATE_GREEN:
                if (topic instanceof Topic || App.getInstance().getPreferences().getBoolean("oldIndicator", false)) {
                    setVisibility(holder.Flag, View.VISIBLE);
                    holder.Flag.setBackgroundColor(topic instanceof Topic
                            ? MaterialColors.getColor(view, androidx.appcompat.R.attr.colorPrimary)
                            : App.getContext().getResources().getColor(R.color.new_flag));
                } else setVisibility(holder.Flag, View.INVISIBLE);
                break;
            case IListItem.STATE_RED:
                setVisibility(holder.Flag, View.VISIBLE);
                holder.Flag.setBackgroundColor(App.getContext().getResources().getColor(R.color.old_flag));
                break;
            default:
                setVisibility(holder.Flag, View.INVISIBLE);
        }
        return view;
    }

    private void setVisibility(View v, int visibility) {
        if (v.getVisibility() != visibility)
            v.setVisibility(visibility);
    }

    @Override
    public Filter getFilter() {
        Filter filter = new Filter() {

            @SuppressWarnings("unchecked")
            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                mData = (ArrayList<IListItem>) results.values;
                ListAdapter.super.notifyDataSetChanged();
            }

            @Override
            protected FilterResults performFiltering(CharSequence constraint) {

                FilterResults results = new FilterResults();
                ArrayList<IListItem> FilteredArrayNames = new ArrayList<IListItem>();

                constraint = constraint.toString().toLowerCase(java.util.Locale.ROOT);
                for (int i = 0; i < mData.size(); i++) {
                    IListItem item = mData.get(i);
                    if (item.getMain().toString().contains(constraint)) {
                        FilteredArrayNames.add(item);
                    }
                }

                results.count = FilteredArrayNames.size();
                results.values = FilteredArrayNames;

                return results;
            }
        };

        return filter;
    }


    @Override
    public void notifyDataSetChanged() {

        super.notifyDataSetChanged();

    }

    static class ViewHolder {
        LinearLayout Flag;
        View progress;
        TextView TopLeft;
        TextView TopRight;
        TextView Main;
        ColorStateList defaultTextColor;
        Typeface defaultTypeface;
        TextView SubMain;
        View isPinned;
    }
}
