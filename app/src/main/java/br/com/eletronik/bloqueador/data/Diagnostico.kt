package br.com.eletronik.bloqueador.data

import android.app.Notification
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.provider.MediaStore
import android.service.notification.StatusBarNotification
import br.com.eletronik.bloqueador.core.Tipo
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Registro técnico das notificações do WhatsApp. Grava categoria, extras e ações,
 * mas NUNCA o conteúdo de textos (mensagens, nomes): só o tamanho deles.
 */
object Diagnostico {
    private const val ARQUIVO = "diagnostico.txt"
    private const val LIMITE_BYTES = 1_000_000L
    private val formato = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")

    /** Chaves cujo valor de texto é técnico e pode aparecer. */
    private val textosLiberados = setOf("android.template")

    private fun arquivo(ctx: Context) = File(ctx.filesDir, ARQUIVO)

    @Synchronized
    fun evento(ctx: Context, texto: String) {
        if (!Repo.config.value.diagnostico) return
        escrever(ctx, "${LocalDateTime.now().format(formato)}  $texto\n")
    }

    @Synchronized
    fun notificacao(ctx: Context, sbn: StatusBarNotification, tipo: Tipo, evento: String = "postada") {
        if (!Repo.config.value.diagnostico) return
        val n = sbn.notification
        val sb = StringBuilder()
        sb.append("==== ${LocalDateTime.now().format(formato)}  notificação $evento\n")
        sb.append("pacote=${sbn.packageName} id=${sbn.id} tag=${if (sbn.tag == null) "-" else "[${sbn.tag.length} caract.]"}\n")
        sb.append("classificação=$tipo categoria=${n.category} canal=${n.channelId}\n")
        sb.append("flags=0x${Integer.toHexString(n.flags)}${flagsLegiveis(n.flags)} prioridade=${@Suppress("DEPRECATION") n.priority}\n")
        sb.append("ongoing=${sbn.isOngoing} clearable=${sbn.isClearable} grupo=${n.group != null}\n")
        sb.append("extras:\n")
        val e = n.extras
        for (k in e.keySet().sorted()) {
            sb.append("  $k = ${descrever(k, valor(e, k))}\n")
        }
        val acoes = n.actions
        if (acoes.isNullOrEmpty()) {
            sb.append("ações: nenhuma\n")
        } else {
            sb.append("ações:\n")
            acoes.forEachIndexed { i, a ->
                val contextual = Build.VERSION.SDK_INT >= 29 && a.isContextual
                val titulo = if (contextual) "[sugestão, ${a.title?.length ?: 0} caract.]" else "\"${a.title}\""
                val ri = a.remoteInputs
                val semantica = a.semanticAction
                sb.append("  [$i] $titulo semântica=$semantica contextual=$contextual remoteInputs=${ri?.size ?: 0}")
                ri?.forEach { r -> sb.append(" {chave=${r.resultKey}, livre=${r.allowFreeFormInput}, opções=${r.choices?.size ?: 0}}") }
                sb.append("\n")
            }
        }
        escrever(ctx, sb.toString())
    }

    @Suppress("DEPRECATION")
    private fun valor(b: Bundle, k: String): Any? = try { b.get(k) } catch (e: Exception) { "erro ao ler: ${e.javaClass.simpleName}" }

    private fun descrever(chave: String, v: Any?): String = when (v) {
        null -> "null"
        is Boolean, is Int, is Long, is Float, is Double -> v.toString()
        is CharSequence -> if (chave in textosLiberados) v.toString() else "[texto, ${v.length} caract.]"
        is PendingIntent -> "PendingIntent"
        is Bundle -> "Bundle(${v.keySet().sorted().joinToString()})"
        is Array<*> -> "array[${v.size}] de ${v.firstOrNull()?.javaClass?.simpleName ?: "?"}" +
            if (v.firstOrNull() is Bundle) " campos=(${(v.first() as Bundle).keySet().sorted().joinToString()})" else ""
        is ArrayList<*> -> "lista[${v.size}] de ${v.firstOrNull()?.javaClass?.simpleName ?: "?"}"
        is IntArray -> "int[${v.size}]"
        is Parcelable -> v.javaClass.simpleName
        else -> v.javaClass.simpleName
    }

    private fun flagsLegiveis(f: Int): String {
        val nomes = mutableListOf<String>()
        if (f and Notification.FLAG_ONGOING_EVENT != 0) nomes += "ONGOING"
        if (f and Notification.FLAG_INSISTENT != 0) nomes += "INSISTENT"
        if (f and Notification.FLAG_NO_CLEAR != 0) nomes += "NO_CLEAR"
        if (f and Notification.FLAG_FOREGROUND_SERVICE != 0) nomes += "FOREGROUND"
        if (f and Notification.FLAG_GROUP_SUMMARY != 0) nomes += "GROUP_SUMMARY"
        @Suppress("DEPRECATION")
        if (f and Notification.FLAG_HIGH_PRIORITY != 0) nomes += "HIGH_PRIORITY"
        return if (nomes.isEmpty()) "" else " (${nomes.joinToString("|")})"
    }

    private fun escrever(ctx: Context, texto: String) {
        val f = arquivo(ctx)
        try {
            if (f.length() > LIMITE_BYTES) {
                val resto = f.readText().takeLast((LIMITE_BYTES / 2).toInt())
                f.writeText("(início antigo descartado)\n$resto")
            }
            f.appendText(texto)
        } catch (_: Exception) { }
    }

    fun tamanho(ctx: Context): Long = arquivo(ctx).length()

    @Synchronized
    fun limpar(ctx: Context) { arquivo(ctx).delete() }

    private fun cabecalho(ctx: Context): String {
        val versao = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "?" }
        return "Bloqueador de Chamadas $versao - diagnóstico\n" +
            "Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "Gerado em ${LocalDateTime.now().format(formato)}\n" +
            "Textos de mensagens e nomes NÃO são gravados; aparecem só como [texto, N caract.].\n\n"
    }

    /** Cópia para compartilhar (via FileProvider). */
    fun copiaParaCompartilhar(ctx: Context): File {
        val dir = File(ctx.cacheDir, "export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "diagnostico-${carimbo()}.txt")
        f.writeText(cabecalho(ctx) + (if (arquivo(ctx).exists()) arquivo(ctx).readText() else "(vazio)\n"))
        return f
    }

    /** Salva na pasta Download do aparelho. Devolve o nome do arquivo. */
    fun salvarEmDownloads(ctx: Context): String {
        val nome = "bloqueador-diagnostico-${carimbo()}.txt"
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nome)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        }
        val uri: Uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
            ?: error("não foi possível criar o arquivo")
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(cabecalho(ctx).toByteArray())
            if (arquivo(ctx).exists()) out.write(arquivo(ctx).readBytes())
        }
        return nome
    }

    private fun carimbo() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
}
