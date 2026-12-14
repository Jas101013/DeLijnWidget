package be.jasper.delijnwidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import be.jasper.delijnwidget.data.BusRoute
import be.jasper.delijnwidget.data.DeLijnApi
import be.jasper.delijnwidget.data.Departure
import be.jasper.delijnwidget.data.RouteStore
import be.jasper.delijnwidget.data.SettingsStore
import be.jasper.delijnwidget.data.StopInfo
import be.jasper.delijnwidget.data.StopStore
import be.jasper.delijnwidget.databinding.ActivityMainBinding
import be.jasper.delijnwidget.widget.HaltCardBinder
import be.jasper.delijnwidget.widget.RouteWidgetProvider
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.tabs.TabLayout
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var stopStore: StopStore
    private lateinit var routeStore: RouteStore
    private lateinit var settingsStore: SettingsStore
    private lateinit var api: DeLijnApi
    private val departureAdapter = DepartureAdapter()
    private val routeAdapter = RouteAdapter(onEdit = ::showAddRouteDialog, onDelete = ::deleteRoute)
    private var selected: StopInfo? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        settingsStore = SettingsStore(this)
        if (!settingsStore.isSetupCompleted()) {
            SetupActivity.start(this)
            finish()
            return
        }

        api = DeLijnApi(this)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        stopStore = StopStore(this)
        routeStore = RouteStore(this)

        setupTabs()

        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = departureAdapter

        binding.routesList.layoutManager = LinearLayoutManager(this)
        binding.routesList.adapter = routeAdapter

        binding.btnSettings.setOnClickListener {
            SetupActivity.start(this)
        }

        StopSearchController(
            activity = this,
            search = binding.search,
            list = binding.list,
            hint = binding.hint,
            nearbyButton = binding.nearbyButton,
            onStopChosen = ::showStop
        ).start()

        binding.refresh.setOnRefreshListener {
            selected?.let { showStop(it) } ?: binding.refresh.post {
                binding.refresh.isRefreshing = false
            }
        }

        binding.btnAddRoute.setOnClickListener { showAddRouteDialog() }

        stopStore.lastStop()?.let(::showStop)
        refreshRoutes()
    }

    private fun setupTabs() {
        val tabHaltes = binding.tabLayout.newTab().setText(R.string.haltes)
        val tabRoutes = binding.tabLayout.newTab().setText(R.string.my_routes)

        binding.tabLayout.addTab(tabHaltes)
        binding.tabLayout.addTab(tabRoutes)

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                if (tab?.position == 1) {
                    binding.haltesContainer.visibility = View.GONE
                    binding.routesContainer.visibility = View.VISIBLE
                    refreshRoutes()
                } else {
                    binding.haltesContainer.visibility = View.VISIBLE
                    binding.routesContainer.visibility = View.GONE
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })
    }

    private fun showStop(stop: StopInfo) {
        selected = stop
        stopStore.saveWidgetStop(-1, stop)
        binding.title.text = stop.name
        binding.hint.text = getString(R.string.add_widget)
        binding.refresh.isRefreshing = true
        thread {
            val result = runCatching { api.departures(stop.entityNumber, stop.stopNumber, 8) }
            runOnUiThread {
                binding.refresh.isRefreshing = false
                result.onSuccess { departures ->
                    binding.list.adapter = departureAdapter
                    departureAdapter.submit(stop.name, departures)
                    if (departures.isEmpty()) {
                        Toast.makeText(this, R.string.no_departures, Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    Toast.makeText(this, R.string.api_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun refreshRoutes() {
        val routes = routeStore.getRoutes()
        routeAdapter.submit(routes)
        if (routes.isEmpty()) {
            binding.emptyRoutesHint.visibility = View.VISIBLE
            binding.routesList.visibility = View.GONE
        } else {
            binding.emptyRoutesHint.visibility = View.GONE
            binding.routesList.visibility = View.VISIBLE
        }
    }

    private fun deleteRoute(route: BusRoute) {
        routeStore.deleteRoute(route.id)
        refreshRoutes()
        RouteWidgetProvider.refreshAll(this)
    }

    private fun showAddRouteDialog(existingRoute: BusRoute? = null) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_add_route, null)
        dialog.setContentView(view)

        var fromStop: StopInfo? = existingRoute?.fromStop
        var toStop: StopInfo? = existingRoute?.toStop
        var userEditedName = existingRoute != null

        var selectedBgColor = existingRoute?.lineBgColor ?: Color.parseColor("#FFD200")
        var selectedFgColor = existingRoute?.lineFgColor ?: textColorForBg(selectedBgColor)

        val btnPickFromStop = view.findViewById<Button>(R.id.btnPickFromStop)
        val btnPickToStop = view.findViewById<Button>(R.id.btnPickToStop)
        val etLineNumber = view.findViewById<EditText>(R.id.etLineNumber)
        val etRouteName = view.findViewById<EditText>(R.id.etRouteName)
        val etHexColor = view.findViewById<EditText>(R.id.etHexColor)
        val colorChipsContainer = view.findViewById<ViewGroup>(R.id.colorChipsContainer)
        val previewBadgeBg = view.findViewById<ImageView>(R.id.previewBadgeBg)
        val previewBadgeNumber = view.findViewById<TextView>(R.id.previewBadgeNumber)
        val btnCancel = view.findViewById<Button>(R.id.btnCancel)
        val btnSaveRoute = view.findViewById<Button>(R.id.btnSaveRoute)

        fun updateBadgePreview() {
            val line = etLineNumber.text.toString().ifBlank { "3" }
            previewBadgeNumber.text = line
            previewBadgeNumber.setTextColor(selectedFgColor)
            previewBadgeBg.setImageBitmap(
                roundRectBitmap(this, selectedBgColor, 48, 26, 4f)
            )
        }

        fun setSelectedColor(bgColor: Int, userFgColor: Int? = null) {
            selectedBgColor = bgColor
            selectedFgColor = userFgColor ?: textColorForBg(bgColor)
            val hexStr = String.format("#%06X", 0xFFFFFF and bgColor)
            if (etHexColor.text.toString().uppercase() != hexStr.uppercase()) {
                etHexColor.setText(hexStr)
            }
            updateBadgePreview()
        }

        // Setup preset color chips
        val presets = listOf(
            "#FFD200", "#0083C9", "#E53935", "#2E7D32",
            "#FB8C00", "#8E24AA", "#333333", "#D81B60", "#00ACC1"
        )
        val density = resources.displayMetrics.density
        val sizePx = (32 * density).toInt()
        val marginPx = (4 * density).toInt()

        presets.forEach { hex ->
            val colorInt = Color.parseColor(hex)
            val chip = View(this).apply {
                layoutParams = ViewGroup.MarginLayoutParams(sizePx, sizePx).apply {
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                }
                background = roundRectDrawable(colorInt, 16f)
                setOnClickListener {
                    setSelectedColor(colorInt)
                }
            }
            colorChipsContainer.addView(chip)
        }

        if (existingRoute != null) {
            btnPickFromStop.text = existingRoute.fromStop.name
            btnPickToStop.text = existingRoute.toStop.name
            etLineNumber.setText(existingRoute.lineNumber)
            etRouteName.setText(existingRoute.name)
            setSelectedColor(existingRoute.lineBgColor, existingRoute.lineFgColor)
        } else {
            setSelectedColor(Color.parseColor("#FFD200"))
        }

        fun updateDefaultRouteName() {
            if (userEditedName) return
            val line = etLineNumber.text.toString().trim()
            val from = fromStop?.name
            val to = toStop?.name
            if (!from.isNullOrBlank() && !to.isNullOrBlank()) {
                val defaultName = if (line.isNotBlank()) "Lijn $line: $from → $to" else "$from → $to"
                etRouteName.setText(defaultName)
            }
        }

        etHexColor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString().orEmpty().trim()
                if (raw.isNotBlank()) {
                    val hex = if (raw.startsWith("#")) raw else "#$raw"
                    runCatching { Color.parseColor(hex) }.getOrNull()?.let { col ->
                        selectedBgColor = col
                        selectedFgColor = textColorForBg(col)
                        updateBadgePreview()
                    }
                }
            }
        })

        etLineNumber.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                updateBadgePreview()
                updateDefaultRouteName()
            }
        })

        etRouteName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (etRouteName.hasFocus()) {
                    userEditedName = true
                }
            }
        })

        btnPickFromStop.setOnClickListener {
            showPickStopDialog(title = "Kies vertrekhalte") { stop ->
                fromStop = stop
                btnPickFromStop.text = stop.name
                updateDefaultRouteName()
                val line = etLineNumber.text.toString().trim()
                if (line.isNotEmpty() && existingRoute == null) {
                    thread {
                        val style = runCatching { api.lineStyle(stop.entityNumber, line) }.getOrNull()
                        if (style != null) {
                            runOnUiThread {
                                setSelectedColor(style.background, style.foreground)
                            }
                        }
                    }
                }
            }
        }

        btnPickToStop.setOnClickListener {
            showPickStopDialog(title = "Kies bestemming") { stop ->
                toStop = stop
                btnPickToStop.text = stop.name
                updateDefaultRouteName()
            }
        }

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSaveRoute.setOnClickListener {
            val line = etLineNumber.text.toString().trim()
            val name = etRouteName.text.toString().trim()

            val curFrom = fromStop
            val curTo = toStop

            if (curFrom == null) {
                Toast.makeText(this, "Selecteer een vertrekhalte", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (curTo == null) {
                Toast.makeText(this, "Selecteer een bestemming", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (line.isEmpty()) {
                Toast.makeText(this, "Vul een lijnnummer in", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val finalName = name.ifBlank { "Lijn $line: ${curFrom.name} → ${curTo.name}" }
            val routeToSave = BusRoute(
                id = existingRoute?.id ?: UUID.randomUUID().toString(),
                name = finalName,
                lineNumber = line,
                fromStop = curFrom,
                toStop = curTo,
                lineBgColor = selectedBgColor,
                lineFgColor = selectedFgColor
            )

            routeStore.saveRoute(routeToSave)
            refreshRoutes()
            RouteWidgetProvider.refreshAll(this@MainActivity)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showPickStopDialog(title: String, onChosen: (StopInfo) -> Unit) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_pick_stop, null)
        dialog.setContentView(view)

        view.findViewById<TextView>(R.id.dialogTitle).text = title

        StopSearchController(
            activity = this,
            search = view.findViewById(R.id.search),
            list = view.findViewById(R.id.list),
            hint = view.findViewById(R.id.hint),
            nearbyButton = view.findViewById(R.id.nearbyButton),
            onStopChosen = { stop ->
                onChosen(stop)
                dialog.dismiss()
            }
        ).start()

        dialog.show()
    }

    private fun textColorForBg(bgColor: Int): Int {
        val r = Color.red(bgColor) / 255.0
        val g = Color.green(bgColor) / 255.0
        val b = Color.blue(bgColor) / 255.0
        val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return if (luminance > 0.55) Color.BLACK else Color.WHITE
    }

    private fun roundRectDrawable(color: Int, radiusDp: Float): GradientDrawable {
        val r = radiusDp * resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = r
        }
    }

    private class DepartureAdapter : RecyclerView.Adapter<DepartureAdapter.Holder>() {
        private var stopName = ""
        private val items = mutableListOf<Departure>()

        fun submit(name: String, departures: List<Departure>) {
            stopName = name
            items.clear()
            items.addAll(departures)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_departure, parent, false)
            return Holder(view)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val card = holder.itemView.findViewById<View>(R.id.widgetRoot)
                ?: holder.itemView.findViewById(R.id.card)
            HaltCardBinder.bindView(holder.itemView.context, card, stopName, items[position])
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view)
    }

    private class RouteAdapter(
        private val onEdit: (BusRoute) -> Unit,
        private val onDelete: (BusRoute) -> Unit
    ) : RecyclerView.Adapter<RouteAdapter.Holder>() {
        private val items = mutableListOf<BusRoute>()

        fun submit(routes: List<BusRoute>) {
            items.clear()
            items.addAll(routes)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_route, parent, false)
            return Holder(view)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val route = items[position]
            holder.lineNumber.text = route.lineNumber
            holder.lineNumber.setTextColor(route.lineFgColor)
            holder.lineBadgeBg.setImageBitmap(
                roundRectBitmap(holder.itemView.context, route.lineBgColor, 44, 24, 4f)
            )
            holder.routeName.text = route.name
            holder.routeStops.text = "${route.fromStop.name} → ${route.toStop.name}"
            holder.btnEdit.setOnClickListener { onEdit(route) }
            holder.btnDelete.setOnClickListener { onDelete(route) }
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val lineBadgeBg: ImageView = view.findViewById(R.id.lineBadgeBg)
            val lineNumber: TextView = view.findViewById(R.id.lineNumber)
            val routeName: TextView = view.findViewById(R.id.routeName)
            val routeStops: TextView = view.findViewById(R.id.routeStops)
            val btnEdit: View = view.findViewById(R.id.btnEdit)
            val btnDelete: View = view.findViewById(R.id.btnDelete)
        }
    }

    companion object {
        fun roundRectBitmap(
            context: Context,
            color: Int,
            widthDp: Int,
            heightDp: Int,
            radiusDp: Float
        ): Bitmap {
            val density = context.resources.displayMetrics.density
            val w = (widthDp * density).toInt().coerceAtLeast(1)
            val h = (heightDp * density).toInt().coerceAtLeast(1)
            val r = radiusDp * density
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
            return bmp
        }
    }
}
