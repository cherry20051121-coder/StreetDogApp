package com.example.streetdog

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.SecureRandom

class AppDb private constructor(ctx: Context) :
    SQLiteOpenHelper(ctx.applicationContext, "streetdog.db", null, 1) {

    companion object {
        const val H72 = 72 * 3600_000L
        private const val DAY = 24 * 3600_000L

        @Volatile
        private var instance: AppDb? = null

        fun get(c: Context): AppDb = instance ?: synchronized(this) {
            instance ?: AppDb(c).also { instance = it }
        }
    }

    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL(
            """CREATE TABLE caretakers(
            caretaker_id INTEGER PRIMARY KEY, line_user_id TEXT UNIQUE NOT NULL, display_code TEXT NOT NULL,
            real_name_encrypted TEXT, contact_encrypted TEXT)"""
        )
        d.execSQL(
            """CREATE TABLE feeding_points(
            point_id INTEGER PRIMARY KEY, letter TEXT NOT NULL, public_name TEXT NOT NULL, private_name TEXT NOT NULL,
            village TEXT NOT NULL, geohash TEXT NOT NULL, map_x REAL NOT NULL, map_y REAL NOT NULL,
            primary_caretaker_id INTEGER NOT NULL REFERENCES caretakers(caretaker_id))"""
        )
        d.execSQL(
            """CREATE TABLE point_backups(
            point_id INTEGER NOT NULL, caretaker_id INTEGER NOT NULL, PRIMARY KEY(point_id, caretaker_id))"""
        )
        d.execSQL(
            """CREATE TABLE dogs(
            dog_id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT UNIQUE NOT NULL, name TEXT NOT NULL, coat TEXT NOT NULL,
            neuter_status INTEGER NOT NULL, vaccine_date INTEGER, temperament_tags TEXT NOT NULL,
            feeding_point_id INTEGER NOT NULL REFERENCES feeding_points(point_id), status TEXT NOT NULL, updated_at INTEGER NOT NULL)"""
        )
        d.execSQL(
            """CREATE TABLE dog_photos(
            photo_id INTEGER PRIMARY KEY AUTOINCREMENT, dog_id INTEGER NOT NULL, uri TEXT NOT NULL, angle INTEGER NOT NULL)"""
        )
        // 刻意沒有 reporter 相關欄位
        d.execSQL(
            """CREATE TABLE reports(
            report_id INTEGER PRIMARY KEY AUTOINCREMENT, dog_id INTEGER, point_id INTEGER NOT NULL, level INTEGER NOT NULL,
            description TEXT NOT NULL, photo TEXT, created_at INTEGER NOT NULL, response_text TEXT, responded_at INTEGER,
            access_code TEXT UNIQUE NOT NULL, authority_synced INTEGER NOT NULL, escalated_at INTEGER)"""
        )
        d.execSQL(
            """CREATE TABLE care_tasks(
            task_id INTEGER PRIMARY KEY AUTOINCREMENT, dog_id INTEGER UNIQUE NOT NULL, medication TEXT NOT NULL, med_place TEXT NOT NULL,
            feeding_note TEXT NOT NULL, taboo_dog_id INTEGER, taboo_note TEXT NOT NULL, voice_memo_url TEXT)"""
        )
        d.execSQL(
            """CREATE TABLE substitute_requests(
            request_id INTEGER PRIMARY KEY AUTOINCREMENT, point_id INTEGER NOT NULL, from_caretaker_id INTEGER NOT NULL,
            status TEXT NOT NULL, accepted_by INTEGER, created_at INTEGER NOT NULL)"""
        )
        seed(d)
    }

    override fun onUpgrade(d: SQLiteDatabase, oldV: Int, newV: Int) = Unit

    // ---------- 示範資料：取自企劃書的虛構 Persona 情境，非真實個資 ----------
    private fun seed(d: SQLiteDatabase) {
        fun care(id: Long, code: String, realName: String, phone: String) = d.insertOrThrow("caretakers", null, ContentValues().apply {
            put("caretaker_id", id)
            put("line_user_id", "demo_line_$code")
            put("display_code", "志工 $code")
            put("real_name_encrypted", Crypto.encrypt(realName))
            put("contact_encrypted", Crypto.encrypt(phone))
        })
        care(1, "A-01", "陳美玲（虛構）", "0900000001")
        care(2, "A-02", "阿田（虛構）", "0900000002")
        care(3, "A-03", "示範志工（虛構）", "0900000003")

        fun point(id: Long, l: String, pub: String, pri: String, gh: String, x: Float, y: Float, p: Long) =
            d.insertOrThrow("feeding_points", null, ContentValues().apply {
                put("point_id", id); put("letter", l); put("public_name", pub); put("private_name", pri)
                put("village", "示範里"); put("geohash", gh); put("map_x", x); put("map_y", y); put("primary_caretaker_id", p)
            })
        point(1, "A", "A 區・市場周邊", "市場後面鐵皮倉庫", "wsjtt4", 0.30f, 0.34f, 1)
        point(2, "B", "B 區・排水溝周邊", "排水溝橋下", "wsjtt2", 0.73f, 0.27f, 1)
        point(3, "C", "C 區・工業區周邊", "工業區外圍空地", "wsjtmp", 0.68f, 0.76f, 1)
        listOf(1L to 2L, 2L to 2L, 3L to 2L, 3L to 3L).forEach { (p, c) ->
            d.insertOrThrow("point_backups", null, ContentValues().apply { put("point_id", p); put("caretaker_id", c) })
        }

        val now = System.currentTimeMillis()
        data class S(val code: String, val name: String, val coat: String, val neuter: Int, val vaxDays: Int?, val tags: String, val point: Long)
        val dogs = listOf(
            S("CY-A-01", "阿黑", "黑", Neuter.YES, 60, "怕機車|會追腳踏車", 1),
            S("CY-A-02", "小虎", "花", Neuter.YES, 45, "對孩童友善|親人", 1),
            S("CY-A-03", "阿黃", "黃", Neuter.YES, 120, "親人", 1),
            S("CY-A-04", "皮皮", "棕", Neuter.NO, null, "愛吠", 1),
            S("CY-A-05", "小白", "白", Neuter.YES, 30, "膽小|怕機車", 1),
            S("CY-B-01", "來福", "棕", Neuter.YES, 90, "怕男生", 2),
            S("CY-B-02", "小花", "花", Neuter.YES, 200, "對孩童友善", 2),
            S("CY-C-01", "旺財", "黃", Neuter.YES, 75, "親人|愛吠", 3),
            S("CY-C-02", "黑妹", "黑", Neuter.YES, 50, "怕男生|膽小", 3),
            S("CY-C-03", "雪球", "白", Neuter.UNKNOWN, null, "膽小", 3),
            S("CY-C-04", "咖啡", "棕", Neuter.YES, 150, "不要摸頭", 3)
        )
        dogs.forEachIndexed { i, s ->
            val id = d.insertOrThrow("dogs", null, ContentValues().apply {
                put("code", s.code); put("name", s.name); put("coat", s.coat); put("neuter_status", s.neuter)
                if (s.vaxDays != null) put("vaccine_date", now - s.vaxDays * DAY)
                put("temperament_tags", s.tags); put("feeding_point_id", s.point); put("status", "在地照顧中"); put("updated_at", now - 2 * DAY)
            })
            for (angle in 0..2) d.insertOrThrow("dog_photos", null, ContentValues().apply {
                put("dog_id", id); put("uri", "art:${s.coat}:$angle:$i"); put("angle", angle)
            })
        }

        fun task(dog: Long, med: String, place: String, feed: String, taboo: Long?, note: String) =
            d.insertOrThrow("care_tasks", null, ContentValues().apply {
                put("dog_id", dog); put("medication", med); put("med_place", place); put("feeding_note", feed)
                if (taboo != null) put("taboo_dog_id", taboo); put("taboo_note", note)
            })
        task(1, "心絲蟲藥", "攤子抽屜", "藥包在肉裡", 2, "怕機車聲，請牽車過去")
        task(2, "", "", "每天餵一次", 1, "")
        task(6, "", "", "放好就走", null, "怕男生，請慢慢來")
        task(9, "皮膚藥", "飼料袋內", "分開餵", null, "不要靠近，放下就走")

        fun report(dog: Long?, point: Long, level: Int, desc: String, hoursAgo: Int, resp: String?, code: String, escalated: Boolean) =
            d.insertOrThrow("reports", null, ContentValues().apply {
                if (dog != null) put("dog_id", dog)
                put("point_id", point); put("level", level); put("description", desc); put("created_at", now - hoursAgo * 3600_000L)
                if (resp != null) { put("response_text", resp); put("responded_at", now - (hoursAgo - 6) * 3600_000L) }
                put("access_code", code); put("authority_synced", 0)
                if (escalated) put("escalated_at", now - 8 * 3600_000L)
            })
        report(1, 1, Level.CHASE, "早上上學時間，黑色的狗追腳踏車", 30, "已安排行為評估", "DEMO2468", false)
        report(null, 1, Level.OBSERVE, "圍牆邊最近常有三四隻狗聚集", 5, null, "WAIT1357", false)
        report(6, 2, Level.CHASE, "傍晚有狗追機車", 80, null, "LATE9999", true)
    }

    // ---------- 查詢工具 ----------
    private inline fun <T> query(sql: String, vararg args: Any?, map: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c ->
            while (c.moveToNext()) out += map(c)
        }
        return out
    }

    private fun Cursor.s(n: String): String = getString(getColumnIndexOrThrow(n))
    private fun Cursor.sn(n: String): String? = getColumnIndexOrThrow(n).let { if (isNull(it)) null else getString(it) }
    private fun Cursor.l(n: String): Long = getLong(getColumnIndexOrThrow(n))
    private fun Cursor.ln(n: String): Long? = getColumnIndexOrThrow(n).let { if (isNull(it)) null else getLong(it) }
    private fun Cursor.i(n: String): Int = getInt(getColumnIndexOrThrow(n))

    private fun Cursor.toDog() = Dog(
        l("dog_id"), s("code"), s("name"), s("coat"), i("neuter_status"), ln("vaccine_date"),
        s("temperament_tags").split("|").filter { it.isNotBlank() }, l("feeding_point_id"), s("status"), l("updated_at")
    )

    private fun Cursor.toPoint() = FeedingPoint(
        l("point_id"), s("letter"), s("public_name"), s("private_name"), s("village"), s("geohash"),
        getFloat(getColumnIndexOrThrow("map_x")), getFloat(getColumnIndexOrThrow("map_y")), l("primary_caretaker_id")
    )

    private fun Cursor.toReport() = Report(
        l("report_id"), ln("dog_id"), l("point_id"), i("level"), s("description"), sn("photo"), l("created_at"),
        sn("response_text"), ln("responded_at"), s("access_code"), i("authority_synced") == 1, ln("escalated_at")
    )

    private fun Cursor.toSub() = SubstituteRequest(
        l("request_id"), l("point_id"), l("from_caretaker_id"), s("status"), ln("accepted_by"), l("created_at")
    )

    // ---------- 照顧者與餵食點 ----------
    fun caretakers() = query("SELECT caretaker_id, display_code FROM caretakers ORDER BY caretaker_id") {
        Caretaker(it.l("caretaker_id"), it.s("display_code"))
    }

    fun caretakerCode(id: Long) = query("SELECT display_code FROM caretakers WHERE caretaker_id=?", id) { it.s("display_code") }.firstOrNull() ?: "志工"
    fun points() = query("SELECT * FROM feeding_points ORDER BY letter") { it.toPoint() }
    fun point(id: Long) = query("SELECT * FROM feeding_points WHERE point_id=?", id) { it.toPoint() }.first()
    fun pointsOf(caretaker: Long) = query("SELECT * FROM feeding_points WHERE primary_caretaker_id=? ORDER BY letter", caretaker) { it.toPoint() }
    fun backups(pointId: Long) = query("SELECT caretaker_id FROM point_backups WHERE point_id=?", pointId) { it.l("caretaker_id") }

    fun setBackups(pointId: Long, ids: List<Long>) {
        require(ids.size <= 2) { "代班人最多 2 位" }
        writableDatabase.run {
            beginTransaction()
            try {
                delete("point_backups", "point_id=?", arrayOf(pointId.toString()))
                ids.forEach { insertOrThrow("point_backups", null, ContentValues().apply { put("point_id", pointId); put("caretaker_id", it) }) }
                setTransactionSuccessful()
            } finally { endTransaction() }
        }
    }

    // ---------- 犬隻 ----------
    fun dogs(pointId: Long? = null, coat: String? = null): List<Dog> {
        val where = ArrayList<String>()
        val args = ArrayList<Any?>()
        if (pointId != null) { where += "feeding_point_id=?"; args += pointId }
        if (coat != null) { where += "coat=?"; args += coat }
        val clause = if (where.isEmpty()) "" else "WHERE " + where.joinToString(" AND ")
        return query("SELECT * FROM dogs $clause ORDER BY code", *args.toTypedArray()) { it.toDog() }
    }

    fun dog(id: Long) = query("SELECT * FROM dogs WHERE dog_id=?", id) { it.toDog() }.first()
    fun dogByCode(code: String) = query("SELECT * FROM dogs WHERE code=?", code.trim().uppercase()) { it.toDog() }.firstOrNull()
    fun photos(dogId: Long) = query("SELECT uri FROM dog_photos WHERE dog_id=? ORDER BY angle", dogId) { it.s("uri") }

    fun addDog(pointId: Long, name: String, coat: String, neuter: Int, vaccineDate: Long?, tags: List<String>, photos: List<String>, voice: String?): String {
        require(photos.size >= 3) { "至少需要 3 張不同角度的照片" }
        val letter = point(pointId).letter
        val w = writableDatabase
        w.beginTransaction()
        try {
            val last = query("SELECT code FROM dogs WHERE feeding_point_id=? ORDER BY code DESC LIMIT 1", pointId) { it.s("code") }.firstOrNull()
            val next = (last?.substringAfterLast('-')?.toIntOrNull() ?: 0) + 1
            val code = "CY-$letter-%02d".format(next)
            val id = w.insertOrThrow("dogs", null, ContentValues().apply {
                put("code", code); put("name", name); put("coat", coat); put("neuter_status", neuter)
                if (vaccineDate != null) put("vaccine_date", vaccineDate)
                put("temperament_tags", tags.joinToString("|")); put("feeding_point_id", pointId)
                put("status", "在地照顧中"); put("updated_at", System.currentTimeMillis())
            })
            photos.forEachIndexed { i, uri -> w.insertOrThrow("dog_photos", null, ContentValues().apply { put("dog_id", id); put("uri", uri); put("angle", i) }) }
            w.insertOrThrow("care_tasks", null, ContentValues().apply {
                put("dog_id", id); put("medication", ""); put("med_place", ""); put("feeding_note", ""); put("taboo_note", "")
                if (voice != null) put("voice_memo_url", voice)
            })
            w.setTransactionSuccessful()
            return code
        } finally { w.endTransaction() }
    }

    fun updateDogProfile(id: Long, neuter: Int, vaccineDate: Long?, tags: List<String>) {
        writableDatabase.update("dogs", ContentValues().apply {
            put("neuter_status", neuter)
            if (vaccineDate == null) putNull("vaccine_date") else put("vaccine_date", vaccineDate)
            put("temperament_tags", tags.joinToString("|")); put("updated_at", System.currentTimeMillis())
        }, "dog_id=?", arrayOf(id.toString()))
    }

    fun lastDataUpdate() = query("SELECT MAX(updated_at) m FROM dogs") { it.l("m") }.first()

    // ---------- 照護交接 ----------
    fun careTask(dogId: Long) = query("SELECT * FROM care_tasks WHERE dog_id=?", dogId) {
        CareTask(it.l("dog_id"), it.s("medication"), it.s("med_place"), it.s("feeding_note"), it.ln("taboo_dog_id"), it.s("taboo_note"), it.sn("voice_memo_url"))
    }.firstOrNull() ?: CareTask(dogId)

    fun saveCare(t: CareTask) {
        writableDatabase.insertWithOnConflict("care_tasks", null, ContentValues().apply {
            put("dog_id", t.dogId); put("medication", t.medication); put("med_place", t.medPlace); put("feeding_note", t.feedingNote)
            if (t.tabooDogId == null) putNull("taboo_dog_id") else put("taboo_dog_id", t.tabooDogId)
            put("taboo_note", t.tabooNote)
            if (t.voiceMemo == null) putNull("voice_memo_url") else put("voice_memo_url", t.voiceMemo)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ---------- 回報 ----------
    private fun newCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        while (true) {
            val code = (1..8).map { alphabet[r.nextInt(alphabet.length)] }.joinToString("")
            if (reportByCode(code) == null) return code
        }
    }

    /** 沒有任何參數可以傳入回報者身分。只有「攻擊」層級標記同步主管機關（AC-1.2）。 */
    fun createReport(pointId: Long, dogId: Long?, level: Int, description: String, photo: String?): String {
        val code = newCode()
        writableDatabase.insertOrThrow("reports", null, ContentValues().apply {
            if (dogId != null) put("dog_id", dogId)
            put("point_id", pointId); put("level", level); put("description", description)
            if (photo != null) put("photo", photo)
            put("created_at", System.currentTimeMillis()); put("access_code", code)
            put("authority_synced", if (level == Level.ATTACK) 1 else 0)
        })
        return code
    }

    fun reportByCode(code: String) = query("SELECT * FROM reports WHERE access_code=?", code.trim().uppercase()) { it.toReport() }.firstOrNull()

    private fun accessiblePointsSql() =
        "(SELECT point_id FROM feeding_points WHERE primary_caretaker_id=? UNION SELECT point_id FROM substitute_requests WHERE accepted_by=? AND status='ACCEPTED')"

    fun reportsFor(caretaker: Long) = query(
        "SELECT * FROM reports WHERE point_id IN ${accessiblePointsSql()} ORDER BY response_text IS NOT NULL, created_at DESC", caretaker, caretaker
    ) { it.toReport() }

    fun pendingCount(caretaker: Long) = query(
        "SELECT COUNT(*) n FROM reports WHERE response_text IS NULL AND point_id IN ${accessiblePointsSql()}", caretaker, caretaker
    ) { it.i("n") }.first()

    fun respond(id: Long, text: String) {
        writableDatabase.update("reports", ContentValues().apply {
            put("response_text", text); put("responded_at", System.currentTimeMillis())
        }, "report_id=?", arrayOf(id.toString()))
    }

    /** 逾 72 小時未回應的回報自動升級通知里長（AC-1.3）。 */
    fun runEscalation() {
        val cutoff = System.currentTimeMillis() - H72
        writableDatabase.execSQL(
            "UPDATE reports SET escalated_at=? WHERE response_text IS NULL AND escalated_at IS NULL AND level>0 AND created_at<?",
            arrayOf<Any>(System.currentTimeMillis(), cutoff)
        )
    }

    fun escalatedReports() = query("SELECT * FROM reports WHERE escalated_at IS NOT NULL AND response_text IS NULL ORDER BY created_at") { it.toReport() }

    fun responseStats(dogId: Long): Pair<Int, Int> = query(
        "SELECT COUNT(*) total, SUM(CASE WHEN response_text IS NOT NULL THEN 1 ELSE 0 END) done FROM reports WHERE dog_id=?", dogId
    ) { it.i("done") to it.i("total") }.first()

    // ---------- 代班 ----------
    fun activeSub(pointId: Long) = query(
        "SELECT * FROM substitute_requests WHERE point_id=? AND status IN ('PENDING','ACCEPTED') ORDER BY request_id DESC LIMIT 1", pointId
    ) { it.toSub() }.firstOrNull()

    fun sendSub(pointId: Long, from: Long) {
        if (activeSub(pointId) != null) return
        writableDatabase.insertOrThrow("substitute_requests", null, ContentValues().apply {
            put("point_id", pointId); put("from_caretaker_id", from); put("status", "PENDING"); put("created_at", System.currentTimeMillis())
        })
    }

    fun incomingSubs(caretaker: Long) = query(
        "SELECT r.* FROM substitute_requests r JOIN point_backups b ON r.point_id=b.point_id WHERE r.status='PENDING' AND b.caretaker_id=?", caretaker
    ) { it.toSub() }

    fun acceptedSubs(caretaker: Long) = query("SELECT * FROM substitute_requests WHERE status='ACCEPTED' AND accepted_by=?", caretaker) { it.toSub() }

    fun acceptSub(id: Long, by: Long) {
        writableDatabase.update("substitute_requests", ContentValues().apply {
            put("status", "ACCEPTED"); put("accepted_by", by)
        }, "request_id=? AND status='PENDING'", arrayOf(id.toString()))
    }

    fun endSub(id: Long) {
        writableDatabase.update("substitute_requests", ContentValues().apply { put("status", "ENDED") }, "request_id=?", arrayOf(id.toString()))
    }
}
