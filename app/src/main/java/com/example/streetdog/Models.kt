package com.example.streetdog

data class Caretaker(val id: Long, val displayCode: String)

data class FeedingPoint(
    val id: Long,
    val letter: String,
    val publicName: String,   // 對外只顯示模糊區域
    val privateName: String,  // 僅照顧者可見的實際地點
    val village: String,
    val geohash: String,      // 刻意不存精確座標，避免餵食點遭鎖定
    val mapX: Float,
    val mapY: Float,
    val primaryId: Long
)

data class Dog(
    val id: Long,
    val code: String,
    val name: String,
    val coat: String,
    val neuterStatus: Int,
    val vaccineDate: Long?,
    val tags: List<String>,
    val pointId: Long,
    val status: String,
    val updatedAt: Long
)

/** 注意：刻意沒有 reporterId。匿名性由資料結構保證，而不是由權限保證（AC-1.1）。 */
data class Report(
    val id: Long,
    val dogId: Long?,
    val pointId: Long,
    val level: Int,
    val description: String,
    val photo: String?,
    val createdAt: Long,
    val responseText: String?,
    val respondedAt: Long?,
    val accessCode: String,
    val authoritySynced: Boolean,
    val escalatedAt: Long?
)

data class CareTask(
    val dogId: Long,
    val medication: String = "",
    val medPlace: String = "",
    val feedingNote: String = "",
    val tabooDogId: Long? = null,
    val tabooNote: String = "",
    val voiceMemo: String? = null
)

data class SubstituteRequest(
    val id: Long,
    val pointId: Long,
    val fromCaretaker: Long,
    val status: String,
    val acceptedBy: Long?,
    val createdAt: Long
)

object Level {
    const val ASK = 0
    const val OBSERVE = 1
    const val CHASE = 2
    const val ATTACK = 3

    fun label(level: Int) = when (level) {
        ASK -> "站內詢問"
        OBSERVE -> "行為觀察"
        CHASE -> "追逐"
        else -> "攻擊"
    }

    fun color(level: Int) = when (level) {
        ASK, OBSERVE -> R.color.level_ok
        CHASE -> R.color.level_warn
        else -> R.color.level_danger
    }
}

object Neuter {
    const val UNKNOWN = 0
    const val YES = 1
    const val NO = 2

    fun label(v: Int) = when (v) {
        YES -> "已結紮"
        NO -> "未結紮"
        else -> "尚未確認"
    }

    val options = listOf("已結紮", "未結紮", "不知道")
    fun fromOption(s: String?) = when (s) {
        "已結紮" -> YES
        "未結紮" -> NO
        else -> UNKNOWN
    }
}

object Options {
    val coats = listOf("黑", "黃", "白", "棕", "花")
    val names = listOf("阿黑", "阿黃", "小白", "小花", "小虎", "皮皮", "旺財", "來福")
    val tags = listOf("對孩童友善", "親人", "怕機車", "怕男生", "會追腳踏車", "愛吠", "膽小", "不要摸頭")
    val medications = listOf("心絲蟲藥", "皮膚藥", "驅蟲藥")
    val medPlaces = listOf("攤子抽屜", "飼料袋內", "家裡冰箱", "照顧者帶著")
    val feedingNotes = listOf("每天餵一次", "藥包在肉裡", "放好就走", "要等牠吃完", "分開餵")
    val tabooNotes = listOf("不要靠近，放下就走", "怕男生，請慢慢來", "不要摸頭", "怕機車聲，請牽車過去")
    val replies = listOf("知道了，我們處理", "已加裝圍網", "已安排行為評估", "上下學時間我會先綁好牠", "我會去看牠的狀況")
    val askReplies = listOf("牠不太會咬人，可以放心", "牠會怕，請不要靠近", "牠已結紮打針", "知道了，我們處理")
    val questions = listOf("這隻狗會不會咬人？", "這隻狗有打疫苗嗎？", "這隻狗最近好像受傷了", "上下學時間可以先把牠帶開嗎？")
}
