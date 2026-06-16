package io.heckel.ntfy.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.heckel.ntfy.R
import io.heckel.ntfy.db.ConnectionState
import io.heckel.ntfy.db.Server
import io.heckel.ntfy.db.Subscription
import io.heckel.ntfy.util.shortUrl

data class ServerWithStatus(
    val server: Server,
    val newCount: Int,
    val connectionState: ConnectionState
)

class ServerListAdapter(
    private val onClick: (Server) -> Unit,
    private val onLongClick: (Server) -> Unit
) : ListAdapter<ServerWithStatus, ServerListAdapter.ServerViewHolder>(ServerDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServerViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.fragment_server_list_item, parent, false)
        return ServerViewHolder(view, onClick, onLongClick)
    }

    override fun onBindViewHolder(holder: ServerViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ServerViewHolder(
        itemView: View,
        private val onClick: (Server) -> Unit,
        private val onLongClick: (Server) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val icon: View = itemView.findViewById(R.id.server_item_icon)
        private val nameView: TextView = itemView.findViewById(R.id.server_item_name)
        private val urlView: TextView = itemView.findViewById(R.id.server_item_url)
        private val newView: TextView = itemView.findViewById(R.id.server_item_new)

        fun bind(item: ServerWithStatus) {
            val context = itemView.context
            nameView.text = item.server.displayName
            urlView.text = shortUrl(item.server.baseUrl)

            val dotColor = when (item.connectionState) {
                ConnectionState.CONNECTED -> ContextCompat.getColor(context, R.color.md_theme_primary)
                ConnectionState.CONNECTING -> ContextCompat.getColor(context, R.color.md_theme_primaryContainer)
                ConnectionState.NOT_APPLICABLE -> ContextCompat.getColor(context, android.R.color.darker_gray)
            }
            icon.background?.setTint(dotColor)

            if (item.newCount > 0) {
                newView.visibility = View.VISIBLE
                newView.text = if (item.newCount > 99) "99+" else item.newCount.toString()
                newView.background?.setTint(ContextCompat.getColor(context, R.color.md_theme_primary))
            } else {
                newView.visibility = View.GONE
            }

            itemView.setOnClickListener { onClick(item.server) }
            itemView.setOnLongClickListener { onLongClick(item.server); true }
        }
    }

    object ServerDiff : DiffUtil.ItemCallback<ServerWithStatus>() {
        override fun areItemsTheSame(a: ServerWithStatus, b: ServerWithStatus) =
            a.server.baseUrl == b.server.baseUrl

        override fun areContentsTheSame(a: ServerWithStatus, b: ServerWithStatus) = a == b
    }
}
