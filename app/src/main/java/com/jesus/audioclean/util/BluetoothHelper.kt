package com.jesus.audioclean.util

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Utilidad para abrir la configuración de Bluetooth y verificar el estado de conexión.
 */
object BluetoothHelper {

    /**
     * Abre la configuración de Bluetooth del sistema para que el usuario
     * conecte sus audífonos o bocinas.
     */
    fun openBluetoothSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Indica si hay algún dispositivo Bluetooth de audio conectado (audífonos, bocina, etc.).
     * Requiere BLUETOOTH_CONNECT en API 31+.
     */
    fun isBluetoothAudioConnected(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return false
        if (!adapter.isEnabled) return false
        return try {
            val headsetConnected =
                adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothAdapter.STATE_CONNECTED
            val a2dpConnected =
                adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothAdapter.STATE_CONNECTED
            headsetConnected || a2dpConnected
        } catch (e: SecurityException) {
            false
        } catch (e: Exception) {
            false
        }
    }
}
