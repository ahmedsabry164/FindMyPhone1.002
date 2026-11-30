package com.example.findmyphone.master

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DeviceIcon(
    val key: String,
    val label: String,
    val drawableRes: Int,
    val colorInt: Int
)

data class ClientDevice(
    val id: String,
    val name: String,
    val number: String,
    val iconKey: String
)

object ClientDeviceStore {
    private const val PREF_NAME = "master_prefs"
    private const val KEY_DEVICES = "client_devices_json"
    private const val KEY_SELECTED_ID = "selected_device_id"
    private const val KEY_LEGACY_TARGET = "target"

    val icons: List<DeviceIcon> by lazy {
        listOf(
            DeviceIcon("phone", "شخصي", R.drawable.ic_device_phone, Color.parseColor("#2563EB")),
            DeviceIcon("work", "الشغل", R.drawable.ic_device_work, Color.parseColor("#4F46E5")),
            DeviceIcon("home", "البيت", R.drawable.ic_device_home, Color.parseColor("#059669")),
            DeviceIcon("tablet", "تابلت", R.drawable.ic_device_tablet, Color.parseColor("#7C3AED")),
            DeviceIcon("car", "العربية", R.drawable.ic_device_car, Color.parseColor("#EA580C")),
            DeviceIcon("family", "العائلة", R.drawable.ic_device_family, Color.parseColor("#E11D48")),
            DeviceIcon("watch", "ثانوي", R.drawable.ic_device_watch, Color.parseColor("#0891B2")),
            DeviceIcon("star", "طوارئ", R.drawable.ic_device_star, Color.parseColor("#D97706"))
        )
    }

    fun iconFor(key: String): DeviceIcon = icons.firstOrNull { it.key == key } ?: icons.first()

    fun load(context: Context): MutableList<ClientDevice> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DEVICES, null)
        val list = mutableListOf<ClientDevice>()
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list += ClientDevice(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = obj.optString("name", "جهاز"),
                        number = obj.optString("number", ""),
                        iconKey = obj.optString("iconKey", "phone")
                    )
                }
            } catch (_: Exception) { }
        } else {
            val legacy = prefs.getString(KEY_LEGACY_TARGET, "")?.trim().orEmpty()
            if (legacy.isNotEmpty()) {
                val migrated = ClientDevice(UUID.randomUUID().toString(), "موبايلي", legacy, "phone")
                list += migrated
                save(context, list)
                setSelectedId(context, migrated.id)
            }
        }
        return list
    }

    fun save(context: Context, devices: List<ClientDevice>) {
        val arr = JSONArray()
        devices.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("number", d.number)
                put("iconKey", d.iconKey)
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DEVICES, arr.toString()).apply()
    }

    fun getSelectedId(context: Context): String? =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_SELECTED_ID, null)

    fun setSelectedId(context: Context, id: String?) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SELECTED_ID, id).apply()
    }
}
