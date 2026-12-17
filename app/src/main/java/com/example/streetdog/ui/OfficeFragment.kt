package com.example.streetdog.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintJob
import android.print.PrintManager
import android.util.Base64
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.isVisible
import com.example.streetdog.Fmt
import com.example.streetdog.ImageStore
import com.example.streetdog.Level
import com.example.streetdog.Neuter
import com.example.streetdog.R
import com.example.streetdog.databinding.FragmentOfficeBinding
import java.io.ByteArrayOutputStream

/** 里辦公處：72 小時逾時通知（AC-1.3）與紙本對照表（AC-2.3）。 */
class OfficeFragment : BaseFragment(R.layout.fragment_office, "里辦公處") {
    private var printer: WebView? = null
    private var job: PrintJob? = null
    private var binding: FragmentOfficeBinding? = null

    private val prefs get() = requireContext().getSharedPreferences("office", Context.MODE_PRIVATE)

    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentOfficeBinding.bind(view)
        db.runEscalation()
        val list = db.escalatedReports()
        b.empty.isVisible = list.isEmpty()
        list.forEach { r ->
            val hours = (System.currentTimeMillis() - r.createdAt) / 3600_000L
            b.notices.addRow("${Level.label(r.level)}・${db.point(r.pointId).publicName}", "$hours 小時未回應\n${r.description}", "待協助", R.color.level_danger)
        }
        renderStatus(b)
        b.print.setOnClickListener { print(b) }
    }

    private fun renderStatus(b: FragmentOfficeBinding) {
        val printed = prefs.getLong("printed", 0)
        val updated = db.lastDataUpdate()
        b.paperStatus.text = when {
            printed == 0L -> "尚未產生紙本對照表，請先產生。"
            updated <= printed -> "紙本是最新的（${Fmt.date(printed)} 產生）。"
            else -> {
                val days = 7 - (System.currentTimeMillis() - updated) / (24 * 3600_000L)
                if (days > 0) "資料有更新，請在 $days 天內重新產生。" else "紙本已超過 7 天未更新，請立刻重新產生。"
            }
        }
    }

    private fun html(): String {
        val points = db.points()
        val rows = db.dogs().joinToString("") { d ->
            val images = db.photos(d.id).take(3).joinToString("") { uri ->
                val bmp = ImageStore.load(uri, 220)
                val out = ByteArrayOutputStream()
                bmp?.compress(Bitmap.CompressFormat.JPEG, 80, out)
                "<img src='data:image/jpeg;base64,${Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)}'>"
            }
            val area = points.first { it.id == d.pointId }
            val vaccine = d.vaccineDate?.let { Fmt.date(it) } ?: "尚未確認"
            "<tr><td class='p'>$images</td><td><b>${d.name}</b><br>${d.code}</td><td>${area.publicName}</td>" +
                "<td>${Neuter.label(d.neuterStatus)}<br>疫苗 $vaccine</td><td>${d.tags.joinToString("、")}</td><td>${db.caretakerCode(area.primaryId)}</td></tr>"
        }
        return """<html><head><meta charset='utf-8'><style>
            body{font-family:sans-serif;font-size:12px}table{border-collapse:collapse;width:100%}
            td,th{border:1px solid #888;padding:4px;vertical-align:middle}img{width:58px;height:58px;margin-right:2px}.p{white-space:nowrap}
            tr{page-break-inside:avoid}
            </style></head><body><h2>街犬對照表（里辦公處）</h2><p>資料日期：${Fmt.date(System.currentTimeMillis())}。不刊登照顧者姓名與電話。</p>
            <table><tr><th>照片</th><th>名字／編號</th><th>區域</th><th>健康</th><th>性情</th><th>照顧者代號</th></tr>$rows</table></body></html>"""
    }

    private fun print(b: FragmentOfficeBinding) {
        val web = WebView(requireContext())
        printer = web
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = requireContext().getSystemService(Context.PRINT_SERVICE) as PrintManager
                job = pm.print("街犬對照表", view.createPrintDocumentAdapter("街犬對照表"), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
                binding = b
            }
        }
        web.loadDataWithBaseURL(null, html(), "text/html", "utf-8", null)
    }

    /** 只有真的送出列印才記錄日期；在列印畫面按取消不算。 */
    override fun onResume() {
        super.onResume()
        val j = job ?: return
        if (j.isQueued || j.isStarted || j.isCompleted) {
            prefs.edit().putLong("printed", System.currentTimeMillis()).apply()
            job = null
        } else if (j.isCancelled || j.isFailed) {
            job = null
        }
        binding?.let { renderStatus(it) }
    }

    override fun onDestroyView() { printer = null; binding = null; super.onDestroyView() }
}
