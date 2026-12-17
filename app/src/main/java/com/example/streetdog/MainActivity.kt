package com.example.streetdog

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.example.streetdog.databinding.ActivityMainBinding
import com.example.streetdog.ui.IdentifyFragment
import com.example.streetdog.ui.MapFragment
import com.example.streetdog.ui.QueryFragment
import com.example.streetdog.ui.ReportFragment
import com.example.streetdog.ui.VolunteerFragment

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val s = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(s.left, s.top, s.right, s.bottom)
            WindowInsetsCompat.CONSUMED
        }

        b.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        supportFragmentManager.addOnBackStackChangedListener { syncBack() }
        b.bottomNav.setOnItemSelectedListener { showTab(it.itemId); true }
        AppDb.get(this).runEscalation()
        if (savedInstanceState == null) showTab(R.id.tab_map)
        syncBack()
    }

    private fun syncBack() {
        if (supportFragmentManager.backStackEntryCount > 0) b.toolbar.setNavigationIcon(R.drawable.ic_back)
        else b.toolbar.navigationIcon = null
    }

    private fun showTab(id: Int) {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        val f: Fragment = when (id) {
            R.id.tab_identify -> IdentifyFragment()
            R.id.tab_report -> ReportFragment()
            R.id.tab_query -> QueryFragment()
            R.id.tab_volunteer -> VolunteerFragment()
            else -> MapFragment()
        }
        supportFragmentManager.beginTransaction().replace(R.id.container, f).commit()
    }

    fun push(f: Fragment) {
        supportFragmentManager.beginTransaction().replace(R.id.container, f).addToBackStack(null).commit()
    }

    fun back() = supportFragmentManager.popBackStack()

    fun setScreenTitle(t: String) { b.toolbar.title = t }
}
