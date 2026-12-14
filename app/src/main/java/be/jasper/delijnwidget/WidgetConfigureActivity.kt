package be.jasper.delijnwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import be.jasper.delijnwidget.data.StopStore
import be.jasper.delijnwidget.databinding.ActivityMainBinding
import be.jasper.delijnwidget.widget.HaltWidgetProvider

class WidgetConfigureActivity : AppCompatActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.title.setText(R.string.pick_stop)
        binding.hint.setText(R.string.choose_stop)
        binding.refresh.isEnabled = false

        StopSearchController(
            activity = this,
            search = binding.search,
            list = binding.list,
            hint = binding.hint,
            nearbyButton = binding.nearbyButton,
            onStopChosen = { stop ->
                StopStore(this).saveWidgetStop(widgetId, stop)
                HaltWidgetProvider.refresh(this, intArrayOf(widgetId))
                val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                setResult(RESULT_OK, result)
                finish()
            }
        ).start()
    }
}
