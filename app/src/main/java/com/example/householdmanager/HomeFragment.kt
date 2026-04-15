package com.example.householdmanager

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.householdmanager.databinding.FragmentHomeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var dbHelper: HouseholdDbHelper
    private lateinit var pendingChoreAdapter: ChoreAdapter
    private lateinit var completedChoreAdapter: ChoreAdapter
    private lateinit var rankingAdapter: RankingAdapter

    private var users: List<User> = emptyList()
    private var selectedPenaltyUserId: Long? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dbHelper = HouseholdDbHelper(requireContext())
        setupRecyclerViews()
        setupActions()
    }

    override fun onResume() {
        super.onResume()
        refreshScreen()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupRecyclerViews() {
        pendingChoreAdapter = ChoreAdapter(
            items = emptyList(),
            loggedInUserId = { getSessionUserId() },
            onClaimClick = { chore -> claimChore(chore) },
            onCompleteClick = { chore -> completeChore(chore) },
            showActions = true
        )
        binding.rvPendingChores.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPendingChores.adapter = pendingChoreAdapter

        completedChoreAdapter = ChoreAdapter(
            items = emptyList(),
            loggedInUserId = { getSessionUserId() },
            onClaimClick = { },
            onCompleteClick = { },
            showActions = false
        )
        binding.rvCompletedChores.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCompletedChores.adapter = completedChoreAdapter

        rankingAdapter = RankingAdapter(emptyList())
        binding.rvRanking.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRanking.adapter = rankingAdapter
    }

    private fun setupActions() {
        binding.spinnerPenaltyUsers.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedPenaltyUserId = users.getOrNull(position)?.id
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                selectedPenaltyUserId = null
            }
        }

        binding.btnDeductScore.setOnClickListener {
            val selectedIndex = binding.spinnerPenaltyUsers.selectedItemPosition
            val penaltyText = binding.etPenalty.text.toString().trim()
            val penalty = penaltyText.toIntOrNull()

            if (selectedIndex == -1 || users.isEmpty()) {
                toast("請先選擇家庭成員")
                return@setOnClickListener
            }
            if (penalty == null || penalty <= 0) {
                binding.etPenalty.error = "請輸入正整數"
                return@setOnClickListener
            }

            dbHelper.adjustUserScore(users[selectedIndex].id, -penalty)
            binding.etPenalty.text?.clear()
            toast("已扣 ${users[selectedIndex].name} $penalty 分")
            refreshScreen()
        }

        binding.btnAddChore.setOnClickListener {
            showAddChoreDialog()
        }
    }

    private fun showAddChoreDialog() {
        val input = EditText(requireContext()).apply {
            hint = getString(R.string.hint_new_chore)
            setSingleLine()
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_add_chore_title)
            .setView(input)
            .setPositiveButton(R.string.action_confirm) { dialog, _ ->
                val title = input.text.toString().trim()
                if (title.isBlank()) {
                    toast("請輸入家務名稱")
                } else {
                    val created = dbHelper.addSharedChoreTemplate(title)
                    if (created) {
                        toast("已新增家務：$title")
                        refreshScreen()
                    } else {
                        toast("這個家務已存在")
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun claimChore(chore: Chore) {
        val currentUserId = getSessionUserId()
        val currentUserName = getSessionUserName()
        if (currentUserId == null || currentUserName.isNullOrBlank()) {
            toast("請先登入後再認領家務")
            return
        }

        val claimed = dbHelper.claimChore(chore.id, currentUserId)
        if (claimed) {
            toast("$currentUserName 已接手 ${chore.title}")
        } else {
            toast("這個家務目前無法接手")
        }
        refreshScreen()
    }

    private fun completeChore(chore: Chore) {
        val currentUserId = getSessionUserId()
        val currentUserName = getSessionUserName()
        if (currentUserId == null || currentUserName.isNullOrBlank()) {
            toast("請先登入後再完成家務")
            return
        }
        if (chore.assignedUserId != currentUserId) {
            toast("只能完成目前由自己認領的家務")
            return
        }

        val completed = dbHelper.markChoreDone(chore.id, currentUserId)
        if (completed) {
            toast("$currentUserName 完成 ${chore.title}")
        } else {
            toast("這個家務目前無法完成，請重新整理後再試")
        }
        refreshScreen()
    }

    private fun refreshScreen() {
        dbHelper.syncHouseholdState()
        users = dbHelper.getUsersOrderedByScore()
        binding.spinnerPenaltyUsers.adapter = UserSpinnerAdapter(requireContext(), users)

        val sessionUserId = getSessionUserId()
        val penaltyIndex = users.indexOfFirst { it.id == (selectedPenaltyUserId ?: sessionUserId) }.takeIf { it >= 0 } ?: 0
        if (users.isNotEmpty()) {
            binding.spinnerPenaltyUsers.setSelection(penaltyIndex)
            selectedPenaltyUserId = users[penaltyIndex].id
        } else {
            selectedPenaltyUserId = null
        }

        binding.tvWelcomeUser.text = if (getSessionUserName().isNullOrBlank()) {
            getString(R.string.welcome_guest)
        } else {
            getString(R.string.welcome_user, getSessionUserName())
        }
        binding.tvMonthlySummary.text = getString(R.string.monthly_summary)
        pendingChoreAdapter.updateData(dbHelper.getTodayPendingChores())
        completedChoreAdapter.updateData(dbHelper.getTodayCompletedChores())
        rankingAdapter.updateData(users)
    }

    private fun getSessionUserId(): Long? = (activity as? MainActivity)?.getLoggedInUserId()

    private fun getSessionUserName(): String? = (activity as? MainActivity)?.getLoggedInUserName()

    private fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }
}