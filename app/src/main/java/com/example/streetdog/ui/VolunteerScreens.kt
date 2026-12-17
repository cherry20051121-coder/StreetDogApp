package com.example.streetdog.ui

import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.streetdog.CareTask
import com.example.streetdog.FeedingPoint
import com.example.streetdog.Fmt
import com.example.streetdog.Level
import com.example.streetdog.Neuter
import com.example.streetdog.Options
import com.example.streetdog.PhotoCapture
import com.example.streetdog.R
import com.example.streetdog.VoiceMemo
import com.example.streetdog.databinding.FragmentAddDogBinding
import com.example.streetdog.databinding.FragmentCareEditBinding
import com.example.streetdog.databinding.FragmentInboxBinding
import com.example.streetdog.databinding.FragmentPointBinding
import com.example.streetdog.databinding.FragmentTaskCardBinding
import com.example.streetdog.databinding.FragmentVolunteerBinding
import com.example.streetdog.toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class VolunteerFragment : BaseFragment(R.layout.fragment_volunteer, "志工") {
    override fun onViewCreated(view: View, s: Bundle?) = render(FragmentVolunteerBinding.bind(view))

    private fun render(b: FragmentVolunteerBinding) {
        val me = Session.current(requireContext())
        b.loginPanel.isVisible = me == null
        b.homePanel.isVisible = me != null
        if (me == null) {
            b.lineLogin.setOnClickListener { pickAccount(b) }
            return
        }
        b.who.text = db.caretakerCode(me)
        b.logout.setOnClickListener { Session.logout(requireContext()); render(b) }
        b.addDog.setOnClickListener { main.push(AddDogFragment()) }
        val pending = db.pendingCount(me)
        b.inbox.text = if (pending > 0) "有 $pending 則回報等你回應" else "查看居民回報"
        b.inbox.setOnClickListener { main.push(InboxFragment()) }

        b.requests.removeAllViews()
        db.incomingSubs(me).forEach { r ->
            val p = db.point(r.pointId)
            b.requests.addRow("${db.caretakerCode(r.fromCaretaker)} 請你代班", "${p.privateName}・點一下接受", "代班請求", R.color.tag) {
                db.acceptSub(r.id, me)
                requireContext().toast("已接受代班，可以看任務卡了")
                render(b)
            }
        }
        db.acceptedSubs(me).forEach { r ->
            val p = db.point(r.pointId)
            b.requests.addRow("代班中：${p.privateName}", "點一下打開任務卡", "代班中", R.color.level_ok) { openCard(p) }
        }

        b.points.removeAllViews()
        db.pointsOf(me).forEach { p ->
            val active = db.activeSub(p.id)
            val state = when (active?.status) { "PENDING" -> "等人接代班"; "ACCEPTED" -> "代班中"; else -> null }
            b.points.addRow(p.privateName, "${db.dogs(p.id).size} 隻", state, R.color.tag) {
                main.push(PointFragment().withArgs("pointId" to p.id))
            }
        }
        b.noPoints.isVisible = b.points.childCount == 0
        b.addDog.isVisible = b.points.childCount > 0
    }

    private fun openCard(p: FeedingPoint) = main.push(TaskCardFragment().withArgs("pointId" to p.id))

    private fun pickAccount(b: FragmentVolunteerBinding) {
        val accounts = db.caretakers()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("示範登入：選擇 LINE 帳號")
            .setItems(accounts.map { it.displayCode }.toTypedArray()) { _, i ->
                Session.login(requireContext(), accounts[i].id)
                render(b)
            }
            .setNegativeButton("取消", null)
            .show()
    }
}

