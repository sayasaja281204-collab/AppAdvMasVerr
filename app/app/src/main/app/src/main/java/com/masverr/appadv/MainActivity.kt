package com.masverr.appadv

import android.app.AlertDialog
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.*
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var adapter: AppSelectAdapter
    private val allApps = mutableListOf<AppInfo>()
    private val displayApps = mutableListOf<AppInfo>()

    private lateinit var rvApps: RecyclerView
    private lateinit var etSearch: TextInputEditText
    private lateinit var tvInterval: TextView
    private lateinit var tvSelectedCount: TextView
    private lateinit var btnStart: MaterialButton
    private lateinit var btnStop: MaterialButton
    private lateinit var layoutHome: View
    private lateinit var layoutSets: View
    private lateinit var layoutAbout: View
    private lateinit var rvSets: RecyclerView
    private lateinit var cardStatus: MaterialCardView
    private lateinit var tvStatusApp: TextView
    private lateinit var tvStatusNext: TextView
    private lateinit var switchPauseScreen: Switch

    private var intervalSeconds = 30
    private var currentTab = 0

    companion object {
        const val REQ_OVERLAY = 1001
        const val REQ_BATTERY = 1002
        const val REQ_NOTIF   = 1003
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsManager(this)
        intervalSeconds = prefs.intervalSeconds

        bindViews()
        setupBottomNav()
        loadApps()
        checkPermissions()
        setupIntervalButtons()
        setupSearch()
        setupStartStop()
        updateIntervalDisplay()
        showTab(0)
    }

    private fun bindViews() {
        rvApps          = findViewById(R.id.rvApps)
        etSearch        = findViewById(R.id.etSearch)
        tvInterval      = findViewById(R.id.tvInterval)
        tvSelectedCount = findViewById(R.id.tvSelectedCount)
        btnStart        = findViewById(R.id.btnStart)
        btnStop         = findViewById(R.id.btnStop)
        layoutHome      = findViewById(R.id.layoutHome)
        layoutSets      = findViewById(R.id.layoutSets)
        layoutAbout     = findViewById(R.id.layoutAbout)
        rvSets          = findViewById(R.id.rvSets)
        cardStatus      = findViewById(R.id.cardStatus)
        tvStatusApp     = findViewById(R.id.tvStatusApp)
        tvStatusNext    = findViewById(R.id.tvStatusNext)
        switchPauseScreen = findViewById(R.id.switchPauseScreen)
        switchPauseScreen.isChecked = prefs.pauseOnScreenOff
        switchPauseScreen.setOnCheckedChangeListener { _, c -> prefs.pauseOnScreenOff = c }
    }

    private fun setupBottomNav() {
        val nav = findViewById
