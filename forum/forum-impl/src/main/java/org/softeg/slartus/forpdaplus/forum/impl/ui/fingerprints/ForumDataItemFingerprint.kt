package org.softeg.slartus.forpdaplus.forum.impl.ui.fingerprints

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import coil.load
import com.google.android.material.color.MaterialColors

import org.softeg.slartus.forpdaplus.core_lib.ui.adapter.BaseViewHolder
import org.softeg.slartus.forpdaplus.core_lib.ui.adapter.Item
import org.softeg.slartus.forpdaplus.core_lib.ui.adapter.ItemFingerprint
import org.softeg.slartus.forpdaplus.forum.impl.R
import org.softeg.slartus.forpdaplus.forum.impl.databinding.LayoutForumBinding


class ForumDataItemFingerprint(
    private val showImages: Boolean,
    private val onClickListener: (view: View?, item: ForumDataItem) -> Unit,
    private val onLongClickListener: (view: View?, item: ForumDataItem) -> Boolean
) :
    ItemFingerprint<LayoutForumBinding, ForumDataItem> {
    private val diffUtil = object : DiffUtil.ItemCallback<ForumDataItem>() {
        override fun areItemsTheSame(
            oldItem: ForumDataItem,
            newItem: ForumDataItem
        ) = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: ForumDataItem,
            newItem: ForumDataItem
        ) = oldItem == newItem
    }

    override fun getLayoutId() = R.layout.layout_forum

    override fun isRelativeItem(item: Item) = item is ForumDataItem

    override fun getViewHolder(
        layoutInflater: LayoutInflater,
        parent: ViewGroup
    ): BaseViewHolder<LayoutForumBinding, ForumDataItem> {
        val binding = LayoutForumBinding.inflate(layoutInflater, parent, false)
        return ForumDataViewHolder(binding, showImages, onClickListener, onLongClickListener)
    }

    override fun getDiffUtil() = diffUtil
}

class ForumDataViewHolder(
    binding: LayoutForumBinding,
    showImages: Boolean,
    private val onClickListener: (view: View?, item: ForumDataItem) -> Unit,
    private val onLongClickListener: (view: View?, item: ForumDataItem) -> Boolean
) :
    BaseViewHolder<LayoutForumBinding, ForumDataItem>(binding) {
    init {
        binding.iconImageView.isVisible = showImages
        itemView.setOnClickListener { v -> onClickListener(v, item) }
        itemView.setOnLongClickListener { v -> onLongClickListener(v, item) }
    }

    override fun onBind(item: ForumDataItem) {
        super.onBind(item)

        with(binding) {
            titleTextView.text = item.title
            descriptionTextView.text = item.description
            descriptionTextView.isVisible = !item.description.isNullOrEmpty()
            if (iconImageView.isVisible) {
                val categoryIcon = when (item.id) {
                    "200" -> R.drawable.category_admin
                    "281" -> R.drawable.category_android
                    "295" -> R.drawable.category_phone
                    "442" -> R.drawable.category_layers
                    "103" -> R.drawable.category_media
                    "763" -> R.drawable.category_watch
                    "202" -> R.drawable.category_devices
                    "607" -> R.drawable.category_computer
                    "236" -> R.drawable.category_navigation
                    "203" -> R.drawable.category_more
                    "256" -> R.drawable.category_market
                    else -> null
                }
                if (categoryIcon != null) {
                    iconImageView.imageTintList = ColorStateList.valueOf(
                        MaterialColors.getColor(iconImageView, com.google.android.material.R.attr.colorOnSecondaryContainer)
                    )
                    iconImageView.load(categoryIcon)
                } else {
                    iconImageView.imageTintList = null
                    iconImageView.load(item.iconUrl) {
                        placeholder(R.drawable.category_folder)
                        fallback(R.drawable.category_folder)
                        error(R.drawable.category_folder)
                    }
                }
            }
        }
    }
}

data class ForumDataItem(
    val id: String?,
    val title: String?,
    val description: String?,
    val iconUrl: String?,
    val isHasForums: Boolean
) : Item