class AddDogFragment : BaseFragment(R.layout.fragment_add_dog, "新增狗狗") {
    private val photos = arrayOfNulls<String>(3)
    private var slot = 0
    private var voicePath: String? = null
    private var b: FragmentAddDogBinding? = null
    private val startedAt = SystemClock.elapsedRealtime()
    private val capture = PhotoCapture(this) { p -> photos[slot] = p; refreshPhotos() }
    private val voice = VoiceMemo(this) { rec, path ->
        if (path != null) voicePath = path
        b?.record?.text = if (rec) "■ 錄音中，按一下停止" else if (voicePath != null) "重新錄一段" else "● 按一下，講牠的事情"
        b?.play?.isVisible = voicePath != null && !rec
    }

    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentAddDogBinding.bind(view)
        this.b = b
        val me = Session.current(requireContext()) ?: run { main.back(); return }
        val points = db.pointsOf(me)
        b.pointChips.options(points.map { it.privateName }, points.take(1).map { it.privateName })
        b.coatChips.options(Options.coats, listOf("黃"))
        b.nameChips.options(Options.names, listOf("阿黃"))
        b.neuterChips.options(Neuter.options, listOf("不知道"))
        b.vaccineChips.options(listOf("今天剛打", "不知道"), listOf("不知道"))
        b.tagChips.options(Options.tags, single = false)
        val views = listOf(b.shot1, b.shot2, b.shot3)
        views.forEachIndexed { i, v -> v.setOnClickListener { slot = i; capture.capture() } }
        b.demoPhotos.setOnClickListener {
            val coat = b.coatChips.selectedTexts.firstOrNull() ?: "黃"
            val seed = (SystemClock.elapsedRealtime() % 40).toInt()
            for (i in 0..2) photos[i] = "art:$coat:$i:$seed"
            refreshPhotos()
        }
        b.record.setOnClickListener { voice.toggle() }
        b.play.setOnClickListener { voicePath?.let { VoiceMemo.play(requireContext(), it) } }
        b.save.setOnClickListener { save(b, points) }
    }

    private fun refreshPhotos() {
        val b = b ?: return
        listOf(b.shot1, b.shot2, b.shot3).forEachIndexed { i, v -> photos[i]?.let { v.showPhoto(it, 320); v.setPadding(0, 0, 0, 0) } }
    }

    private fun save(b: FragmentAddDogBinding, points: List<FeedingPoint>) {
        val taken = photos.filterNotNull()
        if (taken.size < 3) { requireContext().toast("還要拍 ${3 - taken.size} 張照片"); return }
        val point = points.firstOrNull { it.privateName == b.pointChips.selectedTexts.firstOrNull() } ?: run {
            requireContext().toast("請點選餵食點"); return
        }
        voice.stop()
        val vaccine = if (b.vaccineChips.selectedTexts.firstOrNull() == "今天剛打") System.currentTimeMillis() else null
        val code = db.addDog(
            point.id, b.nameChips.selectedTexts.firstOrNull() ?: "新朋友", b.coatChips.selectedTexts.firstOrNull() ?: "黃",
            Neuter.fromOption(b.neuterChips.selectedTexts.firstOrNull()), vaccine, b.tagChips.selectedTexts, taken, voicePath
        )
        val seconds = (SystemClock.elapsedRealtime() - startedAt) / 1000
        requireContext().toast("建檔完成：$code（花了 $seconds 秒）")
        main.back()
    }

    override fun onDestroyView() { voice.stop(); b = null; super.onDestroyView() }
}

class PointFragment : BaseFragment(R.layout.fragment_point, "餵食點管理") {
    override fun onViewCreated(view: View, s: Bundle?) = render(FragmentPointBinding.bind(view))

