package com.example.tvlauncher

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class AppAdapter(
    private val isHorizontalRail: Boolean,
    private val onClick: (AppItem) -> Unit,
    private val onLongClick: (AppItem) -> Unit,
    private val onFocusChanged: (AppItem) -> Unit
) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

    private var items: List<AppItem> = emptyList()
    private var favorites: Set<String> = emptySet()

    init {
        setHasStableIds(true)
    }

    fun submitList(newItems: List<AppItem>, newFavorites: Set<String>) {
        items = newItems
        favorites = newFavorites
        notifyDataSetChanged()
    }

    override fun getItemId(position: Int): Long {
        val item = items[position]
        return "${item.packageName}/${item.activityName}".hashCode().toLong()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        if (isHorizontalRail) {
            val density = parent.resources.displayMetrics.density
            view.layoutParams = RecyclerView.LayoutParams(
                (212 * density).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item, favorites.contains(item.packageName))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cardContainer: View = itemView.findViewById(R.id.cardContainer)
        private val ivBanner: ImageView = itemView.findViewById(R.id.ivBanner)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val ivFavBadge: ImageView = itemView.findViewById(R.id.ivFavBadge)
        private val tvLabel: TextView = itemView.findViewById(R.id.tvAppLabel)

        init {
            cardContainer.outlineProvider = ViewOutlineProvider.BACKGROUND
            cardContainer.clipToOutline = true
        }

        fun bind(item: AppItem, isFav: Boolean) {
            tvLabel.text = item.label
            ivFavBadge.visibility = if (isFav && !isHorizontalRail) View.VISIBLE else View.GONE

            if (item.banner != null) {
                ivBanner.setImageDrawable(item.banner)
                ivBanner.visibility = View.VISIBLE
                ivIcon.visibility = View.GONE
            } else {
                ivBanner.setImageDrawable(null)
                ivBanner.visibility = View.GONE
                ivIcon.setImageDrawable(item.icon)
                ivIcon.visibility = View.VISIBLE
            }

            itemView.setOnClickListener { onClick(item) }
            itemView.setOnLongClickListener {
                onLongClick(item)
                true
            }
            itemView.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_UP && keyCode == KeyEvent.KEYCODE_MENU) {
                    onLongClick(item)
                    true
                } else {
                    false
                }
            }
            itemView.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.07f else 1.0f
                val elevation = if (hasFocus) 18f else 4f
                v.animate().scaleX(scale).scaleY(scale).setDuration(140).start()
                cardContainer.elevation = elevation
                val textColor = if (hasFocus) R.color.text_primary else R.color.text_secondary
                tvLabel.setTextColor(ContextCompat.getColor(v.context, textColor))
                if (hasFocus) onFocusChanged(item)
            }
        }
    }
}
