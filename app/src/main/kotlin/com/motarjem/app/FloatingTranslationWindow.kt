package com.motarjem.app

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
class FloatingTranslationWindow(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val params = WindowManager.LayoutParams(
        dp(prefs.getInt("width", 340)), dp(prefs.getInt("height", 230)),
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(115) }

    private val shell = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(9), dp(12), dp(8))
        background = glassBackground()
        elevation = dp(12).toFloat()
    }
    private val header = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val headerActions = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val title = TextView(context).apply {
        text = "🌐  مترجم"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val live = TextView(context).apply {
        text = "● ترجمة مباشرة"; textSize = 12f; setTextColor(0xFF59F28B.toInt()); gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(7), 0, dp(7), 0)
    }
    private val sourceText = TextView(context).apply {
        text = "بانتظار الكلام…"; textSize = 15f; setTextColor(0xFFCAD6EA.toInt())
        gravity = Gravity.CENTER or Gravity.RIGHT; textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL
        setPadding(dp(4), dp(9), dp(4), dp(3)); maxLines = 2
    }
    private val translatedText = TextView(context).apply {
        text = "ستظهر الترجمة هنا"; textSize = prefs.getInt("font", 24).toFloat(); setTextColor(Color.WHITE)
        gravity = Gravity.CENTER or Gravity.RIGHT; textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        setPadding(dp(4), dp(3), dp(4), dp(8)); maxLines = prefs.getInt("lines", 2)
    }
    private val footer = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val lineCount = TextView(context).apply { textSize = 12f; setTextColor(0xFFDAE7FF.toInt()); gravity = Gravity.CENTER_VERTICAL }
    private val language = TextView(context).apply { text = "◎  اكتشاف تلقائي  ←  العربية الفصحى"; textSize = 12f; setTextColor(0xFFE1E9FF.toInt()); gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT }
    private var visible = false
    private var collapsed = false
    private var expanded = false
    private var savedHeight = params.height
    private val blocks = mutableListOf<String>()
    private var lastSource = ""
    private var dragX = 0f; private var dragY = 0f; private var startX = 0; private var startY = 0

    init {
        header.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(live, LinearLayout.LayoutParams(-2, dp(42)))
        header.addView(headerActions, LinearLayout.LayoutParams(-2, dp(42)))
        action("⚙") { showSettings() }
        action("⛶") { toggleExpanded() }
        action("−") { toggleCollapsed() }
        action("×") { hide() }
        shell.addView(header, LinearLayout.LayoutParams(-1, dp(42)))
        shell.addView(rule())
        shell.addView(sourceText, LinearLayout.LayoutParams(-1, dp(48)))
        shell.addView(translatedText, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(rule())
        footer.addView(lineCount, LinearLayout.LayoutParams(-2, dp(32)))
        footer.addView(Space(context), LinearLayout.LayoutParams(0, dp(32), 1f))
        footer.addView(language, LinearLayout.LayoutParams(-2, dp(32)))
        shell.addView(footer, LinearLayout.LayoutParams(-1, dp(32)))
        val drag = View.OnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dragX=e.rawX; dragY=e.rawY; startX=params.x; startY=params.y; true }
                MotionEvent.ACTION_MOVE -> { params.x=startX+(e.rawX-dragX).roundToInt(); params.y=startY+(e.rawY-dragY).roundToInt(); update(); true }
                else -> true
            }
        }
        header.setOnTouchListener(drag)
        applyPreferences()
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).roundToInt()
    private fun glassBackground(): GradientDrawable {
        val colors = when (prefs.getString("theme", "glass")) {
            "gold" -> intArrayOf(0xEE30250C.toInt(), 0xEE171321.toInt())
            "pink" -> intArrayOf(0xEE431B42.toInt(), 0xEE15152E.toInt())
            "glow" -> intArrayOf(0xEE071D4B.toInt(), 0xEE080B24.toInt())
            "classic" -> intArrayOf(0xEE18243A.toInt(), 0xEE101827.toInt())
            "gradient" -> intArrayOf(0xEE263A83.toInt(), 0xEE24134D.toInt())
            else -> intArrayOf(0xE91B3F78.toInt(), 0xE90B1836.toInt())
        }
        val stroke = when (prefs.getString("theme", "glass")) {
            "gold" -> 0xFFFFD45A.toInt(); "pink" -> 0xFFFF4EC8.toInt(); "glow" -> 0xFF2D8CFF.toInt()
            "classic" -> 0xFF7187A8.toInt(); "gradient" -> 0xFF9C72FF.toInt(); else -> 0xFF4DBBFF.toInt()
        }
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply { cornerRadius=dp(24).toFloat(); setStroke(dp(2), stroke) }
    }
    private fun rule() = View(context).apply { setBackgroundColor(0x557EBBFF); layoutParams=LinearLayout.LayoutParams(-1, dp(1)) }
    private fun action(glyph: String, callback: () -> Unit) {
        headerActions.addView(TextView(context).apply {
            text=glyph; textSize=21f; setTextColor(Color.WHITE); gravity=Gravity.CENTER
            layoutParams=LinearLayout.LayoutParams(dp(34), dp(42)); setOnClickListener { callback() }
        })
    }
    private fun update() { try { if (visible) wm.updateViewLayout(shell, params) } catch (_: Exception) {} }
    private fun toggleExpanded() {
        expanded=!expanded
        params.width=if (expanded) dp(480) else dp(prefs.getInt("width", 340).coerceIn(240, 520))
        params.height=if (expanded) dp(320) else savedHeight
        update()
    }
    private fun toggleCollapsed() {
        collapsed=!collapsed
        sourceText.visibility=if (collapsed) View.GONE else View.VISIBLE
        translatedText.visibility=if (collapsed) View.GONE else View.VISIBLE
        footer.visibility=if (collapsed) View.GONE else View.VISIBLE
        params.height=if (collapsed) dp(48) else savedHeight
        update()
    }

    private fun showSettings() {
        val panel=LinearLayout(context).apply {
            orientation=LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(8))
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF142B52.toInt(),0xFF0B1730.toInt())).apply { cornerRadius=dp(20).toFloat(); setStroke(dp(1),0xFF397FC8.toInt()) }
        }
        val scroller=ScrollView(context).apply { addView(panel) }
        fun heading(s:String) { panel.addView(TextView(context).apply { text=s; textSize=14f; setTextColor(Color.WHITE); setPadding(0,dp(8),0,dp(2)) }) }
        fun slider(label:String, key:String, min:Int, max:Int, default:Int, suffix:String="", changed:(Int)->Unit) {
            val row=TextView(context).apply { text="$label: ${prefs.getInt(key,default)}$suffix"; textSize=13f; setTextColor(Color.WHITE) }; panel.addView(row)
            panel.addView(SeekBar(context).apply {
                this.max=max-min; progress=(prefs.getInt(key,default)-min).coerceIn(0,max-min)
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar:SeekBar?, p:Int, fromUser:Boolean) { val v=p+min; row.text="$label: $v$suffix"; if(fromUser) changed(v) }
                    override fun onStartTrackingTouch(bar:SeekBar?) {}; override fun onStopTrackingTouch(bar:SeekBar?) {}
                })
            })
        }
        heading("محتوى النافذة")
        val modes=listOf("الترجمة فقط","النص الأصلي فقط","النص الأصلي والترجمة")
        panel.addView(Spinner(context).apply {
            adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,modes)
            setSelection(prefs.getInt("mode",0).coerceIn(0,2))
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long) { prefs.edit().putInt("mode",position).apply(); renderCurrent() }
            }
        })
        heading("الشفافية والحجم")
        slider("الشفافية","alpha",10,100,92,"%") { prefs.edit().putInt("alpha",it).apply(); applyPreferences() }
        slider("حجم الخط","font",14,38,24) { prefs.edit().putInt("font",it).apply(); applyPreferences() }
        slider("عرض النافذة","width",240,520,340," px") { prefs.edit().putInt("width",it).apply(); applyPreferences() }
        slider("ارتفاع النافذة","height",150,420,230," px") { prefs.edit().putInt("height",it).apply(); savedHeight=dp(it); if(!collapsed) { params.height=savedHeight; update() } }
        heading("عدد الأسطر")
        panel.addView(Spinner(context).apply {
            adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,listOf("سطر واحد","سطران","3 أسطر","4 أسطر","5 أسطر","6 أسطر"))
            setSelection((prefs.getInt("lines",2)-1).coerceIn(0,5))
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long) { prefs.edit().putInt("lines",position+1).apply(); applyPreferences(); renderCurrent() }
            }
        })
        heading("لون النص")
        panel.addView(Spinner(context).apply {
            adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,listOf("أبيض","أصفر","سماوي","أخضر","وردي"))
            setSelection(prefs.getInt("textColor",0).coerceIn(0,4))
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long) { prefs.edit().putInt("textColor",position).apply(); applyPreferences() }
            }
        })
        heading("الخلفية / النمط")
        val themes=listOf("زجاجي","كلاسيكي","ذهبي","وردي","مضيء","متدرج")
        val keys=listOf("glass","classic","gold","pink","glow","gradient")
        panel.addView(Spinner(context).apply {
            adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,themes)
            setSelection(keys.indexOf(prefs.getString("theme","glass")).coerceAtLeast(0))
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long) { prefs.edit().putString("theme",keys[position]).apply(); applyPreferences() }
            }
        })
        heading("محاذاة النص")
        panel.addView(Spinner(context).apply {
            adapter=ArrayAdapter(context,android.R.layout.simple_spinner_dropdown_item,listOf("يمين","وسط","يسار"))
            setSelection(prefs.getInt("align",0).coerceIn(0,2))
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
                override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long) { prefs.edit().putInt("align",position).apply(); applyPreferences() }
            }
        })
        val dialog=AlertDialog.Builder(context).setTitle("⚙  إعدادات الترجمة").setView(scroller).setPositiveButton("تم",null).create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(0xFF168CFF.toInt())
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(0xFF168CFF.toInt())
        }
        dialog.show()
    }

    private fun renderCurrent() {
        val n=prefs.getInt("lines",2).coerceIn(1,6)
        translatedText.maxLines=n
        val mode=prefs.getInt("mode",0)
        val items=blocks.takeLast(n)
        translatedText.text=items.joinToString("\n")
        sourceText.text=lastSource
        sourceText.visibility=if(mode==0) View.GONE else View.VISIBLE
        translatedText.visibility=if(mode==1) View.GONE else View.VISIBLE
        if(mode==1) sourceText.text=items.joinToString("\n")
        if(mode==2) sourceText.text=lastSource
    }
    fun show() { if(visible)return; try { params.height=if(collapsed)dp(48) else savedHeight; wm.addView(shell,params); visible=true } catch(_:Exception){} }
    fun hide() { if(!visible)return; try{wm.removeView(shell)}catch(_:Exception){}; visible=false }
    fun applyPreferences() {
        val alpha=prefs.getInt("alpha",92).coerceIn(10,100)/100f
        shell.background=glassBackground().apply { this.alpha=(alpha*255).roundToInt() }
        translatedText.textSize=prefs.getInt("font",24).toFloat()
        translatedText.setTextColor(when(prefs.getInt("textColor",0)){1->0xFFFFE66D.toInt();2->0xFF56E7FF.toInt();3->0xFF65F09A.toInt();4->0xFFFF83D2.toInt();else->Color.WHITE})
        val gravity=when(prefs.getInt("align",0)){1->Gravity.CENTER;2->Gravity.LEFT;else->Gravity.RIGHT}
        translatedText.gravity=gravity or Gravity.CENTER_VERTICAL; sourceText.gravity=gravity or Gravity.CENTER_VERTICAL
        params.width=dp(prefs.getInt("width",340).coerceIn(240,520))
        savedHeight=dp(prefs.getInt("height",230).coerceIn(150,420)); if(!collapsed) params.height=savedHeight
        lineCount.text="${prefs.getInt("lines",2)} أسطر"
        update()
    }
    fun render(source:String,translated:String,finalized:Boolean) {
        val mode=prefs.getInt("mode",0)
        val display=when(mode){1->source;2->translated;else->translated}
        if(display.isBlank())return
        lastSource=source
        if(finalized||blocks.isEmpty()) blocks.add(display) else blocks[blocks.lastIndex]=display
        renderCurrent()
        if(!visible)show()
    }
    companion object { const val PREFS="motarjem_window_settings" }
}
