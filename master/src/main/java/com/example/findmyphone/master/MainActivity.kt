package com.example.findmyphone.master

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var devicesContainer: LinearLayout
    private lateinit var simSpinner: Spinner
    private lateinit var confirmSwitch: MaterialSwitch
    private lateinit var callStatusBadge: TextView
    private lateinit var netStatusBadge: TextView

    private val prefs by lazy { getSharedPreferences("master_prefs", MODE_PRIVATE) }
    private var devices: MutableList<ClientDevice> = mutableListOf()
    private var selectedId: String? = null
    private var handles: List<PhoneAccountHandle> = emptyList()
    private var monitor: CellMonitor? = null
    private var callState = TelephonyManager.CALL_STATE_IDLE
    private var inService = true

    private val isDark: Boolean
        get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private val bgColor get() = if (isDark) Color.parseColor("#0B1120") else Color.parseColor("#F1F5F9")
    private val cardColor get() = if (isDark) Color.parseColor("#162033") else Color.WHITE
    private val textPrimary get() = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
    private val textSecondary get() = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
    private val strokeSubtle get() = if (isDark) Color.parseColor("#26354D") else Color.parseColor("#E2E8F0")

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onPermissionsChanged() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        devices = ClientDeviceStore.load(this)
        selectedId = ClientDeviceStore.getSelectedId(this) ?: devices.firstOrNull()?.id

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        scroll.addView(root)
        setContentView(scroll)

        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }

        // 1. Hero Header Card
        root.addView(buildHeaderCard(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })

        // 2. Section Header: Devices + Add button
        val sectionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(10))
        }
        sectionRow.addView(TextView(this).apply {
            text = "الأجهزة المسجلة"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }, LinearLayout.LayoutParams(0, -2, 1f))

        sectionRow.addView(MaterialButton(this).apply {
            text = "إضافة جهاز"
            textSize = 13f
            setIconResource(R.drawable.ic_add)
            iconSize = dp(18)
            cornerRadius = dp(20)
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
            iconTint = ColorStateList.valueOf(Color.WHITE)
            setOnClickListener { showDeviceDialog(null) }
        }, LinearLayout.LayoutParams(-2, dp(40)))
        root.addView(sectionRow)

        // 3. Devices List Container
        devicesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(devicesContainer, LinearLayout.LayoutParams(-1, -2))

        // 4. SIM & Call Settings Card
        root.addView(buildSettingsCard(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        // 5. Stop Call Button
        root.addView(MaterialButton(this).apply {
            text = "إيقاف المكالمة (STOP)"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setIconResource(R.drawable.ic_stop_circle)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconTint = ColorStateList.valueOf(Color.WHITE)
            cornerRadius = dp(16)
            setBackgroundColor(Color.parseColor("#DC2626"))
            setTextColor(Color.WHITE)
            setOnClickListener { stopCall() }
        }, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(16) })

        // Footer note
        root.addView(TextView(this).apply {
            text = "يعمل عبر شبكة الاتصال الخلوية بدون إنترنت. يتم الرنين تلقائياً على الجهاز المحدد."
            textSize = 12f
            setTextColor(textSecondary)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(14), dp(8), 0)
        })

        renderDevices()
        renderStatus()
    }

    private fun buildHeaderCard(): View {
        val card = MaterialCardView(this).apply {
            radius = dp(22).toFloat()
            cardElevation = dp(4).toFloat()
            strokeWidth = 0
            setCardBackgroundColor(Color.TRANSPARENT)
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#1E3A8A"), Color.parseColor("#2563EB"))
            ).apply { cornerRadius = dp(22).toFloat() }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(45, 255, 255, 255))
            }
        }
        iconWrap.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ring_bell)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
        }, LinearLayout.LayoutParams(dp(26), dp(26)))
        topRow.addView(iconWrap, LinearLayout.LayoutParams(dp(48), dp(48)))

        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), 0)
        }
        titles.addView(TextView(this).apply {
            text = "رنين هاتفي"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        titles.addView(TextView(this).apply {
            text = "وحدة التحكم • Master"
            textSize = 13f
            setTextColor(Color.parseColor("#DBEAFE"))
        })
        topRow.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        inner.addView(topRow)

        val badgesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        }
        netStatusBadge = makeStatusPill("الشبكة: جاري الفحص")
        callStatusBadge = makeStatusPill("الحالة: جاهز")
        badgesRow.addView(netStatusBadge, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        badgesRow.addView(callStatusBadge, LinearLayout.LayoutParams(-2, -2))
        inner.addView(badgesRow)

        card.addView(inner)
        return card
    }

    private fun makeStatusPill(initial: String) = TextView(this).apply {
        text = initial
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.WHITE)
        setPadding(dp(12), dp(6), dp(12), dp(6))
        background = GradientDrawable().apply {
            cornerRadius = dp(50).toFloat()
            setColor(Color.argb(45, 255, 255, 255))
        }
    }

    private fun buildSettingsCard(): View {
        val card = MaterialCardView(this).apply {
            radius = dp(18).toFloat()
            cardElevation = dp(1).toFloat()
            setCardBackgroundColor(cardColor)
            strokeColor = strokeSubtle
            strokeWidth = dp(1)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val simHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        simHeader.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_sim_card)
            imageTintList = ColorStateList.valueOf(Color.parseColor("#2563EB"))
        }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) })
        simHeader.addView(TextView(this).apply {
            text = "شريحة الاتصال (SIM)"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        })
        box.addView(simHeader)

        simSpinner = Spinner(this).apply {
            setPadding(0, dp(8), 0, dp(8))
        }
        box.addView(simSpinner, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        confirmSwitch = MaterialSwitch(this).apply {
            text = "تأكيد في شاشة الاتصال أولاً (ACTION_DIAL)"
            textSize = 13.5f
            setTextColor(textPrimary)
            isChecked = prefs.getBoolean("confirm", false)
            setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("confirm", c).apply() }
        }
        box.addView(confirmSwitch, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        card.addView(box)
        return card
    }

    private fun renderDevices() {
        devicesContainer.removeAllViews()
        if (devices.isEmpty()) {
            val emptyCard = MaterialCardView(this).apply {
                radius = dp(18).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(cardColor)
                strokeColor = strokeSubtle
                strokeWidth = dp(1)
            }
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(28), dp(24), dp(28))
            }
            box.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_device_phone)
                imageTintList = ColorStateList.valueOf(Color.parseColor("#94A3B8"))
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
            box.addView(TextView(this).apply {
                text = "لا توجد أجهزة مسجلة بعد"
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textPrimary)
                setPadding(0, dp(10), 0, dp(4))
            })
            box.addView(TextView(this).apply {
                text = "أضف موبايلك أو موبايل العائلة باسم وأيقونة مميزة للرنين عليه بضغطة واحدة."
                textSize = 13f
                setTextColor(textSecondary)
                gravity = Gravity.CENTER
            })
            emptyCard.addView(box)
            devicesContainer.addView(emptyCard)
            return
        }

        devices.forEach { dev ->
            val iconMeta = ClientDeviceStore.iconFor(dev.iconKey)
            val isSelected = dev.id == selectedId

            val card = MaterialCardView(this).apply {
                radius = dp(18).toFloat()
                cardElevation = if (isSelected) dp(3).toFloat() else dp(1).toFloat()
                setCardBackgroundColor(cardColor)
                strokeColor = if (isSelected) iconMeta.colorInt else strokeSubtle
                strokeWidth = if (isSelected) dp(2) else dp(1)
                setOnClickListener {
                    selectedId = dev.id
                    ClientDeviceStore.setSelectedId(this@MainActivity, dev.id)
                    renderDevices()
                }
            }

            val outer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(12))
            }

            // Top row: Icon badge + Name/Number + Edit/Delete
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val iconCircle = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.argb(32, Color.red(iconMeta.colorInt), Color.green(iconMeta.colorInt), Color.blue(iconMeta.colorInt)))
                }
            }
            iconCircle.addView(ImageView(this).apply {
                setImageResource(iconMeta.drawableRes)
                imageTintList = ColorStateList.valueOf(iconMeta.colorInt)
            }, LinearLayout.LayoutParams(dp(26), dp(26)))
            top.addView(iconCircle, LinearLayout.LayoutParams(dp(50), dp(50)))

            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
            }
            info.addView(TextView(this).apply {
                text = dev.name
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textPrimary)
            })
            info.addView(TextView(this).apply {
                text = "${iconMeta.label} • ${dev.number}"
                textSize = 13f
                setTextColor(textSecondary)
                setPadding(0, dp(2), 0, 0)
            })
            top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))

            // Edit button
            top.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_edit)
                imageTintList = ColorStateList.valueOf(textSecondary)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener { showDeviceDialog(dev) }
            }, LinearLayout.LayoutParams(dp(36), dp(36)))

            // Delete button
            top.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_delete)
                imageTintList = ColorStateList.valueOf(Color.parseColor("#EF4444"))
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener { confirmDelete(dev) }
            }, LinearLayout.LayoutParams(dp(36), dp(36)))

            outer.addView(top)

            // Bottom Ring Button
            val ringBtn = MaterialButton(this).apply {
                text = "رنين الآن"
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setIconResource(R.drawable.ic_ring_bell)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                iconSize = dp(20)
                iconTint = ColorStateList.valueOf(Color.WHITE)
                cornerRadius = dp(12)
                setBackgroundColor(iconMeta.colorInt)
                setTextColor(Color.WHITE)
                setOnClickListener {
                    selectedId = dev.id
                    ClientDeviceStore.setSelectedId(this@MainActivity, dev.id)
                    renderDevices()
                    ringNumber(dev.number)
                }
            }
            outer.addView(ringBtn, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(12) })

            card.addView(outer)
            devicesContainer.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }

    private fun showDeviceDialog(existing: ClientDevice?) {
        var chosenIcon = existing?.iconKey ?: "phone"

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }

        val nameLayout = TextInputLayout(this).apply {
            hint = "اسم الجهاز (مثلاً: موبايل الشغل)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val nameEdit = TextInputEditText(nameLayout.context).apply {
            setText(existing?.name ?: "")
        }
        nameLayout.addView(nameEdit)
        container.addView(nameLayout, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val numLayout = TextInputLayout(this).apply {
            hint = "رقم الهاتف (مع كود الدولة مثل +2010...)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val numEdit = TextInputEditText(numLayout.context).apply {
            inputType = InputType.TYPE_CLASS_PHONE
            setText(existing?.number ?: "")
        }
        numLayout.addView(numEdit)
        container.addView(numLayout, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        container.addView(TextView(this).apply {
            text = "اختر أيقونة مميزة للجهاز:"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
            setPadding(0, 0, 0, dp(8))
        })

        // 2 rows x 4 icons
        val gridWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tileViews = mutableListOf<Pair<String, LinearLayout>>()

        fun refreshTiles() {
            tileViews.forEach { (key, tile) ->
                val meta = ClientDeviceStore.iconFor(key)
                val active = key == chosenIcon
                tile.background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (active) Color.argb(35, Color.red(meta.colorInt), Color.green(meta.colorInt), Color.blue(meta.colorInt)) else Color.TRANSPARENT)
                    setStroke(if (active) dp(2) else dp(1), if (active) meta.colorInt else strokeSubtle)
                }
            }
        }

        val icons = ClientDeviceStore.icons
        for (rowIdx in 0..1) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (colIdx in 0..3) {
                val meta = icons[rowIdx * 4 + colIdx]
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    setOnClickListener {
                        chosenIcon = meta.key
                        refreshTiles()
                    }
                }
                tile.addView(ImageView(this).apply {
                    setImageResource(meta.drawableRes)
                    imageTintList = ColorStateList.valueOf(meta.colorInt)
                }, LinearLayout.LayoutParams(dp(24), dp(24)))
                tile.addView(TextView(this).apply {
                    text = meta.label
                    textSize = 11f
                    setTextColor(textPrimary)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(4), 0, 0)
                })
                tileViews += meta.key to tile
                row.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            gridWrap.addView(row)
        }
        refreshTiles()
        container.addView(gridWrap)

        MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "إضافة جهاز جديد" else "تعديل بيانات الجهاز")
            .setView(container)
            .setPositiveButton("حفظ") { _, _ ->
                val name = nameEdit.text.toString().trim().ifEmpty { "جهاز" }
                val num = numEdit.text.toString().trim()
                if (num.filter { it.isDigit() }.length < 5) {
                    Toast.makeText(this, "أدخل رقم هاتف صحيح", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (existing == null) {
                    val created = ClientDevice(UUID.randomUUID().toString(), name, num, chosenIcon)
                    devices.add(created)
                    selectedId = created.id
                    ClientDeviceStore.setSelectedId(this, created.id)
                } else {
                    val idx = devices.indexOfFirst { it.id == existing.id }
                    if (idx >= 0) devices[idx] = existing.copy(name = name, number = num, iconKey = chosenIcon)
                }
                ClientDeviceStore.save(this, devices)
                renderDevices()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun confirmDelete(dev: ClientDevice) {
        MaterialAlertDialogBuilder(this)
            .setTitle("حذف الجهاز")
            .setMessage("هل تريد حذف \"${dev.name}\" من القائمة؟")
            .setPositiveButton("حذف") { _, _ ->
                devices.removeAll { it.id == dev.id }
                if (selectedId == dev.id) {
                    selectedId = devices.firstOrNull()?.id
                    ClientDeviceStore.setSelectedId(this, selectedId)
                }
                ClientDeviceStore.save(this, devices)
                renderDevices()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    override fun onStart() {
        super.onStart()
        if (!granted(Manifest.permission.READ_PHONE_STATE)) {
            permLauncher.launch(arrayOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.ANSWER_PHONE_CALLS
            ))
        } else onPermissionsChanged()
    }

    override fun onStop() {
        monitor?.stop(); monitor = null
        super.onStop()
    }

    private fun onPermissionsChanged() {
        loadSims()
        if (monitor == null && granted(Manifest.permission.READ_PHONE_STATE)) {
            monitor = CellMonitor(this) { cs, svc -> callState = cs; inService = svc; renderStatus() }
                .also { runCatching { it.start() } }
        }
    }

    private fun loadSims() {
        val names = mutableListOf("الشريحة الافتراضية للهاتف")
        handles = emptyList()
        if (granted(Manifest.permission.READ_PHONE_STATE)) {
            try {
                val tm = getSystemService(TelecomManager::class.java)
                handles = tm.callCapablePhoneAccounts
                handles.forEachIndexed { i, h ->
                    val label = tm.getPhoneAccount(h)?.label?.toString() ?: "SIM ${i + 1}"
                    names += "SIM ${i + 1}: $label"
                }
            } catch (_: SecurityException) { }
        }
        simSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        simSpinner.setSelection(prefs.getInt("sim", 0).coerceIn(0, names.size - 1))
    }

    private fun renderStatus() {
        callStatusBadge.text = when (callState) {
            TelephonyManager.CALL_STATE_RINGING -> "المكالمة: رنين وارد"
            TelephonyManager.CALL_STATE_OFFHOOK -> "المكالمة: قيد التشغيل"
            else -> "الحالة: جاهز"
        }
        netStatusBadge.text = if (inService) "الشبكة: في الخدمة" else "الشبكة: لا توجد خدمة"
        (netStatusBadge.background as? GradientDrawable)?.setColor(
            if (inService) Color.argb(80, 16, 185, 129) else Color.argb(140, 220, 38, 38)
        )
    }

    private fun ringNumber(number: String) {
        prefs.edit().putInt("sim", simSpinner.selectedItemPosition).apply()
        val uri = Uri.fromParts("tel", number, null)

        if (confirmSwitch.isChecked) {
            startActivity(Intent(Intent.ACTION_DIAL, uri))
            return
        }
        if (!granted(Manifest.permission.CALL_PHONE)) {
            permLauncher.launch(arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ANSWER_PHONE_CALLS
            ))
            Toast.makeText(this, "اسمح بصلاحية الاتصال ثم اضغط رنين مرة أخرى", Toast.LENGTH_LONG).show()
            return
        }
        val extras = Bundle()
        val idx = simSpinner.selectedItemPosition - 1
        if (idx in handles.indices) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handles[idx])
        try {
            getSystemService(TelecomManager::class.java).placeCall(uri, extras)
        } catch (_: SecurityException) {
            startActivity(Intent(Intent.ACTION_DIAL, uri))
        }
    }

    @Suppress("DEPRECATION")
    private fun stopCall() {
        val ended = try {
            granted(Manifest.permission.ANSWER_PHONE_CALLS) &&
                getSystemService(TelecomManager::class.java).endCall()
        } catch (_: SecurityException) { false }
        if (!ended) {
            Toast.makeText(this, "تعذّر إنهاء المكالمة تلقائياً، أنهِها من شاشة الاتصال.", Toast.LENGTH_LONG).show()
        }
    }
}
