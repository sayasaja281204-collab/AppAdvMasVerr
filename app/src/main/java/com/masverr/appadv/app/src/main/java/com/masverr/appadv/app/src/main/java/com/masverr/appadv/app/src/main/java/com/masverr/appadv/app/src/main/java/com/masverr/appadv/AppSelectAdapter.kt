package com.masverr.appadv

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.RecyclerView
import java.util.Collections

class AppSelectAdapter(
    private val items: MutableList<AppInfo>,
    private val onSelectionChanged: () -> Unit
) : RecyclerView.Adapter<AppSelectAdapter.VH>() {

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.imgAppIcon)
        val name: TextView  = view.findViewById(R.id.tvAppName)
        val pkg: TextView   = view.findViewById(R.id.tvAppPkg)
        val check: CheckBox = view.findViewById(R.id.cbApp)
        val drag: ImageView = view.findViewById(R.id.imgDrag)
        val badge: TextView = view.findViewById(R.id.tvOrder)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, pos: Int) {
        val item = items[pos]
        try {
            val ai = h.itemView.context.packageManager.getApplicationInfo(item.packageName, 0)
            h.icon.setImageDrawable(h.itemView.context.packageManager.getApplicationIcon(ai))
        } catch (_: Exception) {
            h.icon.setImageResource(android.R.drawable.sym_def_app_icon)
        }
        h.name.text = item.name
        h.pkg.text  = item.packageName

        h.check.setOnCheckedChangeListener(null)
        h.check.isChecked = item.selected
        if (item.selected) {
            val selOrder = items.filter { it.selected }.sortedBy { it.order }.indexOf(item) + 1
            h.badge.text = selOrder.toString()
            h.badge.visibility = View.VISIBLE
        } else {
            h.badge.visibility = View.GONE
        }

        h.check.setOnCheckedChangeListener { _, checked ->
            item.selected = checked
            if (!checked) item.order = -1
            else item.order = items.filter { it.selected }.size
            onSelectionChanged()
            notifyDataSetChanged()
        }

        h.itemView.setOnClickListener {
            h.check.isChecked = !h.check.isChecked
        }

        h.drag.visibility = if (item.selected) View.VISIBLE else View.INVISIBLE
    }

    override fun getItemCount() = items.size

    fun moveItem(from: Int, to: Int) {
        Collections.swap(items, from, to)
        notifyItemMoved(from, to)
    }

    fun getSelectedPackages(): List<String> =
        items.filter { it.selected }.sortedBy { it.order }.map { it.packageName }
}
