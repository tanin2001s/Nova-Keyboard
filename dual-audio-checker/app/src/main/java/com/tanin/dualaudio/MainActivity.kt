package com.tanin.dualaudio

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
 private lateinit var result: TextView
 private var a2dp: BluetoothA2dp? = null
 private val bt by lazy { (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter }
 private val listener = object : BluetoothProfile.ServiceListener {
  override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) { if (profile == BluetoothProfile.A2DP) { a2dp = proxy as BluetoothA2dp; scan() } }
  override fun onServiceDisconnected(profile: Int) { a2dp = null }
 }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,30,24,24); setBackgroundColor(0xFFF4F6FA.toInt()) }
  box.addView(TextView(this).apply { text="DUAL AUDIO CHECKER"; textSize=23f; gravity=Gravity.CENTER; setTextColor(0xFF14213D.toInt()); setPadding(0,0,0,18) })
  result = TextView(this).apply { textSize=15f; setTextColor(0xFF182230.toInt()); setPadding(18,18,18,18); setBackgroundColor(-1) }
  box.addView(result)
  box.addView(Button(this).apply { text="SCAN AGAIN"; setOnClickListener { requestAndScan() } })
  box.addView(TextView(this).apply {
   text="Note: Pairing two earbuds does not mean Android can stream to both. This app only checks system-reported connections; it cannot unlock dual audio or guarantee zero delay."
   textSize=13f; setTextColor(0xFF526078.toInt()); setPadding(4,18,4,0)
  })
  setContentView(ScrollView(this).apply { addView(box) })
  requestAndScan()
 }
 private fun requestAndScan() {
  val p = if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.ACCESS_FINE_LOCATION
  if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(p),41) else scan()
 }
 override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray) { super.onRequestPermissionsResult(r,p,g); if(r==41) scan() }
 private fun scan() {
  val audio = getSystemService(AUDIO_SERVICE) as AudioManager
  val outs = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || (Build.VERSION.SDK_INT>=31 && it.type==AudioDeviceInfo.TYPE_BLE_HEADSET) }
  val paired = try { bt?.bondedDevices?.toList().orEmpty() } catch (_:SecurityException) { emptyList() }
  val active = try { a2dp?.connectedDevices?.toList() } catch (_:SecurityException) { null }
  val s = StringBuilder()
  s.append("DEVICE\nAndroid ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\nBluetooth: ").append(if(bt?.isEnabled==true) "ON" else "OFF").append("\n\n")
  s.append("PAIRED DEVICES: ").append(paired.size).append("\n")
  paired.forEachIndexed { n,d -> s.append(n+1).append(". ").append(d.name ?: "Unnamed device").append("\n") }
  s.append("\nACTIVE A2DP CONNECTIONS: ").append(active?.size?.toString() ?: "Not exposed").append("\n")
  active?.forEachIndexed { n,d -> s.append(n+1).append(". ").append(d.name ?: "Unnamed device").append("\n") }
  s.append("\nBLUETOOTH OUTPUTS: ").append(outs.size).append("\n")
  outs.forEachIndexed { n,d -> s.append(n+1).append(". ").append(d.productName).append("\n") }
  s.append("\nVERDICT\n")
  s.append(if(active!=null && active.size>=2) "2+ A2DP connections are reported. This is promising, but verify actual playback on both earbuds." else "No evidence of two simultaneous A2DP streams. Android 11 phones generally route music to one Bluetooth A2DP device at a time.")
  s.append("\n\nThis is a diagnostic only. It cannot enable system-level dual audio.")
  result.text=s.toString()
  if(bt?.isEnabled==true && a2dp==null) try { bt?.getProfileProxy(this,listener,BluetoothProfile.A2DP) } catch (_:SecurityException) {}
 }
 override fun onDestroy() { super.onDestroy(); try { a2dp?.let { bt?.closeProfileProxy(BluetoothProfile.A2DP,it) } } catch (_:Exception) {} }
}
