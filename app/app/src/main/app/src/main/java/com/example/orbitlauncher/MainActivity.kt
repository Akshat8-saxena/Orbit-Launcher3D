package com.example.orbitlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs

data class AppItem(val label: String, val packageName: String, val icon: Drawable)

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var viewPager: ViewPager2
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(Color.parseColor("#050811"))

        val installedApps = loadInstalledApps()
        val appPages = installedApps.chunked(12).ifEmpty { listOf(emptyList()) }

        viewPager = ViewPager2(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPageTransformer(Futuristic3DTransformer())
            offscreenPageLimit = 2
            adapter = OrbitPagerAdapter(appPages)
        }

        setContentView(viewPager)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    private fun loadInstalledApps(): List<AppItem> {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                AppItem(
                    label = it.loadLabel(pm).toString(),
                    packageName = it.activityInfo.packageName,
                    icon = it.loadIcon(pm)
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val tiltX = (event.values[0] * 1.1f).coerceIn(-10f, 10f)
            val tiltY = ((event.values[1] - 5f) * 1.1f).coerceIn(-10f, 10f)
            viewPager.rotationY = -tiltX
            viewPager.rotationX = tiltY
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    inner class Futuristic3DTransformer : ViewPager2.PageTransformer {
        override fun transformPage(page: View, position: Float) {
            val density = page.resources.displayMetrics.density
            page.cameraDistance = 15000f * density

            when {
                position < -1f || position > 1f -> page.alpha = 0f
                position <= 0f -> {
                    page.pivotX = page.width.toFloat()
                    page.pivotY = page.height * 0.5f
                    page.rotationY = 52f * position
                    val scale = 1f - (0.16f * abs(position))
                    page.scaleX = scale
                    page.scaleY = scale
                    page.alpha = 1f - (0.35f * abs(position))
                }
                else -> {
                    page.pivotX = 0f
                    page.pivotY = page.height * 0.5f
                    page.rotationY = 52f * position
                    val scale = 1f - (0.16f * abs(position))
                    page.scaleX = scale
                    page.scaleY = scale
                    page.alpha = 1f - (0.35f * abs(position))
                }
            }
        }
    }

    inner class OrbitPagerAdapter(private val pages: List<List<AppItem>>) :
        RecyclerView.Adapter<OrbitPagerAdapter.PageHolder>() {

        inner class PageHolder(val root: LinearLayout) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageHolder {
            val root = LinearLayout(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                orientation = LinearLayout.VERTICAL
                setPadding(40, 72, 40, 48)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 64f
                    setColor(Color.parseColor("#0E1526"))
                    setStroke(3, Color.parseColor("#00F0FF"))
                }
            }
            return PageHolder(root)
        }

        override fun onBindViewHolder(holder: PageHolder, position: Int) {
            val ctx = holder.root.context
            holder.root.removeAllViews()

            val header = TextView(ctx).apply {
                text = "ORBIT 3D // SECTOR 0${position + 1}"
                textSize = 12f
                setTextColor(Color.parseColor("#00F0FF"))
                letterSpacing = 0.2f
            }
            val clock = TextClock(ctx).apply {
                format12Hour = "hh:mm"
                format24Hour = "HH:mm"
                textSize = 44f
                setTextColor(Color.WHITE)
                setPadding(0, 8, 0, 32)
            }
            holder.root.addView(header)
            holder.root.addView(clock)

            val grid = GridLayout(ctx).apply {
                columnCount = 3
                rowCount = 4
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }

            for (app in pages[position]) {
                val cell = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(16, 20, 16, 20)
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = 0
                        height = GridLayout.LayoutParams.WRAP_CONTENT
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    }
                    setOnClickListener {
                        packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                            startActivity(it)
                        }
                    }
                }

                val iconView = ImageView(ctx).apply {
                    setImageDrawable(app.icon)
                    layoutParams = LinearLayout.LayoutParams(128, 128)
                }
                val nameView = TextView(ctx).apply {
                    text = app.label
                    textSize = 12f
                    maxLines = 1
                    setTextColor(Color.parseColor("#D0E2FF"))
                    gravity = Gravity.CENTER
                    setPadding(0, 10, 0, 0)
                }

                cell.addView(iconView)
                cell.addView(nameView)
                grid.addView(cell)
            }
            holder.root.addView(grid)
        }

        override fun getItemCount(): Int = pages.size
    }
}
