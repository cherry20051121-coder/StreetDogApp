package com.example.streetdog.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.streetdog.AppDb
import com.example.streetdog.Dog
import com.example.streetdog.Fmt
import com.example.streetdog.Level
import com.example.streetdog.Neuter
import com.example.streetdog.Options
import com.example.streetdog.PhotoCapture
import com.example.streetdog.R
import com.example.streetdog.VillageMapView
import com.example.streetdog.databinding.FragmentDogBinding
import com.example.streetdog.databinding.FragmentIdentifyBinding
import com.example.streetdog.databinding.FragmentMapBinding
import com.example.streetdog.databinding.FragmentQueryBinding
import com.example.streetdog.databinding.FragmentReportBinding
import com.example.streetdog.toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.google.zxing.BarcodeFormat

class MapFragment : BaseFragment(R.layout.fragment_map, "街犬共管地圖") {
    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentMapBinding.bind(view)
        val points = db.points()
        b.map.markers = points.map { VillageMapView.Marker(it, db.dogs(it.id).size) }
        b.map.onMarkerClick = { open(it.id) }
        points.forEach { p ->
            val n = db.dogs(p.id).size
            b.pointList.addRow(p.publicName, "$n 隻列管犬，都有照顧者負責", "有人管", R.color.level_ok) { open(p.id) }
        }
        b.office.setOnClickListener { main.push(OfficeFragment()) }
    }

    private fun open(pointId: Long) = main.push(IdentifyFragment().withArgs("pointId" to pointId))
}

class IdentifyFragment : BaseFragment(R.layout.fragment_identify, "認識這隻狗") {
    private val scan = registerForActivityResult(ScanContract()) { r -> r.contents?.let { openCode(it) } }
    private var coat: String? = null
    private var binding: FragmentIdentifyBinding? = null

    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentIdentifyBinding.bind(view)
        binding = b
        b.search.setOnClickListener { openCode(b.codeInput.text.toString()) }
        b.scan.setOnClickListener {
            scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("對準項圈牌上的 QR Code").setBeepEnabled(false).setOrientationLocked(false))
        }
        b.coatFilter.options(listOf("全部") + Options.coats, listOf("全部")) { sel ->
            coat = sel.firstOrNull()?.takeIf { it != "全部" }
            render()
        }
        render()
    }

    private fun render() {
        val b = binding ?: return
        val pointId = arguments.longOrNull("pointId")
        val list = db.dogs(pointId, coat)
        val names = db.points().associateBy({ it.id }, { it.publicName })
        b.dogList.removeAllViews()
        list.forEach { d -> b.dogList.addDogCompare(d, names[d.pointId].orEmpty(), db.photos(d.id)) { openDog(d) } }
        b.empty.isVisible = list.isEmpty()
    }

    private fun openCode(code: String) {
        val d = db.dogByCode(code)
        if (d == null) requireContext().toast("找不到編號「${code.trim()}」，請從下方照片比對") else openDog(d)
    }

    private fun openDog(d: Dog) = main.push(DogFragment().withArgs("dogId" to d.id))

    override fun onDestroyView() { binding = null; super.onDestroyView() }
}

class DogFragment : BaseFragment(R.layout.fragment_dog, "犬隻檔案") {
    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentDogBinding.bind(view)
        val dog = db.dog(requireArguments().getLong("dogId"))
        val point = db.point(dog.pointId)
        val angleLabels = listOf("正面", "左側", "右側")
        db.photos(dog.id).forEachIndexed { i, uri ->
            val cell = layoutInflater.inflate(R.layout.view_photo_cell, b.gallery, false)
            cell.findViewById<ImageView>(R.id.image).showPhoto(uri, 640)
            cell.findViewById<TextView>(R.id.caption).text = angleLabels.getOrElse(i) { "照片" }
            b.gallery.addView(cell)
        }
        b.name.text = dog.name
        b.code.text = "編號 ${dog.code}・${point.publicName}"
        b.neuter.text = Neuter.label(dog.neuterStatus)
        b.vaccine.text = dog.vaccineDate?.let { Fmt.date(it) } ?: "尚未確認"
        b.tags.options(dog.tags.ifEmpty { listOf("尚未標註") }, single = false)
        for (i in 0 until b.tags.childCount) b.tags.getChildAt(i).isClickable = false
        b.caretaker.text = db.caretakerCode(point.primaryId)
        val (done, total) = db.responseStats(dog.id)
        b.stats.text = if (total == 0) "目前沒有關於牠的回報" else "關於牠的 $total 則回報，照顧者已回應 $done 則"
        b.qr.setImageBitmap(BarcodeEncoder().encodeBitmap(dog.code, BarcodeFormat.QR_CODE, 320, 320))
        b.contact.setOnClickListener { contact(dog) }
        b.report.setOnClickListener {
            main.push(ReportFragment().withArgs("pointId" to dog.pointId, "dogId" to dog.id))
        }
    }

    private fun contact(dog: Dog) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("想問照顧者什麼？")
            .setItems(Options.questions.toTypedArray()) { _, i ->
                val code = db.createReport(dog.pointId, dog.id, Level.ASK, Options.questions[i], null)
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("已匿名送給照顧者")
                    .setMessage("用這組代碼可以查到對方的回覆：\n\n$code\n\n雙方都看不到彼此的姓名與電話。")
                    .setPositiveButton("知道了", null)
                    .show()
            }
            .setNegativeButton("取消", null)
            .show()
    }
}

