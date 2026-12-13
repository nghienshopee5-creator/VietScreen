package vn.vietscreen

import android.app.*
import android.os.*
import android.content.*
import android.net.Uri
import android.provider.Settings
import android.media.projection.MediaProjectionManager
import android.widget.*

class MainActivity : Activity() {
 private lateinit var lang: Spinner
 private lateinit var auto: Switch
 private lateinit var opacity: SeekBar
 override fun onCreate(state: Bundle?) {
  super.onCreate(state)
  val layout = LinearLayout(this).apply { orientation=1; setPadding(40,64,40,32) }
  fun label(s:String) { layout.addView(TextView(this).apply { text=s; textSize=18f; setPadding(0,16,0,12) }) }
  fun button(s:String, action:()->Unit) { layout.addView(Button(this).apply { text=s; setOnClickListener { action() } }) }
  label("VietScreen Translate • V1")
  label("Ngôn ngữ gốc")
  lang=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Tiếng Anh","Tiếng Trung","Tiếng Nhật","Tiếng Hàn")) }; layout.addView(lang)
  auto=Switch(this).apply { text="Dịch tự động"; isChecked=true }; layout.addView(auto)
  label("Độ đậm nền bản dịch")
  opacity=SeekBar(this).apply { max=100; progress=90 }; layout.addView(opacity)
  button("1. Cấp quyền cửa sổ nổi") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))) }
  button("2. Bắt đầu dịch") {
   if(!Settings.canDrawOverlays(this)) { Toast.makeText(this,"Hãy cấp quyền cửa sổ nổi trước",Toast.LENGTH_LONG).show() }
   else { stopService(Intent(this,TranslateService::class.java)); startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(),42) }
  }
  button("Dừng dịch") { stopService(Intent(this,TranslateService::class.java)) }
  label("Lần đầu cần Internet để tải mô hình. Chạm nút VI để dịch hoặc ẩn bản dịch; kéo để di chuyển. Giữ nút VI để dừng. Nên giữ nguyên hướng màn hình trong phiên dịch.")
  setContentView(layout)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==42 && resultCode==RESULT_OK && data!=null) {
   startForegroundService(Intent(this,TranslateService::class.java).putExtra("capture",data).putExtra("result",resultCode).putExtra("lang",listOf("en","zh","ja","ko")[lang.selectedItemPosition]).putExtra("auto",auto.isChecked).putExtra("opacity",opacity.progress)); moveTaskToBack(true)
  }
 }
}
