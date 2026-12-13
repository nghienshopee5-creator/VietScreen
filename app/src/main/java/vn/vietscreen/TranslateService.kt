package vn.vietscreen

import android.app.*
import android.content.*
import android.graphics.*
import android.hardware.display.*
import android.media.ImageReader
import android.media.projection.*
import android.os.*
import android.view.*
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.nl.translate.*

class TranslateService: Service() {
 private val handler=Handler(Looper.getMainLooper())
 private lateinit var wm:WindowManager
 private var projection:MediaProjection?=null
 private var display:VirtualDisplay?=null
 private var reader:ImageReader?=null
 private var bubble:TextView?=null
 private var layer:View?=null
 private var recognizer:com.google.mlkit.vision.text.TextRecognizer?=null
 private var translator:Translator?=null
 private var ready=false; private var busy=false; private var alive=true; private var paused=false; private var automatic=true
 private var width=0; private var height=0; private var alpha=230
 private val cache=mutableMapOf<String,String>()
 private data class Entry(val rect:Rect,val text:String)
 override fun onBind(intent:Intent?)=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  if(intent?.action=="stop") { stopSelf(); return START_NOT_STICKY }
  if(intent==null || projection!=null) return START_NOT_STICKY
  val nm=getSystemService(NotificationManager::class.java)
  nm.createNotificationChannel(NotificationChannel("capture","Dịch màn hình",NotificationManager.IMPORTANCE_LOW))
  val stop=PendingIntent.getService(this,1,Intent(this,TranslateService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
  if(intent.action=="stop") { stopSelf(); return START_NOT_STICKY }
  startForeground(1,Notification.Builder(this,"capture").setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("VietScreen đang hoạt động").addAction(Notification.Action.Builder(null,"Dừng",stop).build()).build())
  try {
   wm=getSystemService(WindowManager::class.java)
   val metrics=android.util.DisplayMetrics(); @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(metrics)
   width=metrics.widthPixels; height=metrics.heightPixels
   automatic=intent.getBooleanExtra("auto",true); alpha=intent.getIntExtra("opacity",90)*255/100
   val lang=intent.getStringExtra("lang")?:"en"
   recognizer=when(lang) { "zh"->TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()); "ja"->TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()); "ko"->TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()); else->TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
   translator=Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(lang).setTargetLanguage("vi").build())
   @Suppress("DEPRECATION") val data=intent.getParcelableExtra<Intent>("capture")!!
   projection=getSystemService(MediaProjectionManager::class.java).getMediaProjection(intent.getIntExtra("result",0),data)
   projection!!.registerCallback(object:MediaProjection.Callback(){ override fun onStop(){ stopSelf() } },handler)
   reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2)
   display=projection!!.createVirtualDisplay("VietScreen",width,height,metrics.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader!!.surface,null,handler)
   showBubble()
   translator!!.downloadModelIfNeeded().addOnSuccessListener { if(alive){ ready=true; bubble?.text="VI"; if(automatic) capture() } }.addOnFailureListener { if(alive){ bubble?.text="!"; Toast.makeText(this,"Không tải được mô hình. Kiểm tra mạng rồi khởi động lại.",Toast.LENGTH_LONG).show() } }
  } catch(e:Exception){ Toast.makeText(this,"Không thể bắt đầu: ${e.message}",Toast.LENGTH_LONG).show(); stopSelf() }
  return START_NOT_STICKY
 }
 private fun params(w:Int,h:Int,flags:Int)=WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.LEFT }
 private fun showBubble(){
  val p=params(120,120,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN).apply { x=width-130; y=height/3 }
  val b=TextView(this).apply { text="…"; textSize=20f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); background=android.graphics.drawable.GradientDrawable().apply { setColor(0xff176b65.toInt()); cornerRadius=60f } }
  bubble=b; wm.addView(b,p)
  var sx=0f; var sy=0f; var ox=0; var oy=0; var time=0L; var moved=false
  b.setOnTouchListener { _,e -> when(e.action){
   MotionEvent.ACTION_DOWN->{sx=e.rawX;sy=e.rawY;ox=p.x;oy=p.y;time=SystemClock.uptimeMillis();moved=false;true}
   MotionEvent.ACTION_MOVE->{if(kotlin.math.abs(e.rawX-sx)+kotlin.math.abs(e.rawY-sy)>15)moved=true; if(moved){p.x=(ox+e.rawX-sx).toInt().coerceIn(0,(width-120).coerceAtLeast(0));p.y=(oy+e.rawY-sy).toInt().coerceIn(0,(height-120).coerceAtLeast(0));wm.updateViewLayout(b,p)};true}
   MotionEvent.ACTION_UP->{if(!moved){if(SystemClock.uptimeMillis()-time>700)stopSelf() else if(!paused && (automatic || layer!=null)){paused=true;clearLayer();b.text="▶"}else{paused=false;b.text="VI";capture()}};true}
   else->true
  } }
 }
 private fun clearLayer(){ layer?.let { runCatching{wm.removeView(it)} };layer=null }
 private fun capture(){
  if(!alive||!ready||busy||paused)return
  busy=true;clearLayer();bubble?.visibility=View.INVISIBLE
  handler.postDelayed({
   if(!alive)return@postDelayed
   val img=reader?.acquireLatestImage()
   bubble?.visibility=View.VISIBLE
   if(img==null){finishCycle();return@postDelayed}
   val bitmap=try { val plane=img.planes[0];val stride=plane.rowStride/plane.pixelStride;val full=Bitmap.createBitmap(stride,height,Bitmap.Config.ARGB_8888);full.copyPixelsFromBuffer(plane.buffer);Bitmap.createBitmap(full,0,0,width,height).also{if(it!==full)full.recycle()} } catch(e:Exception){null} finally{img.close()}
   if(bitmap==null){finishCycle();return@postDelayed}
   recognizer!!.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener { result ->
    bitmap.recycle(); if(!alive)return@addOnSuccessListener
    val blocks=result.textBlocks.mapNotNull { b->b.boundingBox?.let{Entry(Rect(it),b.text)} }.filter{it.text.isNotBlank()}.take(35)
    val translated=mutableListOf<Entry>()
    fun next(i:Int){if(!alive)return;if(i>=blocks.size){if(!paused)draw(translated);finishCycle();return};val item=blocks[i];val old=cache[item.text];if(old!=null){translated.add(Entry(item.rect,old));next(i+1)}else translator!!.translate(item.text).addOnSuccessListener{v->if(cache.size>500)cache.clear();cache[item.text]=v;translated.add(Entry(item.rect,v));next(i+1)}.addOnFailureListener{next(i+1)}}
    next(0)
   }.addOnFailureListener{bitmap.recycle();finishCycle()}
  },300)
 }
 private fun finishCycle(){busy=false;if(alive&&automatic&&!paused)handler.postDelayed({capture()},1800)}
 private fun draw(entries:List<Entry>){
  clearLayer();if(entries.isEmpty())return
  val v=object:View(this){override fun onDraw(c:Canvas){super.onDraw(c);val paint=Paint(Paint.ANTI_ALIAS_FLAG);for(e in entries){val r=RectF(e.rect);paint.color=Color.argb(this@TranslateService.alpha,20,30,36);c.drawRoundRect(r,5f,5f,paint);val tp=android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;textSize=(r.height()/2).coerceIn(12f,42f)};val w=r.width().toInt().coerceAtLeast(1);var layout=android.text.StaticLayout.Builder.obtain(e.text,0,e.text.length,tp,w).build();while(layout.height>r.height()&&tp.textSize>10){tp.textSize-=1;layout=android.text.StaticLayout.Builder.obtain(e.text,0,e.text.length,tp,w).build()};c.save();c.clipRect(r);c.translate(r.left,r.top);layout.draw(c);c.restore()}}}
  val p=params(width,height,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS).apply{this.alpha=0.79f}
  wm.addView(v,p);layer=v
  bubble?.let{val bp=it.layoutParams;wm.removeView(it);wm.addView(it,bp)}
 }
 override fun onDestroy(){alive=false;handler.removeCallbacksAndMessages(null);clearLayer();bubble?.let{runCatching{wm.removeView(it)}};display?.release();reader?.close();projection?.stop();recognizer?.close();translator?.close();super.onDestroy()}
}