    private fun render(b: FragmentPointBinding) {
        val me = Session.current(requireContext()) ?: run { main.back(); return }
        val p = db.point(requireArguments().getLong("pointId"))
        b.name.text = p.privateName
        b.dogs.removeAllViews()
        db.dogs(p.id).forEach { d ->
            val care = db.careTask(d.id)
            val note = listOf(care.medication, care.feedingNote).filter { it.isNotEmpty() }.joinToString("・").ifEmpty { "點一下補照護細節" }
            b.dogs.addRow("${d.name}　${d.code}", note, photo = db.photos(d.id).firstOrNull()) {
                main.push(CareEditFragment().withArgs("dogId" to d.id))
            }
        }

        val others = db.caretakers().filter { it.id != me }
        val chosen = db.backups(p.id)
        b.backupChips.options(others.map { it.displayCode }, others.filter { it.id in chosen }.map { it.displayCode }, single = false) { sel ->
            if (sel.size > 2) {
                requireContext().toast("代班人最多 2 位")
                b.backupChips.post { render(b) }
            } else {
                db.setBackups(p.id, others.filter { it.displayCode in sel }.map { it.id })
            }
        }

        val active = db.activeSub(p.id)
        b.subStatus.text = when (active?.status) {
            "PENDING" -> "已發出代班請求，等代班人接受"
            "ACCEPTED" -> "${db.caretakerCode(active.acceptedBy ?: 0)} 正在代班"
            else -> "目前沒有代班"
        }
        b.sendSub.text = if (active == null) "我要請代班（一鍵送出）" else "我回來了，結束代班"
        b.sendSub.setOnClickListener {
            if (active != null) db.endSub(active.id)
            else if (db.backups(p.id).isEmpty()) { requireContext().toast("請先點選代班人"); return@setOnClickListener }
            else db.sendSub(p.id, me)
            render(b)
        }
        b.previewCard.setOnClickListener { main.push(TaskCardFragment().withArgs("pointId" to p.id)) }
    }
}

class CareEditFragment : BaseFragment(R.layout.fragment_care_edit, "照護細節") {
    private var voicePath: String? = null
    private var b: FragmentCareEditBinding? = null
    private val voice = VoiceMemo(this) { rec, path ->
        if (path != null) voicePath = path
        b?.record?.text = if (rec) "■ 錄音中，按一下停止" else if (voicePath != null) "重新錄一段" else "● 按一下，用講的記下來"
        b?.play?.isVisible = voicePath != null && !rec
    }

    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentCareEditBinding.bind(view)
        this.b = b
        val dog = db.dog(requireArguments().getLong("dogId"))
        val care = db.careTask(dog.id)
        voicePath = care.voiceMemo
        b.title.text = "${dog.name}　${dog.code}"
        db.photos(dog.id).firstOrNull()?.let { b.photo.showPhoto(it, 400) }
        val others = db.dogs(dog.pointId).filter { it.id != dog.id }
        b.medChips.options(Options.medications, listOfNotNull(care.medication.takeIf { it.isNotEmpty() }))
        b.placeChips.options(Options.medPlaces, listOfNotNull(care.medPlace.takeIf { it.isNotEmpty() }))
        b.feedChips.options(Options.feedingNotes, listOfNotNull(care.feedingNote.takeIf { it.isNotEmpty() }))
        b.tabooDogChips.options(others.map { it.name }, others.filter { it.id == care.tabooDogId }.map { it.name })
        b.tabooNoteChips.options(Options.tabooNotes, listOfNotNull(care.tabooNote.takeIf { it.isNotEmpty() }))
        b.tagChips.options(Options.tags, dog.tags, single = false)
        b.neuterChips.options(Neuter.options, listOf(if (dog.neuterStatus == Neuter.UNKNOWN) "不知道" else Neuter.label(dog.neuterStatus)))
        b.vaccineNow.isChecked = false
        b.vaccineLast.text = "上次打針：" + (dog.vaccineDate?.let { Fmt.date(it) } ?: "不知道")
        b.record.text = if (voicePath != null) "重新錄一段" else "● 按一下，用講的記下來"
        b.play.isVisible = voicePath != null
        b.record.setOnClickListener { voice.toggle() }
        b.play.setOnClickListener { voicePath?.let { VoiceMemo.play(requireContext(), it) } }
        b.save.setOnClickListener {
            voice.stop()
            db.saveCare(
                CareTask(
                    dog.id, b.medChips.selectedTexts.firstOrNull().orEmpty(), b.placeChips.selectedTexts.firstOrNull().orEmpty(),
                    b.feedChips.selectedTexts.firstOrNull().orEmpty(),
                    others.firstOrNull { it.name == b.tabooDogChips.selectedTexts.firstOrNull() }?.id,
                    b.tabooNoteChips.selectedTexts.firstOrNull().orEmpty(), voicePath
                )
            )
            val vaccine = if (b.vaccineNow.isChecked) System.currentTimeMillis() else dog.vaccineDate
            db.updateDogProfile(dog.id, Neuter.fromOption(b.neuterChips.selectedTexts.firstOrNull()), vaccine, b.tagChips.selectedTexts)
            requireContext().toast("記好了")
            main.back()
        }
    }

    override fun onDestroyView() { voice.stop(); b = null; super.onDestroyView() }
}

