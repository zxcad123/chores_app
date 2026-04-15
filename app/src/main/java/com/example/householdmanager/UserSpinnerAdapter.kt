package com.example.householdmanager

import android.content.Context
import android.widget.ArrayAdapter

class UserSpinnerAdapter(
    context: Context,
    users: List<User>
) : ArrayAdapter<String>(
    context,
    android.R.layout.simple_spinner_item,
    users.map { it.name }
) {
    init {
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    }
}
