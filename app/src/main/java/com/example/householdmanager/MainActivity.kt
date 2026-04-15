package com.example.householdmanager

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.householdmanager.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private var loggedInUserId: Long? = null
    private var loggedInUserName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // NightlyChoreScheduler.schedule(this)
        // HouseholdDbHelper(this).syncHouseholdState()
        loggedInUserId = intent.getLongExtra(EXTRA_LOGGED_IN_USER_ID, -1L).takeIf { it != -1L }
        loggedInUserName = intent.getStringExtra(EXTRA_LOGGED_IN_USER_NAME)

        binding.viewPager.adapter = MainPagerAdapter(this)
    }

    fun getLoggedInUserId(): Long? = loggedInUserId

    fun getLoggedInUserName(): String? = loggedInUserName

    companion object {
        const val EXTRA_LOGGED_IN_USER_ID = "extra_logged_in_user_id"
        const val EXTRA_LOGGED_IN_USER_NAME = "extra_logged_in_user_name"
    }
}