/** AC-3.3：代班人只看到簡化任務卡；資料都在手機上，沒有網路也能看。 */
class TaskCardFragment : BaseFragment(R.layout.fragment_task_card, "代班任務卡") {
    override fun onViewCreated(view: View, s: Bundle?) {
        val b = FragmentTaskCardBinding.bind(view)
        val p = db.point(requireArguments().getLong("pointId"))
        val dogs = db.dogs(p.id)
        val cares = dogs.associate { it.id to db.careTask(it.id) }
        val photo = dogs.associate { it.id to db.photos(it.id).firstOrNull() }
        b.place.text = p.privateName
        b.count.text = "今天要餵 ${dogs.size} 隻"

        val medicated = dogs.filter { cares[it.id]?.medication?.isNotEmpty() == true }
        medicated.forEach { d ->
            val c = cares.getValue(d.id)
            b.meds.addRow("${d.name} 要吃${c.medication}", "藥放在：${c.medPlace.ifEmpty { "問主要照顧者" }}" + (if (c.feedingNote.isNotEmpty()) "・${c.feedingNote}" else ""), photo = photo[d.id])
        }
        b.noMeds.isVisible = medicated.isEmpty()

        val pairs = dogs.mapNotNull { d -> cares[d.id]?.tabooDogId?.let { other -> setOf(d.id, other) } }.distinct()
        pairs.forEach { pair ->
            val names = pair.map { id -> dogs.firstOrNull { it.id == id }?.name ?: "另一隻" }
            b.pairs.addRow(names.joinToString(" 跟 "), "不能同時放飯，要分開")
        }
        b.noPairs.isVisible = pairs.isEmpty()

        var noteCount = 0
        dogs.forEach { d ->
            val c = cares.getValue(d.id)
            if (c.tabooNote.isNotEmpty() || c.voiceMemo != null) {
                noteCount++
                val row = b.notes.addRow(d.name, c.tabooNote.ifEmpty { "有語音交代" }, if (c.voiceMemo != null) "▶ 聽語音" else null, R.color.brand, photo[d.id])
                c.voiceMemo?.let { v -> row.root.setOnClickListener { VoiceMemo.play(requireContext(), v) } }
            }
        }
        b.noNotes.isVisible = noteCount == 0
    }
}

class InboxFragment : BaseFragment(R.layout.fragment_inbox, "居民回報") {
    override fun onViewCreated(view: View, s: Bundle?) = render(FragmentInboxBinding.bind(view))

    private fun render(b: FragmentInboxBinding) {
        val me = Session.current(requireContext()) ?: run { main.back(); return }
        db.runEscalation()
        val list = db.reportsFor(me)
        b.list.removeAllViews()
        b.empty.isVisible = list.isEmpty()
        list.forEach { r ->
            val dogLabel = r.dogId?.let { db.dog(it) }?.let { "${it.name} ${it.code}" } ?: "不確定是哪隻"
            val p = db.point(r.pointId)
            val desc = listOf(dogLabel, p.privateName, Fmt.dateTime(r.createdAt), r.description).filter { it.isNotEmpty() }.joinToString("\n")
            val sub = desc + (r.responseText?.let { "\n你回覆：「$it」" } ?: if (r.escalatedAt != null) "\n已超過 72 小時，已通知里長" else "")
            b.list.addRow(Level.label(r.level), sub, if (r.responseText == null) "等回應" else "已回應", if (r.responseText == null) Level.color(r.level) else R.color.muted, r.photo) {
                if (r.responseText != null) return@addRow
                val replies = (if (r.level == Level.ASK) Options.askReplies else Options.replies).toTypedArray()
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("點一句回給對方")
                    .setItems(replies) { _, i -> db.respond(r.id, replies[i]); render(b) }
                    .setNegativeButton("取消", null)
                    .show()
            }
        }
    }
}
