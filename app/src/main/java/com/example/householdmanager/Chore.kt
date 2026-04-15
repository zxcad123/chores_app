package com.example.householdmanager

data class Chore(
    val id: Long,
    val title: String,
    val choreDate: String,
    val originalOwnerUserId: Long?,
    val originalOwnerUserName: String?,
    val assignedUserId: Long?,
    val assignedUserName: String?,
    val isDedicated: Boolean,
    val isDone: Boolean,
    val penaltyApplied: Boolean,
    val penaltyUserId: Long?
)