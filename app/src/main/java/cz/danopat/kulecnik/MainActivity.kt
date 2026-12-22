package cz.danopat.kulecnik

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private lateinit var bleHelper: BleKeyboardHelper
    private lateinit var tvStatus: TextView
    private lateinit var btn1: Button
    private lateinit var btn2: Button
    private lateinit var btn10: Button
    private lateinit var btn20: Button
    private lateinit var btnMinus: Button
    private lateinit var btnPlayer: Button

    private var isMinusActive = false

    // USB HID Kódy kláves
    companion object {
        const val KEY_P: Byte = 0x13     // 'p' (Hráč)
        const val KEY_1: Byte = 0x1E     // '1'
        const val KEY_2: Byte = 0x1F     // '2'
        const val KEY_3: Byte = 0x20     // '3' (reprezentuje 10)
        const val KEY_4: Byte = 0x21     // '4' (reprezentuje 20)
        const val KEY_MINUS: Byte = 0x2D // '-'
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        btnPlayer = findViewById(R.id.btnPlayer)
        btn1 = findViewById(R.id.btn1)
        btn2 = findViewById(R.id.btn2)
        btn10 = findViewById(R.id.btn10)
        btn20 = findViewById(R.id.btn20)
        btnMinus = findViewById(R.id.btnMinus)

        bleHelper = BleKeyboardHelper(this) { status ->
            runOnUiThread { tvStatus.text = "Stav: $status" }
        }

        requestBlePermissions()

        // Mžikové tlačítko MÍNUS (držíš = mínus, pustíš = plus)
        btnMinus.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    setMinusState(true)
                    vibrate(30)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    setMinusState(false)
                    true
                }
                else -> false
            }
        }

        btnPlayer.setOnClickListener {
            vibrate(40)
            Thread { bleHelper.sendKey(KEY_P) }.start()
        }

        btn1.setOnClickListener { sendValue(KEY_1) }
        btn2.setOnClickListener { sendValue(KEY_2) }
        btn10.setOnClickListener { sendValue(KEY_3) }
        btn20.setOnClickListener { sendValue(KEY_4) }
    }

    private fun sendValue(keyCode: Byte) {
        vibrate(40)
        val minus = isMinusActive
        Thread {
            if (minus) {
                bleHelper.sendKey(KEY_MINUS)
            }
            bleHelper.sendKey(keyCode)
        }.start()
    }

    private fun setMinusState(active: Boolean) {
        isMinusActive = active
        if (active) {
            btn1.text = "-1"
            btn2.text = "-2"
            btn10.text = "-10"
            btn20.text = "-20"
            val red = ColorStateList.valueOf(Color.parseColor("#B71C1C"))
            btn1.backgroundTintList = red
            btn2.backgroundTintList = red
            btn10.backgroundTintList = red
            btn20.backgroundTintList = red
        } else {
            btn1.text = "1"
            btn2.text = "2"
            btn10.text = "10"
            btn20.text = "20"
            val green = ColorStateList.valueOf(Color.parseColor("#2E7D32"))
            btn1.backgroundTintList = green
            btn2.backgroundTintList = green
            btn10.backgroundTintList = green
            btn20.backgroundTintList = green
        }
    }

    private fun vibrate(ms: Long) {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(ms)
        }
    }

    private fun requestBlePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val perms = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_SCAN
            )
            if (perms.any { ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }) {
                ActivityCompat.requestPermissions(this, perms, 100)
                return
            }
        }
        bleHelper.start()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            bleHelper.start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bleHelper.stop()
    }
}