class ReportFragment : BaseFragment(R.layout.fragment_report, "匿名回報") {
    private var level = 0
    private var photo: String? = null
    private var b: FragmentReportBinding? = null
    private val capture = PhotoCapture(this) { path ->
        photo = path
        b?.let { it.photoPreview.isVisible = true; it.photoPreview.showPhoto(path, 640) }
    }

    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentReportBinding.bind(view)
        this.b = b
        val points = db.points()
        val presetPoint = arguments.longOrNull("pointId")?.let { id -> points.first { it.id == id } }
        val presetDog = arguments.longOrNull("dogId")?.let { db.dog(it) }

        fun dogChoices(pointName: String?) {
            val p = points.firstOrNull { it.publicName == pointName }
            val labels = if (p == null) emptyList() else listOf("不確定是哪隻") + db.dogs(p.id).map { "${it.name} ${it.code}" }
            b.dogChips.options(labels, listOfNotNull(presetDog?.takeIf { it.pointId == p?.id }?.let { "${it.name} ${it.code}" }))
        }
        b.pointChips.options(points.map { it.publicName }, listOfNotNull(presetPoint?.publicName)) { dogChoices(it.firstOrNull()) }
        dogChoices(presetPoint?.publicName)

        val labels = mapOf(
            Level.OBSERVE to Pair(b.level1, "行為觀察｜看到狗有狀況，沒有追人"),
            Level.CHASE to Pair(b.level2, "追逐｜狗追人、追車，沒有咬傷"),
            Level.ATTACK to Pair(b.level3, "攻擊｜有咬人或造成受傷")
        )
        labels.forEach { (lv, pair) ->
            val (rb: RadioButton, text) = pair
            rb.text = text
            rb.buttonTintList = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), Level.color(lv)))
            rb.setOnClickListener { level = lv }
        }

        b.takePhoto.setOnClickListener { capture.capture() }
        b.next.setOnClickListener { toConfirm(b, points.firstOrNull { it.publicName == b.pointChips.selectedTexts.firstOrNull() }) }
        b.edit.setOnClickListener { show(b, b.formPanel) }
    }

    private fun show(b: FragmentReportBinding, panel: LinearLayout) {
        listOf(b.formPanel, b.confirmPanel, b.donePanel).forEach { it.isVisible = it === panel }
        b.scroll.scrollTo(0, 0)
    }

    private fun toConfirm(b: FragmentReportBinding, point: com.example.streetdog.FeedingPoint?) {
        if (point == null) { requireContext().toast("請選擇發生的區域"); return }
        if (level == 0) { requireContext().toast("請選擇狀況的等級"); return }
        val dogLabel = b.dogChips.selectedTexts.firstOrNull()?.takeIf { it != "不確定是哪隻" }
        b.summary.text = buildString {
            append("區域：${point.publicName}\n")
            append("等級：${Level.label(level)}\n")
            append("狗：${dogLabel ?: "不確定是哪隻"}\n")
            val d = b.description.text.toString().trim()
            if (d.isNotEmpty()) append("描述：$d")
        }.trim()
        val attack = level == Level.ATTACK
        b.rule.text = if (attack) "「攻擊」是唯一會同步主管機關的等級。這則回報會送達該區照顧者，並通知主管機關。"
        else "這則回報只會送到該區照顧者，不會通知主管機關，也不會變成捕捉申請。"
        b.ruleCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(), if (attack) R.color.tag_light else R.color.brand_light))
        b.submit.setOnClickListener {
            val dog = dogLabel?.substringAfterLast(' ')?.let { db.dogByCode(it) }
            val code = db.createReport(point.id, dog?.id, level, b.description.text.toString().trim(), photo)
            b.accessCode.text = code
            b.copy.setOnClickListener {
                val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("回報代碼", code))
                requireContext().toast("已複製代碼")
            }
            b.goQuery.setOnClickListener { main.push(QueryFragment().withArgs("code" to code)) }
            show(b, b.donePanel)
        }
        show(b, b.confirmPanel)
    }

    override fun onDestroyView() { b = null; super.onDestroyView() }
}

class QueryFragment : BaseFragment(R.layout.fragment_query, "查詢回應") {
    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentQueryBinding.bind(view)
        b.lookup.setOnClickListener { render(b, b.codeInput.text.toString()) }
        arguments?.getString("code")?.let { b.codeInput.setText(it); render(b, it) }
    }

    private fun render(b: FragmentQueryBinding, code: String) {
        db.runEscalation()
        val r = db.reportByCode(code)
        b.resultCard.isVisible = true
        if (r == null) {
            b.resultTitle.text = "查不到這組代碼"
            b.resultBody.text = "請確認代碼是否輸入正確。"
            b.resultMeta.text = ""
            return
        }
        val remaining = (r.createdAt + AppDb.H72 - System.currentTimeMillis()) / 3600_000L
        when {
            r.responseText != null -> {
                b.resultTitle.text = "照顧者回覆了"
                b.resultBody.text = "「${r.responseText}」"
            }
            r.escalatedAt != null -> {
                b.resultTitle.text = "已通知里長"
                b.resultBody.text = "照顧者超過 72 小時沒有回應，系統已自動通知里長協助。"
            }
            r.level == Level.ASK -> {
                b.resultTitle.text = "已送達照顧者"
                b.resultBody.text = "問題已匿名送出，請稍後再查。"
            }
            else -> {
                b.resultTitle.text = "已送達照顧者"
                b.resultBody.text = "照顧者還有約 ${remaining.coerceAtLeast(0)} 小時可以回應，逾時會自動通知里長。"
            }
        }
        b.resultMeta.text = buildString {
            append("${Level.label(r.level)}・${db.point(r.pointId).publicName}・${Fmt.dateTime(r.createdAt)}")
            if (r.authoritySynced) append("\n此則為攻擊等級，已同步主管機關")
        }
    }
}
