package org.softeg.slartus.forpdaplus.listfragments.news;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.nostra13.universalimageloader.core.ImageLoader;
import com.nostra13.universalimageloader.core.imageaware.ImageViewAware;

import org.softeg.slartus.forpdaapi.News;
import org.softeg.slartus.forpdaapi.IListItem;
import org.softeg.slartus.forpdaplus.App;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.prefs.Preferences;

import java.util.ArrayList;

/**
 * Created by slartus on 20.02.14.
 */
public class NewsListAdapter extends BaseAdapter {
    private ArrayList<? extends IListItem> newsList;

    final LayoutInflater inflater;
    private final ImageLoader imageLoader;
    private Boolean mLoadImages;
    private int mNewsListRowId;

    public NewsListAdapter(Context context, ArrayList<? extends IListItem> newsList, ImageLoader imageLoader) {
        inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        mNewsListRowId = Preferences.News.List.getNewsListViewId();
        this.imageLoader = imageLoader;
        this.newsList = newsList;
        mLoadImages = Preferences.News.List.isLoadImages();
    }

    @Override
    public void notifyDataSetChanged() {

        mLoadImages = Preferences.News.List.isLoadImages();
        mNewsListRowId = Preferences.News.List.getNewsListViewId();
        super.notifyDataSetChanged();
    }

    public void setData(ArrayList<? extends IListItem> data) {
        this.newsList = data;
    }

    @Override
    public int getCount() {
        return newsList.size();
    }

    @Override
    public Object getItem(int p1) {
        return newsList.get(p1);
    }

    @Override
    public long getItemId(int p1) {
        return p1;
    }

    @Override
    public View getView(int position, View view, ViewGroup parent) {
        final ViewHolder holder;
        View rowView = view;
        if (rowView == null || rowView.getId() != mNewsListRowId) {
            rowView = inflater.inflate(mNewsListRowId, parent, false);
            holder = new ViewHolder();
            assert rowView != null;
            rowView.setId(mNewsListRowId);
            holder.image_panel = rowView.findViewById(R.id.image_panel);
            holder.imageImage = rowView.findViewById(R.id.imageImage);

            holder.textSource = rowView.findViewById(R.id.textSource);
            holder.textComments = rowView.findViewById(R.id.textComments);
            holder.textTag = rowView.findViewById(R.id.textTag);

            holder.textAuthor = rowView.findViewById(R.id.textAvtor);
            holder.textDate = rowView.findViewById(R.id.textDate);
            holder.textDescription = rowView.findViewById(R.id.textDescription);
            holder.textTitle = rowView.findViewById(R.id.textTitle);
            rowView.setTag(holder);
        } else {
            holder = (ViewHolder) rowView.getTag();
        }
        final News data = (News) newsList.get(position);
        if (holder.textComments != null)
            holder.textComments.setText(String.valueOf(data.getCommentsCount()));
        if (holder.textAuthor != null) {
            holder.textAuthor.setText(data.getAuthor());
            holder.textAuthor.setVisibility(TextUtils.isEmpty(data.getAuthor()) ? View.GONE : View.VISIBLE);
        }
        if (holder.textDate != null)
            holder.textDate.setText(data.getNewsDate());
        if (holder.textDescription != null) {
            holder.textDescription.setText(data.getDescription());
            holder.textDescription.setVisibility(TextUtils.isEmpty(data.getDescription()) ? View.GONE : View.VISIBLE);
        }
        if (holder.textTitle != null)
            holder.textTitle.setText(data.getTitle());

        boolean showImage = mLoadImages && data.getImgUrl() != null
                && !TextUtils.isEmpty(data.getImgUrl());
        if (holder.image_panel != null) {
            holder.image_panel.setVisibility(showImage ? View.VISIBLE : View.GONE);
        }
        if (holder.imageImage != null) {
            if (showImage) {
                imageLoader.displayImage(data.getImgUrl().toString(), new ImageViewAware(holder.imageImage, false));
            } else {
                imageLoader.cancelDisplayTask(holder.imageImage);
                holder.imageImage.setImageDrawable(null);
            }
        }
        if (holder.textTag != null) {
            holder.textTag.setText(data.getTagTitle());
            holder.textTag.setVisibility(TextUtils.isEmpty(data.getTagTitle()) ? View.GONE : View.VISIBLE);
        }
        if (holder.textSource != null) {
            boolean showSource = !TextUtils.isEmpty(data.getSourceTitle());
            holder.textSource.setVisibility(showSource ? View.VISIBLE : View.GONE);
            if (showSource) {
                holder.textSource.setText(App.getContext().getString(R.string.source).concat(": ").concat(data.getSourceTitle().toString()));
            }
        }

        return rowView;
    }
    public static class ViewHolder {
        public View image_panel;
        public ImageView imageImage;
        public TextView textTitle;
        public TextView textDate;
        public TextView textDescription;
        public TextView textAuthor;
        public TextView textTag;
        public TextView textComments;
        public TextView textSource;
    }
}

