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
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home  -> { showTab(0); true }
                R.id.nav_sets  -> { showTab(1); loadSetsUI(); true }
                R.id.nav_about -> { showTab(2); true }
                else -> false
            }
        }
    }

    private fun showTab(tab: Int) {
        currentTab = tab
        layoutHome.visibility  = if (tab == 0) View.VISIBLE else View.GONE
        layoutSets.visibility  = if (tab == 1) View.VISIBLE else View.GONE
        layoutAbout.visibility = if (tab == 2) View.VISIBLE else View.GONE
    }

    private fun loadApps() {
        Thread {
            val pm = packageManager
            val saved = prefs.loadSelectedApps()
            val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val list = pm.queryIntentActivities(launchIntent, 0)
                .map {
                    val pkg = it.activityInfo.packageName
                    AppInfo(
                        name = pm.getApplicationLabel(it.activityInfo.applicationInfo).toString(),
                        packageName = pkg,
                        selected = pkg in saved,
                        order = saved.indexOf(pkg).takeIf { i -> i >= 0 } ?: -1
                    )
                }
                .filter { it.packageName != packageName }
                .sortedWith(compareBy({ !it.selected }, { it.name.lowercase() }))

            runOnUiThread {
                allApps.clear()
                allApps.addAll(list)
                displayApps.clear()
                displayApps.addAll(list)
                setupRecycler()
                updateSelectedCount()
            }
        }.start()
    }

    private fun setupRecycler() {
        adapter = AppSelectAdapter(displayApps) {
            syncSelectionToAll()
            updateSelectedCount()
            prefs.saveSelectedApps(adapter.getSelectedPackages())
        }
        rvApps.layoutManager = LinearLayoutManager(this)
        rvApps.adapter = adapter

        val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0
        ) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                adapter.moveItem(vh.adapterPosition, target.adapterPosition)
                return true
            }
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {}
            override fun isLongPressDragEnabled() = false
        })
        touchHelper.attachToRecyclerView(rvApps)
    }

    private fun syncSelectionToAll() {
        displayApps.forEach { d ->
            allApps.find { it.packageName == d.packageName }?.apply {
                selected = d.selected
                order = d.order
            }
        }
    }

    private fun setupSearch() {
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.lowercase() ?: ""
                displayApps.clear()
                displayApps.addAll(
                    if (q.isEmpty()) allApps
                    else allApps.filter { it.name.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                )
                adapter.notifyDataSetChanged()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun setupIntervalButtons() {
        fun setBtn(id: Int, delta: Int) {
            findViewById<View>(id).setOnClickListener {
                intervalSeconds = (intervalSeconds + delta)
                    .coerceIn(SwitcherService.MIN_INTERVAL, SwitcherService.MAX_INTERVAL)
                prefs.intervalSeconds = intervalSeconds
                updateIntervalDisplay()
            }
        }
        setBtn(R.id.btn10s,   10)
        setBtn(R.id.btn30s,   30)
        setBtn(R.id.btn1m,    60)
        setBtn(R.id.btn2m,   120)
        setBtn(R.id.btn5m,   300)
        setBtn(R.id.btnMinus, -10)
        setBtn(R.id.btnPlus,   10)

        findViewById<View>(R.id.btnCustomInterval).setOnClickListener { showCustomIntervalDialog() }
    }

    private fun showCustomIntervalDialog() {
        val et = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            hint = "Detik (5–3600)"
            setText(intervalSeconds.toString())
        }
        AlertDialog.Builder(this)
            .setTitle("Atur interval")
            .setView(et)
            .setPositiveButton("OK") { _, _ ->
                val v = et.text.toString().toIntOrNull() ?: return@setPositiveButton
                intervalSeconds = v.coerceIn(SwitcherService.MIN_INTERVAL, SwitcherService.MAX_INTERVAL)
                prefs.intervalSeconds = intervalSeconds
                updateIntervalDisplay()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun updateIntervalDisplay() {
        tvInterval.text = formatInterval(intervalSeconds)
    }

    private fun formatInterval(sec: Int): String {
        return when {
            sec < 60   -> "${sec}d"
            sec < 3600 -> "${sec / 60}m ${sec % 60}d"
            else       -> "${sec / 3600}j ${(sec % 3600) / 60}m"
        }
    }

    private fun updateSelectedCount() {
        val count = displayApps.count { it.selected }
        tvSelectedCount.text = "$count app dipilih"
        btnStart.isEnabled = count >= 2 && !SwitcherService.isRunning
    }

    private fun setupStartStop() {
        btnStart.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                requestOverlayPermission(); return@setOnClickListener
            }
            val pkgs = adapter.getSelectedPackages()
            if (pkgs.size < 2) {
                Snackbar.make(btnStart, "Pilih minimal 2 aplikasi", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, SwitcherService::class.java).apply {
                action = SwitcherService.ACTION_START
                putStringArrayListExtra(SwitcherService.EXTRA_PACKAGES, ArrayList(pkgs))
                putExtra(SwitcherService.EXTRA_INTERVAL, intervalSeconds)
            }
            startForegroundService(intent)
            updateRunningUI(true)
        }

        btnStop.setOnClickListener {
            startService(Intent(this, SwitcherService::class.java).apply {
                action = SwitcherService.ACTION_STOP
            })
            updateRunningUI(false)
        }

        findViewById<View>(R.id.btnSaveSet).setOnClickListener { showSaveSetDialog() }
    }

    private fun updateRunningUI(running: Boolean) {
        btnStart.isEnabled = !running
        btnStop.isEnabled  = running
        cardStatus.visibility = if (running) View.VISIBLE else View.GONE
    }

    private fun showSaveSetDialog() {
        val pkgs = adapter.getSelectedPackages()
        if (pkgs.size < 2) {
            Snackbar.make(btnStart, "Pilih minimal 2 aplikasi dulu", Snackbar.LENGTH_SHORT).show()
            return
        }
        val et = EditText(this).apply { hint = "Nama set" }
        AlertDialog.Builder(this)
            .setTitle("Simpan sebagai set")
            .setView(et)
            .setPositiveButton("Simpan") { _, _ ->
                val name = et.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                prefs.addSet(AppSet(name, pkgs, intervalSeconds))
                Snackbar.make(btnStart, "Set \"$name\" disimpan", Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun loadSetsUI() {
        val sets = prefs.loadSets()
        val llSets = findViewById<LinearLayout>(R.id.llSets)
        llSets.removeAllViews()
        if (sets.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Belum ada set tersimpan.\nPilih app di tab Utama lalu tekan Simpan Set."
                setPadding(32, 32, 32, 32)
                setTextColor(0xFFAAAAAA.toInt())
            }
            llSets.addView(tv)
            return
        }
        sets.forEach { set ->
            val card = layoutInflater.inflate(R.layout.item_set, llSets, false)
            card.findViewById<TextView>(R.id.tvSetName).text = set.name
            card.findViewById<TextView>(R.id.tvSetDetail).text =
                "${set.packages.size} app • ${formatInterval(set.intervalSeconds)}"
            card.findViewById<View>(R.id.btnSetStart).setOnClickListener {
                if (!Settings.canDrawOverlays(this)) { requestOverlayPermission(); return@setOnClickListener }
                val intent = Intent(this, SwitcherService::class.java).apply {
                    action = SwitcherService.ACTION_START
                    putStringArrayListExtra(SwitcherService.EXTRA_PACKAGES, ArrayList(set.packages))
                    putExtra(SwitcherService.EXTRA_INTERVAL, set.intervalSeconds)
                }
                startForegroundService(intent)
                updateRunningUI(true)
                val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
                nav.selectedItemId = R.id.nav_home
                showTab(0)
                Snackbar.make(llSets, "Set \"${set.name}\" dimulai", Snackbar.LENGTH_SHORT).show()
            }
            card.findViewById<View>(R.id.btnSetDelete).setOnClickListener {
                AlertDialog.Builder(this)
                    .setMessage("Hapus set \"${set.name}\"?")
                    .setPositiveButton("Hapus") { _, _ ->
                        prefs.deleteSet(set.name)
                        loadSetsUI()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
            llSets.addView(card)
        }
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            }
        }
        updateRunningUI(SwitcherService.isRunning)
    }

    private fun requestOverlayPermission() {
        AlertDialog.Builder(this)
            .setTitle("Izin diperlukan")
            .setMessage("App Adv Mas Verr perlu izin 'Tampil di atas app lain' untuk mengganti aplikasi secara otomatis.")
            .setPositiveButton("Buka Pengaturan") { _, _ ->
                startActivityForResult(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                    REQ_OVERLAY
                )
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        updateRunningUI(SwitcherService.isRunning)
        updateSelectedCount()
    }
}
