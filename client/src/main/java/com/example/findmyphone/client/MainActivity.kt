package com.example.findmyphone.client

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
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
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class MainActivity : AppCompatActivity() {

    private lateinit var numberInput: TextInputEditText
    private lateinit var readinessBadge: TextView
    private lateinit var permRowsContainer: LinearLayout
    private lateinit var policySpinner: Spinner
    private lateinit var stopSwitch: MaterialSwitch
    private lateinit var rejectSwitch: MaterialSwitch
    private lateinit var alwaysSwitch: MaterialSwitch

    private val policies = UnknownPolicy.values()
    private val policyLabels = listOf(
        "صارم: الرنين فقط عند تطابق رقم الماستر",
        "الرنين أيضاً عند إخفاء رقم المتصل",
        "الرنين عند أي مكالمة واردة (للاختبار فقط)"
    )

    private val isDark: Boolean
        get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private val bgColor get() = if (isDark) Color.parseColor("#0B1120") else Color.parseColor("#F1F5F9")
    private val cardColor get() = if (isDark) Color.parseColor("#162033") else Color.WHITE
    private val textPrimary get() = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
    private val textSecondary get() = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
    private val strokeSubtle get() = if (isDark) Color.parseColor("#26354D") else Color.parseColor("#E2E8F0")

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

        // 1. Hero Header
        root.addView(buildHeaderCard(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        // 2. Authorized Master Phone & Behavior Card
        root.addView(buildSettingsCard(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        // 3. Action Buttons Row (Save, Test, Stop)
        root.addView(buildActionsCard(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        // 4. Permissions Checklist Card
        root.addView(buildPermissionsCard(), LinearLayout.LayoutParams(-1, -2))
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
                intArrayOf(Color.parseColor("#065F46"), Color.parseColor("#059669"))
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
            setImageResource(R.drawable.ic_shield_check)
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
            text = "جهاز الاستقبال • Client"
            textSize = 13f
            setTextColor(Color.parseColor("#D1FAE5"))
        })
        topRow.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        inner.addView(topRow)

        readinessBadge = TextView(this).apply {
            text = "جاري فحص الصلاحيات..."
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(50).toFloat()
                setColor(Color.argb(55, 255, 255, 255))
            }
        }
        inner.addView(readinessBadge, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14) })

        card.addView(inner)
        return card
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

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_settings)
            imageTintList = ColorStateList.valueOf(Color.parseColor("#059669"))
        }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) })
        header.addView(TextView(this).apply {
            text = "رقم الهاتف المصرّح له وإعدادات الرنين"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        })
        box.addView(header)

        val numLayout = TextInputLayout(this).apply {
            hint = "رقم هاتف الماستر (مع كود الدولة مثل +2010...)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        numberInput = TextInputEditText(numLayout.context).apply {
            inputType = InputType.TYPE_CLASS_PHONE
            setText(ClientPrefs.authorized(this@MainActivity))
        }
        numLayout.addView(numberInput)
        box.addView(numLayout, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        box.addView(TextView(this).apply {
            text = "سياسة التعامل مع الأرقام غير المطابقة:"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textSecondary)
            setPadding(0, 0, 0, dp(4))
        })

        policySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, policyLabels)
            setSelection(policies.indexOf(ClientPrefs.policy(this@MainActivity)))
        }
        box.addView(policySpinner, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        stopSwitch = MaterialSwitch(this).apply {
            text = "إيقاف الإنذار عند انتهاء المكالمة أو الرد"
            textSize = 13.5f
            setTextColor(textPrimary)
            isChecked = ClientPrefs.stopOnCallEnd(this@MainActivity)
        }.also { box.addView(it) }

        rejectSwitch = MaterialSwitch(this).apply {
            text = "رفض المكالمة فور بدء الإنذار (يستمر حتى الإيقاف)"
            textSize = 13.5f
            setTextColor(textPrimary)
            isChecked = ClientPrefs.rejectCall(this@MainActivity)
        }.also { box.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }) }

        alwaysSwitch = MaterialSwitch(this).apply {
            text = "تشغيل دائم في الخلفية (الأكثر موثوقية)"
            textSize = 13.5f
            setTextColor(textPrimary)
            isChecked = ClientPrefs.alwaysOn(this@MainActivity)
        }.also { box.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }) }

        box.addView(MaterialButton(this).apply {
            text = "حفظ الإعدادات"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            cornerRadius = dp(14)
            setBackgroundColor(Color.parseColor("#059669"))
            setTextColor(Color.WHITE)
            setOnClickListener { save() }
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(14) })

        card.addView(box)
        return card
    }

    private fun buildActionsCard(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val testBtn = MaterialButton(this).apply {
            text = "اختبار الإنذار"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setIconResource(R.drawable.ic_alarm_ring)
            iconTint = ColorStateList.valueOf(Color.WHITE)
            cornerRadius = dp(14)
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
            setOnClickListener { AlarmController.trigger(this@MainActivity, "test") }
        }
        val stopBtn = MaterialButton(this).apply {
            text = "إيقاف الإنذار"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setIconResource(R.drawable.ic_stop_circle)
            iconTint = ColorStateList.valueOf(Color.WHITE)
            cornerRadius = dp(14)
            setBackgroundColor(Color.parseColor("#DC2626"))
            setTextColor(Color.WHITE)
            setOnClickListener { AlarmController.stop(this@MainActivity) }
        }
        row.addView(testBtn, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        row.addView(stopBtn, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(6) })
        return row
    }

    private fun buildPermissionsCard(): View {
        val card = MaterialCardView(this).apply {
            radius = dp(18).toFloat()
            cardElevation = dp(1).toFloat()
            setCardBackgroundColor(cardColor)
            strokeColor = strokeSubtle
            strokeWidth = dp(1)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(12))
        }
        box.addView(TextView(this).apply {
            text = "الصلاحيات المطلوبة للعمل بكفاءة"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
            setPadding(0, 0, 0, dp(8))
        })
        permRowsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(permRowsContainer)
        card.addView(box)
        return card
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun save() {
        val n = numberInput.text.toString().trim()
        if (NumberMatcher.digits(n).length < 7) {
            Toast.makeText(this, "أدخل رقم هاتف الماستر بشكل صحيح", Toast.LENGTH_SHORT).show()
            return
        }
        ClientPrefs.save(
            this, n, policies[policySpinner.selectedItemPosition],
            stopSwitch.isChecked, rejectSwitch.isChecked, alwaysSwitch.isChecked
        )
        if (alwaysSwitch.isChecked) {
            ContextCompat.startForegroundService(this, Intent(this, GuardService::class.java))
        } else {
            stopService(Intent(this, GuardService::class.java))
        }
        Toast.makeText(this, "تم حفظ الإعدادات", Toast.LENGTH_SHORT).show()
        refresh()
    }

    private data class PermItem(val ok: Boolean, val title: String, val subtitle: String, val onAction: () -> Unit)

    private fun refresh() {
        val nm = getSystemService(NotificationManager::class.java)
        val rm = getSystemService(RoleManager::class.java)
        val pm = getSystemService(PowerManager::class.java)

        val items = listOf(
            PermItem(
                granted(Manifest.permission.READ_PHONE_STATE) && granted(Manifest.permission.READ_CALL_LOG),
                "الهاتف وسجل المكالمات والإشعارات",
                "لمعرفة رقم المتصل وإظهار زر الإيقاف"
            ) {
                val list = mutableListOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
                if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
                permLauncher.launch(list.toTypedArray())
            },
            PermItem(
                rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING),
                "تطبيق فحص المكالمات (مستحسن)",
                "يضمن قراءة الرقم حتى لو التطبيق مغلق تماماً"
            ) {
                if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                    roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                }
            },
            PermItem(
                nm.isNotificationPolicyAccessGranted,
                "تخطي وضع عدم الإزعاج (DND)",
                "لرفع الصوت تلقائياً لو الهاتف على الصامت"
            ) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            },
            PermItem(
                Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent(),
                "شاشة الإنذار الكاملة",
                "لإظهار شاشة الإيقاف فوق شاشة القفل"
            ) {
                if (Build.VERSION.SDK_INT >= 34) {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                }
            },
            PermItem(
                Settings.canDrawOverlays(this),
                "الظهور فوق التطبيقات الأخرى",
                "لضمان ظهور شاشة الإنذار فوراً"
            ) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            },
            PermItem(
                pm.isIgnoringBatteryOptimizations(packageName),
                "استثناء من توفير البطارية",
                "لمنع النظام من إغلاق التطبيق في الخلفية"
            ) {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            }
        )

        val grantedCount = items.count { it.ok }
        val numSaved = ClientPrefs.authorized(this).isNotBlank()
        readinessBadge.text = if (grantedCount == items.size && numSaved) {
            "جاهز للعمل بالكامل ($grantedCount/${items.size} صلاحيات)"
        } else {
            "الصلاحيات المفعّلة: $grantedCount من ${items.size}"
        }

        permRowsContainer.removeAllViews()
        items.forEachIndexed { idx, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            val statusIcon = ImageView(this).apply {
                setImageResource(if (item.ok) R.drawable.ic_check_circle else R.drawable.ic_warning)
                imageTintList = ColorStateList.valueOf(
                    Color.parseColor(if (item.ok) "#10B981" else "#F59E0B")
                )
            }
            row.addView(statusIcon, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(10) })

            val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            textCol.addView(TextView(this).apply {
                text = item.title
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textPrimary)
            })
            textCol.addView(TextView(this).apply {
                text = item.subtitle
                textSize = 11.5f
                setTextColor(textSecondary)
            })
            row.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })

            val btn = MaterialButton(this).apply {
                text = if (item.ok) "مفعّل" else "تفعيل"
                textSize = 12f
                cornerRadius = dp(10)
                isEnabled = !item.ok
                setBackgroundColor(Color.parseColor(if (item.ok) "#10B981" else "#2563EB"))
                setTextColor(Color.WHITE)
                setPadding(dp(12), 0, dp(12), 0)
                setOnClickListener { item.onAction() }
            }
            row.addView(btn, LinearLayout.LayoutParams(-2, dp(36)))
            permRowsContainer.addView(row)

            if (idx < items.lastIndex) {
                permRowsContainer.addView(View(this).apply {
                    setBackgroundColor(strokeSubtle)
                }, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
    }
}
