package com.example.householdmanager

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.householdmanager.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var dbHelper: HouseholdDbHelper
    private var users: List<User> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // NightlyChoreScheduler.schedule(this)
        dbHelper = HouseholdDbHelper(this)
        // dbHelper.syncHouseholdState()
        users = dbHelper.getUsersOrderedByScore()
        binding.spinnerLoginUsers.adapter = UserSpinnerAdapter(this, users)

        binding.btnEnterApp.setOnClickListener {
            val selectedIndex = binding.spinnerLoginUsers.selectedItemPosition
            if (selectedIndex == -1 || users.isEmpty()) {
                Toast.makeText(this, "目前沒有可登入的家庭成員", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedUser = users[selectedIndex]
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_LOGGED_IN_USER_ID, selectedUser.id)
                putExtra(MainActivity.EXTRA_LOGGED_IN_USER_NAME, selectedUser.name)
            }
            startActivity(intent)
            finish()
        }
    }
}