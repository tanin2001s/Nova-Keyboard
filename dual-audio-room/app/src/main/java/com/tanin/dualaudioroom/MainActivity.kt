package com.tanin.dualaudioroom

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
 private lateinit var deviceA: Spinner
 private lateinit var deviceB: Spinner
 private lateinit var roomStatus: TextView
 private lateinit var connectionStatus: TextView
 private lateinit var outputStatus: TextView
 private var proxy: BluetoothA2dp? = null
 private var paired: List<BluetoothDevice> = emptyList()
 private var connected: List<BluetoothDevice> = emptyList()
 private var outputs: List<AudioDeviceInfo> = emptyList()
 private val bt get() = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
 private val listener = object : BluetoothProfile.ServiceListener {
  override fun onServiceConnected(profile: Int, p: BluetoothProfile) { if (profile == BluetoothProfile.A2DP) { proxy = p as BluetoothA2dp; refresh() } }
  override fun onServiceDisconnected(profile: Int) { proxy = null }
 }

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor = Color.rgb(11,17,30)
  window.navigationBarColor = Color.rgb(11,17,30)
  makeUi()
  checkPermission()
 }

 private fun makeUi() {
  val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18),dp(18),dp(18),dp(22)); setBackgroundColor(Color.rgb(11,17,30)) }
  val scroll = ScrollView(this)
  val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
  scroll.addView(body)
  body.addView(txt("DUAL AUDIO • EXPERIMENTAL",11,0xFF75C7FF.toInt(),true))
  body.addView(txt("Virtual Room",31,Color.WHITE,true).apply { setPadding(0,dp(5),0,dp(2)) })
  body.addView(txt("একটি ফোন থেকে দুইটি earbuds-এর জন্য shared room",14,0xFFB9C6D8.toInt(),false))
  body.addView(gap(18))
  val room = card()
  room.addView(txt("YOUR ROOM",11,0xFF75C7FF.toInt(),true))
  room.addView(txt("My Audio Room",21,Color.WHITE,true).apply { setPadding(0,dp(7),0,dp(4)) })
  roomStatus = txt("Room প্রস্তুত করা হচ্ছে…",14,0xFFB9C6D8.toInt(),false)
  room.addView(roomStatus)
  body.addView(room)
  body.addView(gap(14))
  body.addView(txt("ROOM MEMBERS",12,0xFFB9C6D8.toInt(),true))
  deviceA = spinner()
  deviceB = spinner()
  body.addView(deviceCard("DEVICE 01", "প্রথম Earbud", deviceA))
  body.addView(gap(8))
  body.addView(deviceCard("DEVICE 02", "দ্বিতীয় Earbud", deviceB))
  body.addView(gap(12))
  val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
  actions.addView(btn("↻  Refresh",true) { checkPermission() },LinearLayout.LayoutParams(0,dp(50),1f))
  actions.addView(View(this),LinearLayout.LayoutParams(dp(8),1))
  actions.addView(btn("Bluetooth Settings",false) { startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) },LinearLayout.LayoutParams(0,dp(50),1f))
  body.addView(actions)
  body.addView(gap(14))
  val c = card()
  c.addView(txt("CONNECTION STATUS",11,0xFF75C7FF.toInt(),true))
  connectionStatus = txt("Bluetooth তথ্য পড়া হচ্ছে…",14,Color.WHITE,false).apply { setPadding(0,dp(9),0,0) }
  c.addView(connectionStatus)
  body.addView(c)
  body.addView(gap(10))
  val o = card()
  o.addView(txt("ANDROID AUDIO OUTPUTS",11,0xFF75C7FF.toInt(),true))
  outputStatus = txt("Output পরীক্ষা হচ্ছে…",14,Color.WHITE,false).apply { setPadding(0,dp(8),0,0) }
  o.addView(outputStatus)
  body.addView(o)
  body.addView(gap(12))
  val note = card()
  note.addView(txt("একটি গুরুত্বপূর্ণ কথা",13,0xFFFFCB78.toInt(),true))
  note.addView(txt("এই অ্যাপ Virtual Room তৈরি করে, দুইটি device নির্বাচন করতে দেয় এবং Android-এর Bluetooth connection ও audio output পরীক্ষা করে। কিন্তু Android 11-এর সাধারণ APK দুটি আলাদা A2DP audio stream চালু করতে পারে না। তাই শুধু দুইটি device Room-এ দেখা গেলেই দুটিতে sound যাচ্ছে—এমন নয়।",13,0xFFD1DAE8.toInt(),false).apply { setPadding(0,dp(8),0,0) })
  body.addView(note)
  body.addView(gap(12))
  body.addView(txt("প্রথমে দুইটি earbuds ফোনের Bluetooth Settings থেকে pair/connect করো, তারপর Refresh চাপো।",12,0xFF93A5BF.toInt(),false))
  page.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(page)
  deviceA.onItemSelectedListener = selectionListener()
  deviceB.onItemSelectedListener = selectionListener()
 }

 private fun selectionListener() = object : AdapterView.OnItemSelectedListener {
  override fun onNothingSelected(parent: AdapterView<*>?) {}
  override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { if (paired.isNotEmpty()) render() }
 }
 private fun deviceCard(tag: String, sub: String, s: Spinner): LinearLayout {
  val c=card(); c.addView(txt(tag,10,0xFF75C7FF.toInt(),true)); c.addView(txt(sub,15,Color.WHITE,true).apply { setPadding(0,dp(5),0,dp(4)) }); c.addView(s,LinearLayout.LayoutParams(-1,dp(48))); return c
 }
 private fun card()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(15),dp(14),dp(15),dp(14)); setBackgroundColor(Color.rgb(23,34,53)) }
 private fun spinner()=Spinner(this).apply { setBackgroundColor(Color.rgb(38,52,75)); setPadding(dp(8),0,dp(8),0) }
 private fun txt(s:String,n:Int,c:Int,b:Boolean)=TextView(this).apply { text=s; textSize=n.toFloat(); setTextColor(c); if(b)setTypeface(typeface,android.graphics.Typeface.BOLD) }
 private fun btn(s:String,primary:Boolean,action:()->Unit)=Button(this).apply { text=s; textSize=12f; isAllCaps=false; setTextColor(if(primary) Color.rgb(10,20,34) else Color.WHITE); setBackgroundColor(if(primary) 0xFF75C7FF.toInt() else 0xFF34445F.toInt()); setOnClickListener{action()} }
 private fun gap(h:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(h))}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()

 private fun checkPermission() {
  val p=if(Build.VERSION.SDK_INT>=31) Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.ACCESS_FINE_LOCATION
  if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(p),77) else refresh()
 }
 override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==77&&g.isNotEmpty()&&g[0]==PackageManager.PERMISSION_GRANTED)refresh() else connectionStatus.text="Bluetooth permission দরকার। Permission দিয়ে Refresh চাপো।"}

 private fun refresh() {
  try {
   val a=bt
   if(a==null){connectionStatus.text="Bluetooth adapter পাওয়া যায়নি।";return}
   if(!a.isEnabled){connectionStatus.text="Bluetooth OFF। চালু করে Refresh চাপো।";roomStatus.text="Room অপেক্ষা করছে";return}
   paired=a.bondedDevices?.toList()?.sortedBy{it.name?: ""}?: emptyList()
   if(proxy==null) a.getProfileProxy(this,listener,BluetoothProfile.A2DP)
   connected=proxy?.connectedDevices?.toList()?: emptyList()
   val am=getSystemService(AUDIO_SERVICE) as AudioManager
   outputs=am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter{it.type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || (Build.VERSION.SDK_INT>=31&&it.type==AudioDeviceInfo.TYPE_BLE_HEADSET)}
   val labels=if(paired.isEmpty()) listOf("কোনো paired earbuds পাওয়া যায়নি") else paired.map{(it.name?:"Unknown")+" • "+it.address.takeLast(5)}
   val ad=ArrayAdapter(this,android.R.layout.simple_spinner_item,labels).also{it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)}
   deviceA.adapter=ad; deviceB.adapter=ad
   val h=paired.indexOfFirst{(it.name?:"").contains("HOCO",true)||(it.name?:"").contains("EQ2",true)}
   val q=paired.indexOfFirst{(it.name?:"").contains("QCY",true)||(it.name?:"").contains("T13",true)}
   if(h>=0)deviceA.setSelection(h);if(q>=0&&q!=h)deviceB.setSelection(q)
   render()
  }catch(e:SecurityException){connectionStatus.text="Bluetooth permission দিন, তারপর Refresh চাপুন。"}catch(e:Exception){connectionStatus.text="তথ্য পড়া যায়নি: "+e.javaClass.simpleName}
 }
 private fun render() {
  val a=paired.getOrNull(deviceA.selectedItemPosition);val b=paired.getOrNull(deviceB.selectedItemPosition)
  val ids=connected.map{it.address}.toSet()
  val ca=a!=null&&ids.contains(a.address);val cb=b!=null&&ids.contains(b.address)
  val same=a!=null&&b!=null&&a.address==b.address
  roomStatus.text=if(ca&&cb&&!same)"দুইটি A2DP device connected • Room members ready" else "Room তৈরি আছে • দুইটি device connect করো"
  connectionStatus.text="Paired devices: ${paired.size}\nA2DP connected: ${connected.size}\n\nDevice 01: ${a?.name?:"Not selected"} — ${if(ca)"CONNECTED" else "NOT CONNECTED"}\nDevice 02: ${b?.name?:"Not selected"} — ${if(cb)"CONNECTED" else "NOT CONNECTED"}"+if(same)"\n\nদুই slot-এ একই device নির্বাচন করা হয়েছে।" else ""
  val list=outputs.map{it.productName?.toString()?: "Bluetooth output"}
  outputStatus.text="Detected Bluetooth media outputs: ${outputs.size}\n"+(if(list.isEmpty())"কোনো Bluetooth media output দেখা যায়নি।" else list.joinToString("\n"){"• "+it})+"\n\nConnected এবং active media output এক জিনিস নয়। Android যদি একটি output দেয়, এই APK দ্বিতীয় output force করতে পারে না।"
 }
 override fun onDestroy(){super.onDestroy();try{proxy?.let{bt?.closeProfileProxy(BluetoothProfile.A2DP,it)}}catch(_:Exception){}}
}
