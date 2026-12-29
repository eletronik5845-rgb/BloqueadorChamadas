package br.com.eletronik.bloqueador.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import br.com.eletronik.bloqueador.core.AvaliadorRegras
import br.com.eletronik.bloqueador.core.Intervalo
import br.com.eletronik.bloqueador.core.Regras
import br.com.eletronik.bloqueador.core.Texto
import br.com.eletronik.bloqueador.data.Repo
import java.time.DayOfWeek

private val nomesDias = listOf(
    DayOfWeek.MONDAY to "Seg", DayOfWeek.TUESDAY to "Ter", DayOfWeek.WEDNESDAY to "Qua",
    DayOfWeek.THURSDAY to "Qui", DayOfWeek.FRIDAY to "Sex", DayOfWeek.SATURDAY to "Sáb", DayOfWeek.SUNDAY to "Dom",
)

fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

private fun mudarRegras(f: (Regras) -> Regras) = Repo.atualizar { it.copy(regras = f(it.regras)) }

@Composable
fun TelaRegras(modifier: Modifier) {
    val cfg by Repo.config.collectAsState()
    val regras = cfg.regras

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Cartao("Qual WhatsApp bloquear") {
            listOf("com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business").forEach { (pacote, nome) ->
                val marcado = pacote in regras.apps
                Row(
                    Modifier.fillMaxWidth().toggleable(value = marcado, role = Role.Checkbox, onValueChange = { v ->
                        mudarRegras { it.copy(apps = if (v) it.apps + pacote else it.apps - pacote) }
                    }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = marcado, onCheckedChange = null)
                    Text(nome, Modifier.padding(start = 8.dp))
                }
            }
            if (regras.apps.isEmpty()) {
                Text("Nenhum marcado: nenhuma chamada será recusada.", color = VermelhoAlerta)
            } else {
                Text("O que não estiver marcado toca normalmente e não recebe aviso.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }

        Cartao("Quando recusar") {
            OpcaoRadio("Recusar todas as chamadas", regras.recusarTodas) {
                mudarRegras { it.copy(recusarTodas = true) }
            }
            OpcaoRadio("Só em certos horários", !regras.recusarTodas) {
                mudarRegras {
                    val faixas = it.intervalos.ifEmpty { listOf(Intervalo(DayOfWeek.entries.toSet(), 0, 0)) }
                    it.copy(recusarTodas = false, intervalos = faixas)
                }
            }
            if (!regras.recusarTodas) {
                Text(
                    "Fora destas faixas as chamadas tocam normalmente. Início igual ao fim = o dia inteiro; " +
                        "fim antes do início = passa da meia-noite.",
                    style = MaterialTheme.typography.bodySmall,
                )
                regras.intervalos.forEachIndexed { i, faixa ->
                    HorizontalDivider()
                    EditorFaixa(
                        faixa = faixa,
                        mudar = { nova -> mudarRegras { r -> r.copy(intervalos = r.intervalos.toMutableList().also { it[i] = nova }) } },
                        remover = { mudarRegras { r -> r.copy(intervalos = r.intervalos.filterIndexed { j, _ -> j != i }) } },
                    )
                }
                if (regras.intervalos.isEmpty()) {
                    Text("Nenhuma faixa: nenhuma chamada será recusada.", color = VermelhoAlerta)
                }
                OutlinedButton(onClick = {
                    mudarRegras { it.copy(intervalos = it.intervalos + Intervalo(
                        setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                        8 * 60, 18 * 60)) }
                }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("Adicionar faixa")
                }
            }
        }

        ContatosLiberados(regras)
    }
}

@Composable
private fun OpcaoRadio(texto: String, marcado: Boolean, escolher: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = marcado, onClick = escolher, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = marcado, onClick = null)
        Text(texto, Modifier.padding(start = 8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorFaixa(faixa: Intervalo, mudar: (Intervalo) -> Unit, remover: () -> Unit) {
    var editando by remember { mutableStateOf<Boolean?>(null) } // true = início, false = fim
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            nomesDias.forEach { (dia, nome) ->
                FilterChip(
                    selected = dia in faixa.dias,
                    onClick = { mudar(faixa.copy(dias = if (dia in faixa.dias) faixa.dias - dia else faixa.dias + dia)) },
                    label = { Text(nome) },
                    leadingIcon = if (dia in faixa.dias) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Das ")
            TextButton(onClick = { editando = true }) { Text(hhmm(faixa.inicioMin), fontWeight = FontWeight.Bold) }
            Text(" às ")
            TextButton(onClick = { editando = false }) { Text(hhmm(faixa.fimMin), fontWeight = FontWeight.Bold) }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = remover) { Icon(Icons.Filled.Delete, contentDescription = "Remover faixa") }
            }
        }
        if (faixa.dias.isEmpty()) Text("Escolha pelo menos um dia.", color = VermelhoAlerta,
            style = MaterialTheme.typography.bodySmall)
        else if (faixa.inicioMin == faixa.fimMin) Text("Dia inteiro", style = MaterialTheme.typography.bodySmall)
    }
    editando?.let { inicio ->
        SeletorHora(
            titulo = if (inicio) "Início" else "Fim",
            minutos = if (inicio) faixa.inicioMin else faixa.fimMin,
            fechar = { editando = null },
            escolher = { m -> mudar(if (inicio) faixa.copy(inicioMin = m) else faixa.copy(fimMin = m)); editando = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeletorHora(titulo: String, minutos: Int, fechar: () -> Unit, escolher: (Int) -> Unit) {
    val estado = rememberTimePickerState(initialHour = minutos / 60, initialMinute = minutos % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(titulo) },
        text = { TimePicker(state = estado) },
        confirmButton = { TextButton(onClick = { escolher(estado.hour * 60 + estado.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContatosLiberados(regras: Regras) {
    var novo by remember { mutableStateOf("") }
    val historico by Repo.historico.collectAsState()
    val sugestoes = remember(historico, regras.liberados) {
        Repo.contatosRecentes().filter { !AvaliadorRegras.contatoLiberado(regras, it) }.take(12)
    }
    fun adicionar(nome: String) {
        val n = Texto.nomeContato(nome)
        if (n.isNotEmpty() && !AvaliadorRegras.contatoLiberado(regras, n)) {
            mudarRegras { it.copy(liberados = it.liberados + n) }
        }
        novo = ""
    }

    Cartao("Contatos liberados") {
        Text(
            "Chamadas destes contatos nunca são recusadas. Use o nome exatamente como aparece na notificação " +
                "do WhatsApp (maiúsculas e acentos não importam).",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = novo, onValueChange = { novo = it }, singleLine = true,
                label = { Text("Nome do contato") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { adicionar(novo) }),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { adicionar(novo) }, enabled = novo.isNotBlank()) {
                Icon(Icons.Filled.Add, contentDescription = "Adicionar")
            }
        }
        if (regras.liberados.isEmpty()) Text("Nenhum contato liberado.", style = MaterialTheme.typography.bodyMedium)
        regras.liberados.forEach { nome ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nome, Modifier.weight(1f))
                IconButton(onClick = { mudarRegras { r -> r.copy(liberados = r.liberados - nome) } }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remover $nome")
                }
            }
        }
        if (sugestoes.isNotEmpty()) {
            Text("Ligaram recentemente (toque para liberar):", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sugestoes.forEach { s -> AssistChip(onClick = { adicionar(s) }, label = { Text(s) }) }
            }
        }
    }
}
