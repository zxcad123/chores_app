package com.example.householdmanager

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.householdmanager.databinding.ItemRankingBinding

class RankingAdapter(
    private var items: List<User>
) : RecyclerView.Adapter<RankingAdapter.RankingViewHolder>() {

    fun updateData(newItems: List<User>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RankingViewHolder {
        val binding = ItemRankingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RankingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RankingViewHolder, position: Int) {
        holder.bind(position + 1, items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class RankingViewHolder(
        private val binding: ItemRankingBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(rank: Int, user: User) {
            binding.tvRank.text = "#$rank"
            binding.tvUserName.text = user.name
            binding.tvScore.text = "${user.score} 分"
        }
    }
}