package com.example.streetdog.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.LayoutRes
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.streetdog.AppDb
import com.example.streetdog.Dog
import com.example.streetdog.ImageStore
import com.example.streetdog.MainActivity
import com.example.streetdog.R
import com.example.streetdog.databinding.ItemDogCompareBinding
import com.example.streetdog.databinding.ItemRowBinding
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

abstract class BaseFragment(@LayoutRes layout: Int, private val screenTitle: String) : Fragment(layout) {
    protected val db: AppDb get() = AppDb.get(requireContext())
    protected val main: MainActivity get() = requireActivity() as MainActivity

    override fun onResume() {
        super.onResume()
        main.setScreenTitle(screenTitle)
    }
}

object Session {
    private const val PREFS = "session"
    private const val KEY = "caretaker_id"

    fun current(c: Context): Long? = c.getSharedPreferences(PREFS, 0).getLong(KEY, -1).takeIf { it > 0 }
    fun login(c: Context, id: Long) = c.getSharedPreferences(PREFS, 0).edit().putLong(KEY, id).apply()
    fun logout(c: Context) = c.getSharedPreferences(PREFS, 0).edit().remove(KEY).apply()
}

fun <F : Fragment> F.withArgs(vararg pairs: Pair<String, Any?>): F = apply { arguments = bundleOf(*pairs) }
fun Bundle?.longOrNull(key: String): Long? = this?.takeIf { it.containsKey(key) }?.getLong(key)

fun ChipGroup.options(
    items: List<String>,
    selected: Collection<String> = emptyList(),
    single: Boolean = true,
    onChange: (List<String>) -> Unit = {}
) {
    removeAllViews()
    isSingleSelection = single
    items.forEach { label ->
        val chip = LayoutInflater.from(context).inflate(R.layout.view_chip, this, false) as Chip
        chip.id = View.generateViewId()
        chip.text = label
        chip.isChecked = label in selected
        chip.setOnCheckedChangeListener { _, _ -> onChange(selectedTexts) }
        addView(chip)
    }
}

val ChipGroup.selectedTexts: List<String>
    get() = children.filterIsInstance<Chip>().filter { it.isChecked }.map { it.text.toString() }.toList()

fun ImageView.showPhoto(uri: String, px: Int = 480) = setImageBitmap(ImageStore.load(uri, px))

fun ViewGroup.addRow(
    title: String,
    subtitle: String = "",
    badge: String? = null,
    badgeColor: Int = R.color.brand,
    photo: String? = null,
    onClick: (() -> Unit)? = null
): ItemRowBinding {
    val r = ItemRowBinding.inflate(LayoutInflater.from(context), this, false)
    r.title.text = title
    r.subtitle.text = subtitle
    r.subtitle.isVisible = subtitle.isNotEmpty()
    r.badge.isVisible = badge != null
    r.badge.text = badge
    r.badge.background.mutate().setTint(ContextCompat.getColor(context, badgeColor))
    r.photo.isVisible = photo != null
    photo?.let { r.photo.showPhoto(it, 200) }
    onClick?.let { r.root.setOnClickListener { _ -> it() } }
    addView(r.root)
    return r
}

fun ViewGroup.addDogCompare(dog: Dog, pointName: String, photos: List<String>, onClick: () -> Unit) {
    val r = ItemDogCompareBinding.inflate(LayoutInflater.from(context), this, false)
    listOf(r.photo1, r.photo2, r.photo3).forEachIndexed { i, v -> photos.getOrNull(i)?.let { v.showPhoto(it, 320) } }
    r.title.text = "${dog.name}　${dog.code}"
    r.subtitle.text = "${dog.coat}色・$pointName"
    r.root.setOnClickListener { onClick() }
    addView(r.root)
}
