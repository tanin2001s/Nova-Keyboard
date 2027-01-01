package com.tanin.novakeyboard
import android.app.Activity
import android.os.Bundle
import android.content.pm.ActivityInfo
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.*
import android.widget.*
import android.graphics.Color
import android.view.Gravity
import android.opengl.Matrix
import java.nio.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*
class MainActivity: Activity(){
 private lateinit var game: GameView
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;window.decorView.systemUiVisibility=5894 or 1024 or 512 or 4096
 game=GameView();val root=FrameLayout(this);root.addView(game)
 val top=TextView(this);top.text="GLOBAL AIR DEFENSE     /     SECTOR 04     /     RADAR ACTIVE";top.textSize=12f;top.setTextColor(0xffd7e2d9.toInt());top.setBackgroundColor(0xb0081010.toInt());top.setPadding(18,12,18,12);root.addView(top,FrameLayout.LayoutParams(-1,48,Gravity.TOP))
 val bar=LinearLayout(this);bar.orientation=0;bar.gravity=Gravity.CENTER_VERTICAL;bar.setPadding(12,6,12,6);bar.setBackgroundColor(0xd9080c0d.toInt())
 val ammo=TextView(this);ammo.text="AMMO 450";ammo.setTextColor(-1);ammo.textSize=13f;bar.addView(ammo,LinearLayout.LayoutParams(0,56,1f))
 val lock=Button(this);lock.text="AUTO TRACK";lock.setOnClickListener{game.renderer.locked=!game.renderer.locked;lock.text=if(game.renderer.locked)"TRACKING" else "AUTO TRACK"};bar.addView(lock)
 val fire=Button(this);fire.text="FIRE OFF";fire.setTextColor(-1);fire.setBackgroundColor(0xff8d3024.toInt());fire.setOnClickListener{game.renderer.firing=!game.renderer.firing;fire.text=if(game.renderer.firing)"FIRE ON" else "FIRE OFF"};bar.addView(fire)
 val system=Spinner(this);system.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,arrayOf("C-RAM CENTURION","PHALANX CIWS","TYPE 1130","PANTSIR-S1","IRON DOME"));system.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onNothingSelected(p:android.widget.AdapterView<*>?){};override fun onItemSelected(p:android.widget.AdapterView<*>?,v:android.view.View?,i:Int,id:Long){game.renderer.system=i;ammo.text="AMMO "+if(i==4)"24" else if(i==3)"150" else if(i==2)"500" else "450"}};bar.addView(system,LinearLayout.LayoutParams(0,56,1.4f))
 root.addView(bar,FrameLayout.LayoutParams(-1,64,Gravity.BOTTOM));val hint=TextView(this);hint.text="DRAG LEFT = TURRET LEFT     •     DRAG RIGHT = TURRET RIGHT";hint.textSize=9f;hint.gravity=Gravity.CENTER;hint.setTextColor(0xffd8dfd8.toInt());hint.setBackgroundColor(0x66070b0c);root.addView(hint,FrameLayout.LayoutParams(-1,24,Gravity.BOTTOM));setContentView(root)}
 override fun onResume(){super.onResume();if(::game.isInitialized)game.onResume()};override fun onPause(){if(::game.isInitialized)game.onPause();super.onPause()}
 inner class GameView:GLSurfaceView(this@MainActivity){val renderer=DefenseRenderer();var x0=0f;var y0=0f;init{setEGLContextClientVersion(2);setRenderer(renderer);renderMode=RENDERMODE_CONTINUOUSLY;setOnTouchListener{_,e->when(e.action){0->{x0=e.x;y0=e.y;true};2->{val dx=e.x-x0;val dy=e.y-y0;x0=e.x;y0=e.y;renderer.yaw=(-dx*.006f+renderer.yaw).coerceIn(-1.2f,1.2f);renderer.pitch=(dy*.004f+renderer.pitch).coerceIn(-.2f,.55f);true};else->false}}}}
}
class DefenseRenderer:GLSurfaceView.Renderer{
 @Volatile var yaw=0f;@Volatile var pitch=.1f;@Volatile var firing=false;@Volatile var locked=false;@Volatile var system=0
 private val proj=FloatArray(16);private val view=FloatArray(16);private val model=FloatArray(16);private val tmp=FloatArray(16);private var program=0;private var a=0;private var c=0;private var t=0f;private var spin=0f
 private val vs="attribute vec3 p; uniform mat4 m; void main(){gl_Position=m*vec4(p,1.0);}";private val fs="precision mediump float; uniform vec4 col; void main(){gl_FragColor=col;}"
 override fun onSurfaceCreated(g:GL10?,e:EGLConfig?){GLES20.glClearColor(.48f,.56f,.61f,1f);GLES20.glEnable(GLES20.GL_DEPTH_TEST);GLES20.glEnable(GLES20.GL_CULL_FACE);val v=shader(35633,vs);val f=shader(35632,fs);program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);a=GLES20.glGetAttribLocation(program,"p");c=GLES20.glGetUniformLocation(program,"col")}
 override fun onSurfaceChanged(g:GL10?,w:Int,h:Int){GLES20.glViewport(0,0,w,h);Matrix.perspectiveM(proj,0,56f,w.toFloat()/h,.1f,120f)}
 override fun onDrawFrame(g:GL10?){GLES20.glClear(16640);t+=.016f;if(firing)spin+=if(system==2)1.25f else .8f else spin*=.94f;Matrix.setLookAtM(view,0,0f,2.65f,6.4f,0f,1f,-10f,0f,1f,0f);GLES20.glUseProgram(program)
 box(0f,-.5f,-18f,50f,.4f,50f,.26f,.30f,.27f);box(0f,-.25f,-7f,5f,.12f,28f,.19f,.22f,.21f)
 for(i in -3..3){box(i*6f,1.3f,-25f,4.8f,2.6f,3f,.31f,.35f,.33f);box(i*6f,2.65f,-25f,4.8f,.1f,3f,.17f,.20f,.19f)}
 // large close foreground CIWS mount and armored traverse
 cyl(0f,-.08f,1.5f,1.65f,.42f,.24f,.28f,.25f);cyl(0f,.2f,1.5f,1.42f,.22f,.38f,.41f,.36f);cyl(0f,.42f,1.5f,1.22f,.2f,.12f,.16f,.14f)
 Matrix.setIdentityM(model,0);Matrix.translateM(model,0,0f,.72f,1.5f);Matrix.rotateM(model,0,yaw*57.29578f,0f,1f,0f);Matrix.rotateM(model,0,pitch*57.29578f,1f,0f,0f)
 part(0f,0f,0f,1.7f,.7f,1.2f,.26f,.30f,.26f);part(0f,.12f,.42f,1.1f,.5f,.65f,.19f,.23f,.20f);part(-.7f,.05f,-.4f,.18f,.2f,.9f,.12f,.15f,.13f);part(.7f,.05f,-.4f,.18f,.2f,.9f,.12f,.15f,.13f)
 // six separate heavy barrels in a rotating cluster, close to camera
 for(i in 0..5){val ang=i*1.047f+spin;val xx=cos(ang.toDouble()).toFloat()*.34f;val yy=sin(ang.toDouble()).toFloat()*.34f;part(xx,yy,-1.4f,.12f,.12f,2.3f,.11f,.13f,.12f);part(xx,yy,-2.58f,.15f,.15f,.18f,.045f,.05f,.05f)}
 part(0f,.58f,.12f,.65f,.16f,.38f,.38f,.42f,.38f);part(0f,.82f,.1f,.5f,.22f,.32f,.13f,.17f,.15f)
 if(firing){part(0f,0f,-3.4f,.22f,.22f,.55f,1f,.52f,.12f)}
 for(i in 0..4){val x=sin(t*.32f+i*1.4f)*8f;val z=-13f-i*4f;val y=5f+sin(t*.6f+i)*.6f;box(x,y,z,1.1f,.12f,.38f,.16f,.19f,.19f);box(x,y,z-.05f,.18f,.1f,1.8f,.14f,.16f,.16f);box(x,y+.04f,z+.4f,.6f,.08f,.34f,.18f,.2f,.18f)}
 }
 private fun part(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,r:Float,g:Float,b:Float){val save=model.copyOf();Matrix.translateM(model,0,x,y,z);draw(cube,sx,sy,sz,r,g,b);System.arraycopy(save,0,model,0,16)}
 private fun box(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,r:Float,g:Float,b:Float){Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);draw(cube,sx,sy,sz,r,g,b)}
 private fun cyl(x:Float,y:Float,z:Float,rad:Float,len:Float,r:Float,g:Float,b:Float){Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.rotateM(model,0,90f,1f,0f,0f);draw(cylinder,rad,rad,len,r,g,b)}
 private fun draw(mesh:FloatArray,sx:Float,sy:Float,sz:Float,r:Float,g:Float,b:Float){val scaled=model.copyOf();Matrix.scaleM(scaled,0,sx,sy,sz);Matrix.multiplyMM(tmp,0,view,0,scaled,0);val out=FloatArray(16);Matrix.multiplyMM(out,0,proj,0,tmp,0);val buf=ByteBuffer.allocateDirect(mesh.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer();buf.put(mesh).position(0);GLES20.glEnableVertexAttribArray(a);GLES20.glVertexAttribPointer(a,3,5126,false,12,buf);GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program,"m"),1,false,out,0);GLES20.glUniform4f(c,r,g,b,1f);GLES20.glDrawArrays(4,0,mesh.size/3);GLES20.glDisableVertexAttribArray(a)}
 private fun shader(type:Int,s:String):Int{val id=GLES20.glCreateShader(type);GLES20.glShaderSource(id,s);GLES20.glCompileShader(id);return id}
 companion object{private val cube=floatArrayOf(-.5f,-.5f,.5f,.5f,-.5f,.5f,.5f,.5f,.5f,-.5f,-.5f,.5f,.5f,.5f,.5f,-.5f,.5f,.5f,-.5f,-.5f,-.5f,-.5f,.5f,-.5f,.5f,.5f,-.5f,-.5f,-.5f,-.5f,.5f,.5f,-.5f,.5f,.5f,.5f,-.5f,-.5f,.5f,-.5f,.5f,.5f,.5f,.5f,.5f,-.5f,.5f,-.5f,.5f,.5f,-.5f,-.5f,.5f,.5f,.5f,.5f,.5f,-.5f,.5f,-.5f,-.5f,.5f,-.5f,.5f,-.5f,-.5f,-.5f,.5f,.5f,-.5f,.5f,.5f,-.5f,.5f,-.5f,.5f,-.5f,-.5f,-.5f,-.5f,.5f,-.5f,.5f,.5f,-.5f,-.5f,.5f,.5f,.5f);private val cylinder=FloatArray(24*18).also{val l=ArrayList<Float>();for(i in 0..23){val p=i*2*PI/24;val q=(i+1)*2*PI/24;val x=cos(p).toFloat()*.5f;val z=sin(p).toFloat()*.5f;val X=cos(q).toFloat()*.5f;val Z=sin(q).toFloat()*.5f;floatArrayOf(x,-.5f,z,X,-.5f,Z,X,.5f,Z,x,-.5f,z,X,.5f,Z,x,.5f,z).forEach{l.add(it)}};l.toFloatArray()}}
}