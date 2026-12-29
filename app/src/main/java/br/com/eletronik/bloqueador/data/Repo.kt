package br.com.eletronik.bloqueador.data

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import br.com.eletronik.bloqueador.core.EstadoContato
import br.com.eletronik.bloqueador.core.Intervalo
import br.com.eletronik.bloqueador.core.LimiteAviso
import br.com.eletronik.bloqueador.core.Detector
import br.com.eletronik.bloqueador.core.Regras
import br.com.eletronik.bloqueador.core.Texto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

const val MENSAGEM_PADRAO =
    "Olá! Aqui é da Eletronik. Não atendemos chamadas pelo WhatsApp. Por favor, envie sua mensagem " +
        "por texto ou áudio e responderemos assim que possível. Obrigado!"

data class Config(
    val ligado: Boolean = true,
    val regras: Regras = Regras(),
    val mensagem: String = MENSAGEM_PADRAO,
    val avisoLigado: Boolean = true,
    val diagnostico: Boolean = false,
)

/** Resultado da tentativa de recusar. */
enum class Resultado { RECUSADA, SEM_BOTAO, FALHOU, LIBERADO, FORA_DO_HORARIO }

/** Situação do aviso por texto ligado a uma chamada. */
enum class Aviso { AGUARDANDO, ENVIADO, JA_AVISADO, DESATIVADO, FALHOU, NAO_SE_APLICA }

data class Registro(
    val id: Long = 0,
    val pacote: String,
    val contato: String,
    val quando: Long,
    val video: Boolean,
    val resultado: Resultado,
    val detalhe: String?,
    val aviso: Aviso,
    val avisoQuando: Long? = null,
)

/** Tudo fica só no aparelho: SharedPreferences para ajustes e SQLite para histórico. */
object Repo {
    private lateinit var prefs: SharedPreferences
    private lateinit var banco: Banco

    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> = _config

    private val _historico = MutableStateFlow<List<Registro>>(emptyList())
    val historico: StateFlow<List<Registro>> = _historico

    private val _servicoConectado = MutableStateFlow(false)
    val servicoConectado: StateFlow<Boolean> = _servicoConectado

