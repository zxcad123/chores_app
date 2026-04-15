package com.example.householdmanager

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.householdmanager.databinding.ItemChoreBinding

class ChoreAdapter(
    private var items: List<Chore>,
    private val loggedInUserId: () -> Long?,
    private val onClaimClick: (Chore) -> Unit,
    private val onCompleteClick: (Chore) -> Unit,
    private val showActions: Boolean
) : RecyclerView.Adapter<ChoreAdapter.ChoreViewHolder>() {

    fun updateData(newItems: List<Chore>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChoreViewHolder {
        val binding = ItemChoreBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ChoreViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChoreViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ChoreViewHolder(
        private val binding: ItemChoreBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(chore: Chore) {
            binding.tvChoreTitle.text = chore.title
            binding.tvChoreMeta.text = buildMetaText(chore)

            if (!showActions || chore.isDone) {
                binding.btnClaim.visibility = View.GONE
                binding.btnComplete.visibility = View.GONE
                return
            }

            val currentUserId = loggedInUserId()
            val canComplete = chore.assignedUserId == currentUserId && currentUserId != null

            binding.btnClaim.visibility = View.VISIBLE
            binding.btnClaim.isEnabled = currentUserId != null
            binding.btnClaim.setOnClickListener { onClaimClick(chore) }

            binding.btnComplete.visibility = View.VISIBLE
            binding.btnComplete.isEnabled = canComplete
            binding.btnComplete.text = if (canComplete) {
                binding.root.context.getString(R.string.action_complete)
            } else {
                binding.root.context.getString(R.string.status_waiting_for_owner)
            }
            binding.btnComplete.setOnClickListener(if (canComplete) {
                View.OnClickListener { onCompleteClick(chore) }
            } else {
                null
            })
        }

        private fun buildMetaText(chore: Chore): String {
            val ownerText = if (chore.originalOwnerUserName.isNullOrBlank()) {
                "原始責任人：共用家務"
            } else {
                "原始責任人：${chore.originalOwnerUserName}"
            }
            val assigneeText = if (chore.assignedUserName.isNullOrBlank()) {
                "目前認領人：尚未認領"
            } else {
                "目前認領人：${chore.assignedUserName}"
            }
            val penaltyText = if (chore.penaltyApplied) {
                " • 22:00 已結算"
            } else {
                ""
            }
            return "$ownerText • $assigneeText$penaltyText"
        }
    }
}