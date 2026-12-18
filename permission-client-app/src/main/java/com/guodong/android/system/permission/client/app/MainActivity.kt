package com.guodong.android.system.permission.client.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.guodong.android.system.permission.client.app.databinding.ActivityMainBinding
import com.guodong.android.system.permission.client.app.fragments.ApplicationsFragment
import com.guodong.android.system.permission.client.app.fragments.AdbFragment
import com.guodong.android.system.permission.client.app.fragments.DeviceFragment
import com.guodong.android.system.permission.client.app.fragments.EthernetFragment
import com.guodong.android.system.permission.client.app.fragments.HomeFragment
import com.guodong.android.system.permission.client.app.fragments.LauncherSettingsFragment
import com.guodong.android.system.permission.client.app.fragments.NtpFragment
import com.guodong.android.system.permission.client.app.fragments.ProcessObserverFragment
import com.guodong.android.system.permission.client.app.fragments.ScreenBrightnessFragment
import com.guodong.android.system.permission.client.app.fragments.ScreenRotationFragment
import com.guodong.android.system.permission.client.app.fragments.ScreenshotFragment
import com.guodong.android.system.permission.client.app.fragments.SystemBarFragment
import com.guodong.android.system.permission.client.app.fragments.SystemTimeFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        supportFragmentManager.addOnBackStackChangedListener {
            refreshToolbar()
        }

        if (savedInstanceState == null) {
            showRootFragment(HomeFragment())
        } else {
            refreshToolbar()
        }
    }

    fun openFeature(fragment: BaseTestFragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(fragment.pageTitle)
            .commit()
    }

    private fun showRootFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commitNow()
        refreshToolbar()
    }

    fun refreshToolbar() {
        val fragment = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        val title = (fragment as? BaseTestFragment)?.pageTitle
            ?: getString(R.string.app_name)
        binding.toolbar.title = title
        if (supportFragmentManager.backStackEntryCount > 0) {
            binding.toolbar.setNavigationIcon(R.drawable.ic_back)
        } else {
            binding.toolbar.navigationIcon = null
        }
    }
}