    @Synchronized
    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        val app = ctx.applicationContext
        prefs = app.getSharedPreferences("config", Context.MODE_PRIVATE)
        banco = Banco(app)
        _config.value = carregar()
        recarregarHistorico()
    }

    fun setServicoConectado(v: Boolean) { _servicoConectado.value = v }

    // ---------- ajustes ----------

    @Synchronized
    fun atualizar(mudanca: (Config) -> Config) {
        val novo = mudanca(_config.value)
        salvar(novo)
        _config.value = novo
    }

    private fun carregar(): Config {
        val padrao = Config()
        return Config(
            ligado = prefs.getBoolean("ligado", padrao.ligado),
            regras = Regras(
                recusarTodas = prefs.getBoolean("recusarTodas", true),
                intervalos = lerIntervalos(prefs.getString("intervalos", null)),
                liberados = lerLista(prefs.getString("liberados", null)),
                apps = prefs.getString("apps", null)?.let { lerLista(it).toSet() } ?: Detector.PACOTES,
            ),
            mensagem = prefs.getString("mensagem", null) ?: MENSAGEM_PADRAO,
            avisoLigado = prefs.getBoolean("avisoLigado", padrao.avisoLigado),
            diagnostico = prefs.getBoolean("diagnostico", padrao.diagnostico),
        )
    }

    private fun salvar(c: Config) {
        prefs.edit()
            .putBoolean("ligado", c.ligado)
            .putBoolean("recusarTodas", c.regras.recusarTodas)
            .putString("intervalos", gravarIntervalos(c.regras.intervalos))
            .putString("liberados", JSONArray(c.regras.liberados).toString())
            .putString("apps", JSONArray(c.regras.apps.toList()).toString())
            .putString("mensagem", c.mensagem)
            .putBoolean("avisoLigado", c.avisoLigado)
            .putBoolean("diagnostico", c.diagnostico)
            .apply()
    }

    private fun lerLista(json: String?): List<String> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { a.getString(it) }
    } catch (_: Exception) { emptyList() }

    private fun lerIntervalos(json: String?): List<Intervalo> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) {
            val o = a.getJSONObject(it)
            val d = o.getJSONArray("dias")
            Intervalo(
                dias = List(d.length()) { i -> DayOfWeek.of(d.getInt(i)) }.toSet(),
                inicioMin = o.getInt("ini"),
                fimMin = o.getInt("fim"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private fun gravarIntervalos(l: List<Intervalo>): String {
        val a = JSONArray()
        l.forEach { i ->
            a.put(JSONObject()
                .put("dias", JSONArray(i.dias.map { it.value }.sorted()))
                .put("ini", i.inicioMin)
                .put("fim", i.fimMin))
        }
        return a.toString()
    }

    // ---------- estado por contato ----------

    @Synchronized
    fun estado(chave: String): EstadoContato {
        banco.readableDatabase.rawQuery(
            "SELECT ultima_recusa, ultimo_aviso FROM contato WHERE chave = ?", arrayOf(chave)
        ).use { c ->
            if (!c.moveToFirst()) return EstadoContato()
            return EstadoContato(
                ultimaRecusa = if (c.isNull(0)) null else c.getLong(0),
                ultimoAviso = if (c.isNull(1)) null else c.getLong(1),
            )
        }
    }

    @Synchronized
    fun marcarRecusa(chave: String, quando: Long) = gravarEstado(chave, estado(chave).copy(ultimaRecusa = quando))

    @Synchronized
    fun marcarAviso(chave: String, quando: Long) = gravarEstado(chave, estado(chave).copy(ultimoAviso = quando))

    /** Desfaz a marca de aviso quando o envio falhou (permite nova tentativa). */
    @Synchronized
    fun desfazerAviso(chave: String, anterior: Long?) = gravarEstado(chave, estado(chave).copy(ultimoAviso = anterior))

    private fun gravarEstado(chave: String, e: EstadoContato) {
        val v = ContentValues().apply {
            put("chave", chave)
            if (e.ultimaRecusa == null) putNull("ultima_recusa") else put("ultima_recusa", e.ultimaRecusa)
            if (e.ultimoAviso == null) putNull("ultimo_aviso") else put("ultimo_aviso", e.ultimoAviso)
        }
        banco.writableDatabase.insertWithOnConflict("contato", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ---------- histórico ----------

    @Synchronized
    fun registrar(r: Registro): Long {
        val v = ContentValues().apply {
            put("pacote", r.pacote)
            put("contato", r.contato)
            put("chave", Texto.chaveContato(r.pacote, r.contato))
            put("quando", r.quando)
            put("video", if (r.video) 1 else 0)
            put("resultado", r.resultado.name)
            put("detalhe", r.detalhe)
            put("aviso", r.aviso.name)
            r.avisoQuando?.let { put("aviso_quando", it) }
        }
        val id = banco.writableDatabase.insert("historico", null, v)
        // mantém no máximo 2000 registros
        banco.writableDatabase.execSQL(
            "DELETE FROM historico WHERE id NOT IN (SELECT id FROM historico ORDER BY quando DESC LIMIT 2000)"
        )
        recarregarHistorico()
        return id
    }

    /** Marca como resolvidas as chamadas recusadas desse contato que esperavam o aviso (últimas 12 h). */
    @Synchronized
    fun atualizarAvisoPendente(chave: String, aviso: Aviso, quando: Long) {
        val v = ContentValues().apply {
            put("aviso", aviso.name)
            put("aviso_quando", quando)
        }
        banco.writableDatabase.update(
            "historico", v, "chave = ? AND aviso IN (?, ?) AND quando >= ?",
            arrayOf(chave, Aviso.AGUARDANDO.name, Aviso.FALHOU.name, (quando - LimiteAviso.JANELA_MS).toString())
        )
        recarregarHistorico()
    }

    @Synchronized
    fun limparHistorico() {
        banco.writableDatabase.delete("historico", null, null)
        recarregarHistorico()
    }

    /** Nomes que já ligaram (para liberar com um toque). */
    fun contatosRecentes(): List<String> =
        _historico.value.map { it.contato }.filter { it.isNotBlank() }.distinct().take(30)

    private fun recarregarHistorico() {
        val lista = mutableListOf<Registro>()
        banco.readableDatabase.rawQuery(
            "SELECT id, pacote, contato, quando, video, resultado, detalhe, aviso, aviso_quando " +
                "FROM historico ORDER BY quando DESC LIMIT 1000", null
        ).use { c ->
            while (c.moveToNext()) {
                lista += Registro(
                    id = c.getLong(0),
                    pacote = c.getString(1),
                    contato = c.getString(2),
                    quando = c.getLong(3),
                    video = c.getInt(4) == 1,
                    resultado = runCatching { Resultado.valueOf(c.getString(5)) }.getOrDefault(Resultado.FALHOU),
                    detalhe = c.getString(6),
                    aviso = runCatching { Aviso.valueOf(c.getString(7)) }.getOrDefault(Aviso.NAO_SE_APLICA),
                    avisoQuando = if (c.isNull(8)) null else c.getLong(8),
                )
            }
        }
        _historico.value = lista
    }

    private class Banco(ctx: Context) : SQLiteOpenHelper(ctx, "bloqueador.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE historico (id INTEGER PRIMARY KEY AUTOINCREMENT, pacote TEXT NOT NULL, " +
                    "contato TEXT NOT NULL, chave TEXT NOT NULL, quando INTEGER NOT NULL, video INTEGER NOT NULL, " +
                    "resultado TEXT NOT NULL, detalhe TEXT, aviso TEXT NOT NULL, aviso_quando INTEGER)"
            )
            db.execSQL("CREATE INDEX historico_chave ON historico(chave, aviso)")
            db.execSQL(
                "CREATE TABLE contato (chave TEXT PRIMARY KEY, ultima_recusa INTEGER, ultimo_aviso INTEGER)"
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }
}
