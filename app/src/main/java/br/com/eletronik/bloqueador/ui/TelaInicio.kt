package br.com.eletronik.bloqueador.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import br.com.eletronik.bloqueador.data.Repo

@Composable
fun TelaInicio(modifier: Modifier, abrirDiagnostico: () -> Unit) {
    val ctx = LocalContext.current
    val cfg by Repo.config.collectAsState()
    val conectado by Repo.servicoConectado.collectAsState()

    // relê as permissões sempre que o usuário volta das Configurações
    var versao by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { versao++ }
    val notificacoes = remember(versao) { Permissoes.acessoNotificacoes(ctx) }
    val bateria = remember(versao) { Permissoes.semRestricaoBateria(ctx) }
    val numeros = remember(versao) { Permissoes.numerosLiberados(ctx) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val qual = when (cfg.regras.apps) {
            setOf("com.whatsapp") -> "do WhatsApp"
            setOf("com.whatsapp.w4b") -> "do WhatsApp Business"
            else -> "do WhatsApp e do Business"
        }
        Cartao {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (cfg.ligado) "Bloqueador LIGADO" else "Bloqueador DESLIGADO",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = if (cfg.ligado) VerdeOk else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        when {
                            !cfg.ligado -> "As chamadas do WhatsApp tocam normalmente."
                            !notificacoes -> "Falta liberar o acesso às notificações."
                            cfg.regras.apps.isEmpty() -> "Nenhum WhatsApp marcado em Regras."
                            cfg.regras.recusarTodas -> "Recusando todas as chamadas $qual."
                            else -> "Recusando chamadas $qual só nos horários escolhidos."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(checked = cfg.ligado, onCheckedChange = { v -> Repo.atualizar { it.copy(ligado = v) } })
            }
        }

        Cartao("Permissões") {
            ItemPermissao(
                ok = notificacoes,
                titulo = "Acesso às notificações",
                explicacao = if (notificacoes && !conectado)
                    "Liberado. Se o serviço não ligar, desligue e ligue o acesso de novo."
                else "Necessário para ver as chamadas e mensagens do WhatsApp.",
                botao = "Liberar acesso",
                acao = { Permissoes.abrirAcessoNotificacoes(ctx) },
            )
            Text(
                "Se o Android disser \"Configuração restrita\": abra Informações do app, toque nos três pontinhos " +
                    "(⋮) no canto de cima e em \"Permitir configurações restritas\". Depois volte e libere o acesso.",
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = { Permissoes.abrirInfoDoApp(ctx) }) { Text("Abrir informações do app") }

            ItemPermissao(
                ok = bateria,
                titulo = "Bateria sem restrição",
                explicacao = "Evita que o Android pause o app e deixe chamadas passarem.",
                botao = "Liberar bateria",
                acao = { Permissoes.pedirSemRestricaoBateria(ctx) },
            )

            if (Permissoes.precisaLiberarNumeros()) {
                ItemPermissao(
                    ok = numeros,
                    titulo = "Números não salvos",
                    explicacao = if (numeros) "O app vê também as chamadas de números que não estão nos contatos."
                    else "O Android esconde as chamadas de números não salvos (acha que o número é um código). " +
                        "Libera só pelo computador, uma vez: ligue a Depuração USB no celular, conecte o cabo " +
                        "e dê dois cliques em \"liberar-numeros.bat\".",
                    botao = "",
                    acao = null,
                )
            }
        }

        val vivo = Permissoes.ehVivo()
        Cartao(when { vivo -> "Economia de bateria da Vivo"; Permissoes.ehSamsung() -> "Economia de bateria da Samsung"
            else -> "Economia de bateria" }) {
            Text("Para o bloqueador nunca ser pausado:", style = MaterialTheme.typography.bodyMedium)
            if (vivo) {
                Passo(1, "Informações do app › Bateria (ou Consumo de energia) › \"Permitir atividade em segundo plano\" " +
                    "/ \"Sem restrições\".")
                Passo(2, "Configurações › Apps › Inicialização automática (Autostart) › ligue o \"Bloqueador de Chamadas\". " +
                    "Faça o mesmo para o WhatsApp.")
                Passo(3, "Configurações › Bateria › \"Alto consumo em segundo plano\" › ligue o \"Bloqueador de Chamadas\", " +
                    "se essa opção existir.")
                Passo(4, "Na tela de apps recentes, puxe o Bloqueador para baixo ou toque no cadeado, para trancá-lo " +
                    "e ele não ser fechado ao limpar.")
                Passo(5, "No WhatsApp: Configurações › Notificações, deixe ligadas as notificações de chamadas e de mensagens.")
                Text("Os nomes podem mudar um pouco conforme a versão do sistema da Vivo.",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Passo(1, "Informações do app › Bateria › marque \"Sem restrições\".")
                Passo(2, "Configurações › Bateria › Limites de uso em segundo plano › \"Apps que nunca suspendem\" › " +
                    "toque em + e adicione \"Bloqueador de Chamadas\".")
                Passo(3, "Nessa mesma tela, confira que o app NÃO está em \"Apps suspensos\" nem \"Apps em suspensão profunda\".")
                Passo(4, "No WhatsApp: Configurações › Notificações, deixe ligadas as notificações de chamadas e de mensagens.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { Permissoes.abrirInfoDoApp(ctx) }) { Text("Info do app") }
                OutlinedButton(onClick = { Permissoes.abrirAjustesBateria(ctx) }) { Text("Ajustes de bateria") }
            }
        }

        Cartao("Diagnóstico") {
            Text(
                if (cfg.diagnostico) "Ligado: registrando as notificações do WhatsApp (sem o texto das mensagens)."
                else "Desligado. Ligue se algo não funcionar e envie o arquivo para análise.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = abrirDiagnostico) {
                Icon(Icons.Filled.Build, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Abrir diagnóstico")
            }
        }
    }
}

@Composable
private fun ItemPermissao(ok: Boolean, titulo: String, explicacao: String, botao: String, acao: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (ok) "Liberado" else "Pendente",
            tint = if (ok) VerdeOk else VermelhoAlerta,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.SemiBold)
            Text(if (ok) "Liberado" else "Pendente", color = if (ok) VerdeOk else VermelhoAlerta,
                style = MaterialTheme.typography.bodySmall)
            Text(explicacao, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (!ok && acao != null) Button(onClick = acao, modifier = Modifier.fillMaxWidth()) { Text(botao) }
}

@Composable
private fun Passo(n: Int, texto: String) {
    Row {
        Text("$n.", fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}
