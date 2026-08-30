package com.example.datealert
import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.*
import kotlin.math.ceil
class MainActivity : AppCompatActivity() {
    private lateinit var nameInput: EditText
    private lateinit var dateButton: Button
    private lateinit var typeGroup: RadioGroup
    private lateinit var addButton: Button
    private lateinit var notifySpinner: Spinner
    private lateinit var recycler: RecyclerView
    private val adapter = ItemAdapter()
    private var pickedDateMillis: Long = System.currentTimeMillis()
    private val prefs by lazy {
        getSharedPreferences("datealert_prefs", Context.MODE_PRIVATE)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        nameInput = findViewById(R.id.inputName)
        dateButton = findViewById(R.id.btnPickDate)
        typeGroup = findViewById(R.id.typeGroup)
        addButton = findViewById(R.id.btnAdd)
        notifySpinner = findViewById(R.id.spinnerNotify)
        recycler = findViewById(R.id.recycler)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
        // 通知「何日前がいい？」
        notifySpinner.adapter = ArrayAdapter.createFromResource(
            this, R.array.notify_days, android.R.layout.simple_spinner_dropdown_item
        )
        dateButton.text = formatDate(pickedDateMillis)
        dateButton.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = pickedDateMillis }
            DatePickerDialog(
                this,
                { _, y, m, d ->
                    val c = Calendar.getInstance()
                    c.set(y, m, d, 23, 59, 59) // その日いっぱい
                    pickedDateMillis = c.timeInMillis
                    dateButton.text = formatDate(pickedDateMillis)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
        addButton.setOnClickListener { addItem() }
        adapter.submit(loadItems())
    }
    private fun addItem() {
        val name = nameInput.text.toString().trim()
        if (name.isEmpty()) {
            toast(getString(R.string.msg_input_name)); return
        }
        val type = when (typeGroup.checkedRadioButtonId) {
            R.id.radioBestBefore -> ExpiryType.BEST_BEFORE
            R.id.radioUseBy -> ExpiryType.USE_BY
            else -> { toast(getString(R.string.msg_pick_type)); return }
        }
        val notifyValue = resources.getStringArray(R.array.notify_days_values)
            .getOrNull(notifySpinner.selectedItemPosition)?.toIntOrNull() ?: 3
        val item = Item(
            id = UUID.randomUUID().toString(),
            name = name,
            expiryMillis = pickedDateMillis,
            type = type,
            notifyDays = notifyValue,
            createdAt = Instant.now().toEpochMilli()
        )
        val list = loadItems().toMutableList().apply {
            add(item)
            sortBy { it.expiryMillis }
        }
        saveItems(list)
        adapter.submit(list)
        nameInput.text?.clear()
        toast(getString(R.string.msg_saved))
    }
    //保存/読み込み
    private fun saveItems(items: List<Item>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("name", it.name)
                put("expiry", it.expiryMillis)
                put("type", it.type.name)
                put("notify", it.notifyDays)
                put("createdAt", it.createdAt)
            })
        }
        prefs.edit().putString("items_json", arr.toString()).apply()
    }
    private fun loadItems(): List<Item> {
        val raw = prefs.getString("items_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = mutableListOf<Item>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Item(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        expiryMillis = o.getLong("expiry"),
                        type = ExpiryType.valueOf(o.getString("type")),
                        notifyDays = o.optInt("notify", 3),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            out.sortedBy { it.expiryMillis }
        }.getOrDefault(emptyList())
    }
    // ====== ユーティリティ ======
    private fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd (E)", Locale.getDefault())
        return sdf.format(Date(millis))
    }
    private fun daysLeft(millis: Long): Int {
        val diff = millis - System.currentTimeMillis()
        return ceil(diff / (1000.0 * 60 * 60 * 24)).toInt()
    }
    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    // ====== データ ======
    enum class ExpiryType { BEST_BEFORE, USE_BY } // 賞味 / 消費
    data class Item(
        val id: String,
        val name: String,
        val expiryMillis: Long,
        val type: ExpiryType,
        val notifyDays: Int,          // 希望値を保存するだけ
        val createdAt: Long
    )
    // ====== アダプタ（行ビューはコードで構築：XMLを増やさない） ======
    inner class ItemAdapter : RecyclerView.Adapter<ItemVH>() {
        private val data = mutableListOf<Item>()
        fun submit(list: List<Item>) { data.clear(); data.addAll(list); notifyDataSetChanged() }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemVH {
            // 行ルート
            val row = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            // 左の色バッジ
            val badge = View(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply {
                    (this as ViewGroup.MarginLayoutParams).rightMargin = dp(12)
                    topMargin = dp(4)
                }
                setBackgroundColor(Color.LTGRAY)
            }
            row.addView(badge)
            // 中央（タイトル+サブ）
            val mid = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(parent.context).apply {
                textSize = 16f; setTextColor(Color.BLACK)
            }
            val sub = TextView(parent.context).apply {
                textSize = 12f
                setTextColor(Color.DKGRAY)
            }
            mid.addView(title)
            mid.addView(sub)
            row.addView(mid)
            // 右のタイプチップ
            val chip = TextView(parent.context).apply {
                textSize = 12f
                setPadding(dp(8), dp(4), dp(8), dp(4))
            }
            row.addView(chip)
            return ItemVH(row, badge, title, sub, chip)
        }
        override fun onBindViewHolder(holder: ItemVH, position: Int) {
            holder.bind(data[position])
        }
        override fun getItemCount(): Int = data.size
    }
    inner class ItemVH(
        itemViewRoot: View,
        private val badge: View,
        private val title: TextView,
        private val sub: TextView,
        private val chip: TextView
    ) : RecyclerView.ViewHolder(itemViewRoot) {
        fun bind(item: Item) {
            val d = daysLeft(item.expiryMillis)
            title.text = item.name
            sub.text = getString(R.string.subtitle_fmt, formatDate(item.expiryMillis), d)
            // 種別ベース色：消費=赤 / 賞味=青
            val base = when (item.type) {
                ExpiryType.USE_BY -> Color.parseColor("#E53935") // 赤
                ExpiryType.BEST_BEFORE -> Color.parseColor("#1E88E5") // 青
            }
            // 期限迫りでオーバーレイ（当日/切れ=赤、<=2日=橙、<=7日=黄）
            val overlay = when {
                d <= 0 -> Color.parseColor("#D32F2F")
                d <= 2 -> Color.parseColor("#F57C00")
                d <= 7 -> Color.parseColor("#FBC02D")
                else -> null
            }
            val bg = overlay ?: base
            badge.setBackgroundColor(bg)
            chip.text = if (item.type == ExpiryType.USE_BY)
                getString(R.string.use_by_short) else getString(R.string.best_before_short)
            chip.setBackgroundColor(adjustAlpha(bg, 0.18f))
            chip.setTextColor(Color.BLACK)
        }
    }
    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()
    private fun adjustAlpha(color: Int, factor: Float): Int {
        val a = (Color.alpha(color) * factor).toInt()
        val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
        return Color.argb(a, r, g, b)
    }
}