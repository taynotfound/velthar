package app.velthar.ai

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs

/** What an AI call is for. Decides which provider is tried first. */
enum class Role(val label: String) {
    MAIN("Hauptantworten (Chat & Erzähler)"),
    HELPER("Helfer (Drehbuch, Abgleich, Charakter-Generator, Lerneinheiten)"),
    UTILITY("Zusammenfassungen & Erinnerungen"),
}

data class DeviceInfo(
    val totalRamGb: Double,
    val availRamGb: Double,
    val freeStorageGb: Double,
    val arm64: Boolean,
    val sdk: Int,
    val cores: Int,
    val lowRamDevice: Boolean,
    val model: String,
    val unmetered: Boolean,
)

enum class Tier(val label: String) {
    NONE("Kein On-Device-KI möglich"),
    SMALL("Kleine KI möglich"),
    MEDIUM("Mittlere KI möglich"),
    LARGE("Große KI möglich"),
}

object DeviceCheck {

    /** Every probe is guarded: a failing check must never crash the app. */
    fun read(context: Context): DeviceInfo {
        val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager }.getOrNull()
        val mi = runCatching { ActivityManager.MemoryInfo().also { am!!.getMemoryInfo(it) } }.getOrNull()
        val free = runCatching { StatFs(LocalModels.dir(context).absolutePath).availableBytes / 1e9 }.getOrDefault(0.0)
        val unmetered = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
        }.getOrDefault(false)
        return DeviceInfo(
            totalRamGb = (mi?.totalMem ?: 0L) / 1e9,
            availRamGb = (mi?.availMem ?: 0L) / 1e9,
            freeStorageGb = free,
            arm64 = Build.SUPPORTED_ABIS.contains("arm64-v8a"),
            sdk = Build.VERSION.SDK_INT,
            cores = Runtime.getRuntime().availableProcessors(),
            lowRamDevice = am?.isLowRamDevice ?: false,
            model = "${Build.MANUFACTURER} ${Build.MODEL}",
            unmetered = unmetered,
        )
    }

    // Phones report less than the advertised RAM (an "8 GB" phone shows ~7.3 GB), hence the thresholds.
    fun tier(d: DeviceInfo): Tier = when {
        !d.arm64 || d.lowRamDevice || d.totalRamGb < 3.3 -> Tier.NONE
        d.totalRamGb < 5.3 -> Tier.SMALL
        d.totalRamGb < 7.0 -> Tier.MEDIUM
        else -> Tier.LARGE
    }

    /** Which jobs the phone can take over without hurting quality much. */
    fun localRoles(t: Tier): Set<Role> = when (t) {
        Tier.NONE -> emptySet()
        Tier.SMALL -> setOf(Role.UTILITY)
        Tier.MEDIUM -> setOf(Role.UTILITY, Role.HELPER)
        Tier.LARGE -> setOf(Role.UTILITY, Role.HELPER)
    }

    fun fits(p: LocalModelPreset, d: DeviceInfo, alreadyInstalled: Boolean = false): Boolean =
        d.arm64 && !d.lowRamDevice && d.totalRamGb >= p.minRamGb &&
            (alreadyInstalled || d.freeStorageGb >= (if (p.kind == "image") p.sizeGb * 2.2 else p.sizeGb + 0.5))

    /** Largest preset that fits, or null. */
    fun recommended(d: DeviceInfo): LocalModelPreset? =
        LocalModels.PRESETS.filter { it.kind == "llm" && fits(it, d) }.maxByOrNull { it.minRamGb }

    fun summary(d: DeviceInfo): String =
        "${d.model} · RAM ${"%.1f".format(d.totalRamGb)} GB · frei ${"%.1f".format(d.freeStorageGb)} GB · " +
            (if (d.arm64) "64-Bit-ARM" else "kein 64-Bit-ARM") + " · ${d.cores} Kerne · Android-API ${d.sdk}"
}
