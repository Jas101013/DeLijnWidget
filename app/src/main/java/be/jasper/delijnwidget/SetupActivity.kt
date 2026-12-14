package be.jasper.delijnwidget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import be.jasper.delijnwidget.data.SettingsStore
import be.jasper.delijnwidget.databinding.ActivitySetupBinding
import be.jasper.delijnwidget.widget.HaltWidgetProvider
import be.jasper.delijnwidget.widget.RouteWidgetProvider

class SetupActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySetupBinding
    private lateinit var settingsStore: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsStore = SettingsStore(this)

        // Pre-fill existing settings if available
        val currentPrimaryKey = settingsStore.getPrimaryApiKey()
        if (currentPrimaryKey.isNotBlank() && currentPrimaryKey != BuildConfig.DELIJN_PRIMARY_KEY) {
            binding.etApiKey.setText(currentPrimaryKey)
        } else if (BuildConfig.DELIJN_PRIMARY_KEY.isNotBlank() && BuildConfig.DELIJN_PRIMARY_KEY != "YOUR_PRIMARY_KEY") {
            binding.etApiKey.setText(BuildConfig.DELIJN_PRIMARY_KEY)
        }

        val currentSecondaryKey = settingsStore.getSecondaryApiKey()
        if (currentSecondaryKey.isNotBlank() && currentSecondaryKey != BuildConfig.DELIJN_SECONDARY_KEY) {
            binding.etSecondaryKey.setText(currentSecondaryKey)
        }

        binding.switchShowDigitaal.isChecked = settingsStore.isShowBtnDigitaal()
        binding.switchShowIkZitErOp.isChecked = settingsStore.isShowBtnIkZitErOp()
        binding.switchShowRefresh.isChecked = settingsStore.isShowBtnRefresh()
        binding.switchShowArrow.isChecked = settingsStore.isShowBtnArrow()

        binding.etWebhookDigitaal.setText(settingsStore.getWebhookDigitaalOpstappen())
        binding.etWebhookIkZitErOp.setText(settingsStore.getWebhookIkZitErOp())

        binding.btnSaveSetup.setOnClickListener {
            val apiKey = binding.etApiKey.text.toString().trim()
            if (apiKey.isBlank()) {
                Toast.makeText(this, R.string.api_key_required_error, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val secondaryKey = binding.etSecondaryKey.text.toString().trim()
            val webhookDigitaal = binding.etWebhookDigitaal.text.toString().trim()
            val webhookIkZitErOp = binding.etWebhookIkZitErOp.text.toString().trim()

            val showDigitaal = binding.switchShowDigitaal.isChecked
            val showIkZitErOp = binding.switchShowIkZitErOp.isChecked
            val showRefresh = binding.switchShowRefresh.isChecked
            val showArrow = binding.switchShowArrow.isChecked

            settingsStore.saveAll(
                primaryKey = apiKey,
                secondaryKey = secondaryKey,
                webhookDigitaal = webhookDigitaal,
                webhookIkZitErOp = webhookIkZitErOp,
                showBtnDigitaal = showDigitaal,
                showBtnIkZitErOp = showIkZitErOp,
                showBtnRefresh = showRefresh,
                showBtnArrow = showArrow
            )

            HaltWidgetProvider.refreshAll(this)
            RouteWidgetProvider.refreshAll(this)

            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()

            if (isTaskRoot) {
                startActivity(Intent(this, MainActivity::class.java))
            } else {
                setResult(RESULT_OK)
            }
            finish()
        }
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, SetupActivity::class.java)
            context.startActivity(intent)
        }
    }
}
