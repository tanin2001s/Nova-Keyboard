package com.tanin.dualaudioroom

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
 private lateinit var slotA: Spinner
 private lateinit var slotB: Spinner
 private lateinit var dotA: TextView
 private lateinit var dotB: TextView
 private lateinit var stateA: TextView
 private lateinit var stateB: TextView
 private lateinit var roomState: TextView
 private lateinit var outputState: TextView
 private lateinit var testState: TextView
 private lateinit var countState: TextView
 private var proxy: BluetoothA2dp? = null
 private var paired: List<BluetoothDevice> = emptyList()
 private var connected: List<BluetoothDevice> = emptyList()
 private var outputs: List<AudioDeviceInfo> = emptyList()
 private var tone: ToneGenerator? = null
 private val handler=Handler(Looper.getMainLooper())
 private val bt get()=(getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
 private val listener=object:BluetoothProfile.ServiceListener{
  override fun onServiceConnected(profile:Int,p:BluetoothProfile){if(profile==BluetoothProfile.A2DP){proxy=p as BluetoothA2dp;refresh()}}
  override fun onServiceDisconnected(profile:Int){proxy=null;render()}
 }
 private val receiver=object:BroadcastReceiver(){
  override fun onReceive(context:Context?,intent:Intent?){
   val action=intent?.action
   if(action==BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED || action==BluetoothDevice.ACTION_ACL_CONNECTED || action==BluetoothDevice.ACTION_ACL_DISCONNECTED) handler.postDelayed({refresh()},700)
  }
 }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  window.statusBarColor=Color.rgb(5,10,22);window.navigationBarColor=Color.rgb(5,10,22)
  buildUi()
  val f=IntentFilter().apply{addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);addAction(BluetoothDevice.ACTION_ACL_CONNECTED);addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)}
  registerReceiver(receiver,f);checkPermission()
 }
 private fun buildUi(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(18),dp(16),dp(20));setBackgroundColor(Color.rgb(5,10,22))}
  val scroll=ScrollView(this);val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};scroll.addView(body)
  body.addView(label("NOVA • WIRELESS LAB     /     PRIME 2.0",11,cyan,true))
  body.addView(label("VIRTUAL AUDIO ROOM",27,white,true).apply{setPadding(0,dp(5),0,dp(2))})
  body.addView(label("DUAL DEVICE MONITOR  •  LIVE DIAGNOSTICS",10,muted,true));body.addView(space(18))
  val hero=panel();hero.addView(label("ROOM CONTROL CENTER",10,cyan,true))
  roomState=label("INITIALIZING SYSTEM…",16,white,true).apply{setPadding(0,dp(9),0,dp(4))}
  hero.addView(roomState);countState=label("0 / 2 DEVICES ONLINE",12,muted,true);hero.addView(countState);body.addView(hero);body.addView(space(14))
  body.addView(label("ROOM MEMBERS",11,muted,true));body.addView(space(7))
  slotA=spinner();slotB=spinner();dotA=label("●",23,red,true);stateA=label("NOT CONNECTED",10,red,true)
  dotB=label("●",23,red,true);stateB=label("NOT CONNECTED",10,red,true)
  body.addView(devicePanel("DEVICE 01  /  LEFT SLOT","Select first Bluetooth earbud",slotA,dotA,stateA));body.addView(space(9))
  body.addView(devicePanel("DEVICE 02  /  RIGHT SLOT","Select second Bluetooth earbud",slotB,dotB,stateB));body.addView(space(13))
  val buttons=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  buttons.addView(button("⟳  SCAN / REFRESH",true){checkPermission()},LinearLayout.LayoutParams(0,dp(48),1f));buttons.addView(spaceW(8))
  buttons.addView(button("BLUETOOTH",false){startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))},LinearLayout.LayoutParams(0,dp(48),1f))
  body.addView(buttons);body.addView(space(14))
  val test=panel();test.addView(label("AUDIO TEST  /  OUTPUT CHECK",11,cyan,true))
  test.addView(label("Play a short test tone through Android's current media output.",12,muted,false).apply{setPadding(0,dp(7),0,dp(10))})
  test.addView(button("▶  PLAY TEST SOUND",true){playTestTone()})
  testState=label("READY • Press the button to test the active audio route.",11,muted,false).apply{setPadding(0,dp(10),0,0)}
  test.addView(testState);body.addView(test);body.addView(space(12))
  val out=panel();out.addView(label("ACTIVE AUDIO OUTPUTS",11,cyan,true))
  outputState=label("Scanning Android audio routes…",12,white,false).apply{setPadding(0,dp(8),0,0)}
  out.addView(outputState);body.addView(out);body.addView(space(12))
  val info=panel();info.addView(label("HOW TO READ THE LIGHTS",11,cyan,true))
  info.addView(label("GREEN = Android reports this selected earbud as A2DP connected.\nRED = Not connected / not selected.\n\nAudio Test plays a beep on the phone's current media route. If Android routes audio to only one earbud, the app cannot force a second independent Bluetooth stream on Android 11.",12,muted,false).apply{setPadding(0,dp(8),0,0)})
  body.addView(info);body.addView(space(12))
  body.addView(label("PRIME EDITION  •  Android Bluetooth diagnostics  •  Not a dual-A2DP unlocker",9,muted,false))
  root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
  val selection=object:AdapterView.OnItemSelectedListener{
   override fun onNothingSelected(parent:AdapterView<*>?){}
   override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){render()}
  }
  slotA.onItemSelectedListener=selection;slotB.onItemSelectedListener=selection
 }
 private fun devicePanel(title:String,sub:String,s:Spinner,dot:TextView,state:TextView):LinearLayout{
  val p=panel();p.addView(label(title,10,cyan,true));p.addView(label(sub,11,muted,false).apply{setPadding(0,dp(4),0,dp(5))})
  p.addView(s,LinearLayout.LayoutParams(-1,dp(46)))
  val line=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
  line.addView(dot);line.addView(spaceW(8));line.addView(state);p.addView(line);return p
 }
 private fun panel()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(14),dp(14),dp(14));background=android.graphics.drawable.GradientDrawable().apply{setColor(Color.rgb(15,27,48));cornerRadius=dp(13).toFloat();setStroke(dp(1),Color.rgb(35,67,94))}}
 private fun label(t:String,size:Int,color:Int,bold:Boolean)=TextView(this).apply{text=t;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(typeface,Typeface.BOLD)}
 private fun spinner()=Spinner(this).apply{setBackgroundColor(Color.rgb(23,43,67));setPadding(dp(7),0,dp(7),0)}
 private fun button(t:String,primary:Boolean,action:()->Unit)=Button(this).apply{text=t;textSize=11f;isAllCaps=false;setTextColor(if(primary)Color.rgb(5,17,30) else white);background=android.graphics.drawable.GradientDrawable().apply{setColor(if(primary)cyan else Color.rgb(27,48,73));cornerRadius=dp(10).toFloat();setStroke(dp(1),if(primary)cyan else Color.rgb(57,88,116))};setOnClickListener{action()}}
 private fun space(h:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(h))}
 private fun spaceW(w:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(dp(w),1)}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private val cyan=Color.rgb(69,211,255);private val white=Color.WHITE;private val muted=Color.rgb(154,178,203);private val green=Color.rgb(48,235,139);private val red=Color.rgb(255,85,105)
 private fun checkPermission(){
  val p=if(Build.VERSION.SDK_INT>=31)Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.ACCESS_FINE_LOCATION
  if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(p),77) else refresh()
 }
 override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==77&&g.isNotEmpty()&&g[0]==PackageManager.PERMISSION_GRANTED)refresh()else roomState.text="BLUETOOTH PERMISSION REQUIRED"}
 private fun refresh(){
  try{
   val a=bt
   if(a==null){roomState.text="BLUETOOTH ADAPTER NOT FOUND";return}
   if(!a.isEnabled){roomState.text="BLUETOOTH IS OFF";countState.text="0 / 2 DEVICES ONLINE";return}
   paired=a.bondedDevices?.toList()?.sortedBy{it.name?: ""}?:emptyList()
   if(proxy==null)a.getProfileProxy(this,listener,BluetoothProfile.A2DP)
   connected=proxy?.connectedDevices?.toList()?:emptyList()
   val am=getSystemService(AUDIO_SERVICE) as AudioManager
   outputs=am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter{it.type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || (Build.VERSION.SDK_INT>=31&&it.type==AudioDeviceInfo.TYPE_BLE_HEADSET)}
   val labels=if(paired.isEmpty())listOf("No paired Bluetooth devices")else paired.map{(it.name?:"Unknown")+"  •  "+it.address.takeLast(5)}
   val ad=ArrayAdapter(this,android.R.layout.simple_spinner_item,labels).also{it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)}
   val oldA=slotA.selectedItemPosition;val oldB=slotB.selectedItemPosition
   slotA.adapter=ad;slotB.adapter=ad
   val h=paired.indexOfFirst{(it.name?:"").contains("HOCO",true)||(it.name?:"").contains("EQ2",true)}
   val q=paired.indexOfFirst{(it.name?:"").contains("QCY",true)||(it.name?:"").contains("T13",true)}
   slotA.setSelection(if(oldA in paired.indices)oldA else if(h>=0)h else 0)
   slotB.setSelection(if(oldB in paired.indices)oldB else if(q>=0&&q!=h)q else if(paired.size>1)1 else 0)
   render()
  }catch(e:SecurityException){roomState.text="BLUETOOTH PERMISSION REQUIRED"}catch(e:Exception){roomState.text="SCAN ERROR: "+e.javaClass.simpleName}
 }
 private fun render(){
  if(!::slotA.isInitialized)return
  val a=paired.getOrNull(slotA.selectedItemPosition);val b=paired.getOrNull(slotB.selectedItemPosition)
  val ids=connected.map{it.address}.toSet();val ca=a!=null&&ids.contains(a.address);val cb=b!=null&&ids.contains(b.address)
  val same=a!=null&&b!=null&&a.address==b.address
  dotA.setTextColor(if(ca)green else red);stateA.setTextColor(if(ca)green else red);stateA.text=if(ca)"●  CONNECTED" else "●  NOT CONNECTED"
  dotB.setTextColor(if(cb)green else red);stateB.setTextColor(if(cb)green else red);stateB.text=if(cb)"●  CONNECTED" else "●  NOT CONNECTED"
  val n=(if(ca)1 else 0)+(if(cb&&!same)1 else 0);countState.text="$n / 2 DEVICES ONLINE"
  roomState.text=when{same->"SELECT TWO DIFFERENT DEVICES";n==2->"BOTH ROOM MEMBERS CONNECTED";n==1->"ONE DEVICE ONLINE • WAITING FOR SECOND";else->"ROOM READY • CONNECT YOUR EARBUDS"}
  val names=outputs.map{it.productName?.toString()?: "Bluetooth media output"}
  outputState.text="Android reports ${outputs.size} Bluetooth media output(s).\n"+(if(names.isEmpty())"No Bluetooth media output currently exposed." else names.joinToString("\n"){"• "+it})+"\n\nThis list is the system audio route, not proof that both earbuds received sound."
 }
 private fun playTestTone(){
  try{
   tone?.release();tone=ToneGenerator(AudioManager.STREAM_MUSIC,85)
   val started=tone?.startTone(ToneGenerator.TONE_PROP_BEEP,1000)?:false
   testState.text=if(started)"TEST TONE SENT • Listen to the active output. Check whether both earbuds actually beep." else "TEST TONE COULD NOT START."
   handler.postDelayed({tone?.stopTone()},1200);refresh()
  }catch(e:Exception){testState.text="AUDIO TEST ERROR: "+e.javaClass.simpleName}
 }
 override fun onDestroy(){try{unregisterReceiver(receiver)}catch(_:Exception){};tone?.release();try{proxy?.let{bt?.closeProfileProxy(BluetoothProfile.A2DP,it)}}catch(_:Exception){};super.onDestroy()}
}