package com.example.tvbluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val devices = linkedMapOf<String, BluetoothDevice>()
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var bluetooth: BluetoothAdapter
    private lateinit var status: TextView

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == BluetoothDevice.ACTION_FOUND) {
                val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                if (device != null) addDevice(device)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        status = TextView(this).apply {
            text = "Bluetooth"
            textSize = 24f
        }
        val scan = Button(this).apply {
            text = "Scan for devices"
            isFocusable = true
            setOnClickListener { requestPermissionsThenScan() }
        }
        val list = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isFocusable = true
            choiceMode = ListView.CHOICE_MODE_SINGLE
        }
        root.addView(status)
        root.addView(scan)
        root.addView(list)
        setContentView(root)

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            val device = devices.values.elementAtOrNull(position)
            if (device != null) {
                if (ActivityCompat.checkSelfPermission(
                        this, Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    status.text = "Pairing ${device.name ?: device.address}..."
                    device.createBond()
                } else {
                    status.text = "Bluetooth connection permission is required"
                }
            }
        }

        bluetooth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
        } else {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()
        }
        if (!bluetooth.isEnabled) {
            status.text = "Bluetooth is disabled"
        }
    }

    private fun addDevice(device: BluetoothDevice) {
        if (ActivityCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        devices[device.address] = device
        adapter.clear()
        adapter.addAll(devices.values.map { "${it.name ?: \"Unknown device\"}\n${it.address}" })
        adapter.notifyDataSetChanged()
    }

    private fun requestPermissionsThenScan() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 100)
            return
        }
        scan()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            scan()
        } else {
            status.text = "Bluetooth permissions denied"
        }
    }

    private fun scan() {
        if (!bluetooth.isEnabled) {
            status.text = "Bluetooth is disabled"
            return
        }
        if (bluetooth.isDiscovering) bluetooth.cancelDiscovery()
        devices.clear()
        adapter.clear()
        adapter.notifyDataSetChanged()
        registerReceiver(
            receiver,
            IntentFilter(BluetoothDevice.ACTION_FOUND),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RECEIVER_NOT_EXPORTED else 0
        )
        bluetooth.startDiscovery()
        status.text = "Scanning..."
        rootWindowDecorView.postDelayed({
            bluetooth.cancelDiscovery()
            status.text = if (devices.isEmpty()) "No devices found" else "${devices.size} device(s) found"
            try {
                unregisterReceiver(receiver)
            } catch (_: IllegalArgumentException) {}
        }, 12_000)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {}
    }
}
