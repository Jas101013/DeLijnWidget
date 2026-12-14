package be.jasper.delijnwidget

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import be.jasper.delijnwidget.data.DeLijnApi
import be.jasper.delijnwidget.data.StopInfo
import kotlin.concurrent.thread

class StopSearchController(
    private val activity: ComponentActivity,
    private val search: EditText,
    private val list: RecyclerView,
    private val hint: TextView,
    private val nearbyButton: View,
    private val onStopChosen: (StopInfo) -> Unit
) {
    private val api = DeLijnApi(activity)
    private val handler = Handler(Looper.getMainLooper())
    private val adapter = StopAdapter { onStopChosen(it) }
    private var searchToken = 0

    fun start() {
        list.layoutManager = LinearLayoutManager(activity)
        list.adapter = adapter
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty()
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ searchStops(query) }, 350)
            }
        })
        nearbyButton.setOnClickListener { requestNearby() }
    }

    private fun searchStops(query: String) {
        if (query.isBlank()) {
            adapter.submit(emptyList())
            hint.setText(R.string.choose_stop)
            return
        }
        val token = ++searchToken
        hint.text = "Zoeken…"
        list.adapter = adapter
        thread {
            val result = runCatching { api.searchStops(query) }
            activity.runOnUiThread {
                if (token != searchToken) return@runOnUiThread
                result.onSuccess { stops ->
                    adapter.submit(stops)
                    hint.text = if (stops.isEmpty()) {
                        activity.getString(R.string.no_results)
                    } else {
                        "${stops.size} haltes"
                    }
                }.onFailure {
                    hint.setText(R.string.api_error)
                }
            }
        }
    }

    private fun requestNearby() {
        val fine = ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
            loadNearby()
        } else {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                1001
            )
        }
    }

    private fun loadNearby() {
        hint.text = "Haltes in de buurt…"
        list.adapter = adapter
        thread {
            val location = lastLocation()
            if (location == null) {
                activity.runOnUiThread {
                    Toast.makeText(activity, R.string.location_needed, Toast.LENGTH_SHORT).show()
                }
                return@thread
            }
            val result = runCatching { api.nearbyStops(location.latitude, location.longitude) }
            activity.runOnUiThread {
                result.onSuccess { stops ->
                    adapter.submit(stops)
                    hint.text = if (stops.isEmpty()) {
                        activity.getString(R.string.no_results)
                    } else {
                        "${stops.size} haltes in de buurt"
                    }
                }.onFailure {
                    hint.setText(R.string.api_error)
                }
            }
        }
    }

    private fun lastLocation(): Location? {
        val manager = activity.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )
        return providers.mapNotNull { provider ->
            try {
                manager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }
    }

    private class StopAdapter(
        private val onClick: (StopInfo) -> Unit
    ) : RecyclerView.Adapter<StopAdapter.Holder>() {
        private val items = mutableListOf<StopInfo>()

        fun submit(stops: List<StopInfo>) {
            items.clear()
            items.addAll(stops)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_stop, parent, false)
            return Holder(view)
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val stop = items[position]
            holder.title.text = stop.name
            holder.meta.text = stop.extra.ifBlank { stop.stopNumber }
            holder.itemView.setOnClickListener { onClick(stop) }
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(R.id.stopTitle)
            val meta: TextView = view.findViewById(R.id.stopMeta)
        }
    }
}
