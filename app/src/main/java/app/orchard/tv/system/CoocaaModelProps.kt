package app.orchard.tv.system

import android.content.Context

/**
 * Coocaa's SkyBootIntent picks the boot home from bootintent.xml: its `modelhome` entry starts
 * persist.service.model.pkg/.cls directly when both are set, ahead of the DEFAULT_HOMEPAGE
 * fallback that names the Coocaa desktop. com.tianci.system clears the pair about 24 s into
 * every boot (issue #894), so with nothing writing it back every boot after the first spends
 * a few seconds in the Coocaa desktop before the guard pulls Aerial forward.
 *
 * Aerial writes the pair back when it reaches the front and again a few seconds later, past the
 * clear, so the next boot starts straight in Aerial. Only model.* is written, never homepage.*
 * (see the PR #992 note on [CoocaaHome]): the firmware clears model.* on every boot by itself,
 * so an Aerial that leaves without a restore loses its boot route within one boot of leaving —
 * nothing keeps pointing at a component that no longer exists, and no Home key route is ever
 * rewritten to a missing activity. Writing is a SystemProperties.set call, which only goes
 * through on SELinux-permissive firmwares; where it fails the behavior is simply unchanged.
 */
object CoocaaModelProps {
    private const val PKG_PROP = "persist.service.model.pkg"
    private const val CLS_PROP = "persist.service.model.cls"

    /** Whether the firmware runs Tianci services: elsewhere the properties mean nothing. */
    fun applies(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo("com.tianci.system", 0)
        true
    }.getOrDefault(false)

    /** Whether the properties currently name Aerial, so the next boot starts straight in it. */
    fun armed(context: Context): Boolean {
        val pkg = property(PKG_PROP).orEmpty()
        val cls = property(CLS_PROP).orEmpty()
        return pkg == context.packageName && cls == "$pkg.MainActivity"
    }

    /** Writes the model.* pair; returns whether both writes went through. */
    fun write(context: Context): Boolean {
        val pkg = context.packageName
        val cls = "$pkg.MainActivity"
        return set(PKG_PROP, pkg) && set(CLS_PROP, cls)
    }

    private fun set(key: String, value: String): Boolean = runCatching {
        Class.forName("android.os.SystemProperties")
            .getMethod("set", String::class.java, String::class.java)
            .invoke(null, key, value)
        true
    }.getOrDefault(false)

    private fun property(key: String): String? = runCatching {
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, key) as String
    }.getOrNull()
}
