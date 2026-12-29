package br.com.eletronik.bloqueador.ui

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import br.com.eletronik.bloqueador.service.BloqueadorService

object Permissoes {
    fun acessoNotificacoes(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun semRestricaoBateria(ctx: Context): Boolean =
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)

    /** No Android 15+, notificações que parecem ter código (ex.: número não salvo) ficam escondidas. */
    fun precisaLiberarNumeros(): Boolean = Build.VERSION.SDK_INT >= 35

    /** Liberado pelo comando do computador (liberar-numeros.bat). */
    fun numerosLiberados(ctx: Context): Boolean {
        if (!precisaLiberarNumeros()) return true
        return try {
            val ao = ctx.getSystemService(AppOpsManager::class.java)
            ao.unsafeCheckOpNoThrow("android:receive_sensitive_notifications", Process.myUid(), ctx.packageName) ==
                AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) { false }
    }

    fun ehSamsung(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    fun ehVivo(): Boolean = Build.MANUFACTURER.lowercase() in setOf("vivo", "iqoo") ||
        Build.BRAND.lowercase() in setOf("vivo", "iqoo")

    fun abrirAcessoNotificacoes(ctx: Context) {
        val cn = ComponentName(ctx, BloqueadorService::class.java)
        val detalhe = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString())
        } else null
        abrir(ctx, detalhe, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    @SuppressLint("BatteryLife") // app de uso próprio, fora da Play Store
    fun pedirSemRestricaoBateria(ctx: Context) {
        abrir(
            ctx,
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        )
    }

    fun abrirInfoDoApp(ctx: Context) =
        abrir(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")), null)

    fun abrirAjustesBateria(ctx: Context) =
        abrir(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_SETTINGS))

    private fun abrir(ctx: Context, principal: Intent?, reserva: Intent?) {
        for (i in listOfNotNull(principal, reserva)) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) { }
        }
    }
}
