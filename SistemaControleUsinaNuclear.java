import java.time.Duration;
import java.time.LocalDateTime;

class ContextoUsina {
    private double temperatura;
    private double pressao;
    private double nivelRadiacao;
    private boolean sistemaResfriamentoAtivo;
    private LocalDateTime inicioAlertaAmarelo;
    private LocalDateTime inicioAlertaVermelho;
    
    public ContextoUsina() {
        this.temperatura = 25.0;
        this.pressao = 1.0;
        this.nivelRadiacao = 0.1;
        this.sistemaResfriamentoAtivo = true;
    }

    public double getTemperatura() { return temperatura; }
    public void setTemperatura(double temperatura) { this.temperatura = temperatura; }
    
    public double getPressao() { return pressao; }
    public void setPressao(double pressao) { this.pressao = pressao; }
    
    public double getNivelRadiacao() { return nivelRadiacao; }
    public void setNivelRadiacao(double nivel) { this.nivelRadiacao = nivel; }
    
    public boolean isSistemaResfriamentoAtivo() { return sistemaResfriamentoAtivo; }
    public void setSistemaResfriamentoAtivo(boolean ativo) { this.sistemaResfriamentoAtivo = ativo; }
    
    public LocalDateTime getInicioAlertaAmarelo() { return inicioAlertaAmarelo; }
    public void setInicioAlertaAmarelo(LocalDateTime inicio) { this.inicioAlertaAmarelo = inicio; }
    
    public LocalDateTime getInicioAlertaVermelho() { return inicioAlertaVermelho; }
    public void setInicioAlertaVermelho(LocalDateTime inicio) { this.inicioAlertaVermelho = inicio; }
    
    @Override
    public String toString() {
        return String.format("Temp: %.1f°C | Pressão: %.1f bar | Radiação: %.2f mSv | Resfriamento: %s",
            temperatura, pressao, nivelRadiacao, sistemaResfriamentoAtivo ? "ATIVO" : "FALHA");
    }
}

abstract class EstadoUsina {
    protected String nome;
    
    public EstadoUsina(String nome) {
        this.nome = nome;
    }
    
    public String getNome() { return nome; }

    public abstract void verificarCondicoes(UsinaNuclear usina);
    public abstract void aumentarTemperatura(UsinaNuclear usina, double delta);
    public abstract void diminuirTemperatura(UsinaNuclear usina, double delta);
    public abstract void falharSistemaResfriamento(UsinaNuclear usina);
    
    protected void log(String mensagem) {
        System.out.println("[" + nome + "] " + mensagem);
    }
}

class EstadoDesligada extends EstadoUsina {
    public EstadoDesligada() {
        super("DESLIGADA");
    }
    
    @Override
    public void verificarCondicoes(UsinaNuclear usina) {
        log("Usina desligada. Aguardando comando de inicialização.");
    }
    
    @Override
    public void aumentarTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() + delta);
        log("Temperatura aumentada para " + contexto.getTemperatura() + "°C");

        if (contexto.getTemperatura() >= 100.0 && contexto.getTemperatura() <= 300.0) {
            log("Condições ideais atingidas. Iniciando operação normal.");
            usina.mudarEstado(new EstadoOperacaoNormal());
        }
    }
    
    @Override
    public void diminuirTemperatura(UsinaNuclear usina, double delta) {
        log("Usina já está desligada. Temperatura estável.");
    }
    
    @Override
    public void falharSistemaResfriamento(UsinaNuclear usina) {
        log("Sem impacto - usina desligada.");
    }
}

class EstadoOperacaoNormal extends EstadoUsina {
    public EstadoOperacaoNormal() {
        super("OPERACAO_NORMAL");
    }
    
    @Override
    public void verificarCondicoes(UsinaNuclear usina) {
        ContextoUsina contexto = usina.getContexto();

        if (contexto.getTemperatura() > 300.0) {
            log("⚠ ATENÇÃO: Temperatura excedeu 300°C!");
            log("Transição automática: OPERACAO_NORMAL → ALERTA_AMARELO");
            contexto.setInicioAlertaAmarelo(LocalDateTime.now());
            usina.mudarEstado(new EstadoAlertaAmarelo());
        }
    }
    
    @Override
    public void aumentarTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() + delta);
        log("Temperatura aumentada para " + contexto.getTemperatura() + "°C");
        verificarCondicoes(usina);
    }
    
    @Override
    public void diminuirTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() - delta);
        log("Temperatura reduzida para " + contexto.getTemperatura() + "°C");
        
        if (contexto.getTemperatura() < 100.0) {
            log("Temperatura muito baixa. Desligando usina.");
            usina.mudarEstado(new EstadoDesligada());
        }
    }
    
    @Override
    public void falharSistemaResfriamento(UsinaNuclear usina) {
        log("⚠ Sistema de resfriamento falhou em operação normal!");
        log("Transição de emergência: OPERACAO_NORMAL → ALERTA_AMARELO");
        usina.mudarEstado(new EstadoAlertaAmarelo());
    }
}

class EstadoAlertaAmarelo extends EstadoUsina {
    public EstadoAlertaAmarelo() {
        super("ALERTA_AMARELO");
    }
    
    @Override
    public void verificarCondicoes(UsinaNuclear usina) {
        ContextoUsina contexto = usina.getContexto();

        if (contexto.getTemperatura() > 400.0) {
            if (contexto.getInicioAlertaAmarelo() == null) {
                contexto.setInicioAlertaAmarelo(LocalDateTime.now());
                log("⏱ Temperatura > 400°C - Iniciando contagem de 30 segundos");
            } else {
                Duration duracao = Duration.between(contexto.getInicioAlertaAmarelo(), LocalDateTime.now());
                long segundos = duracao.getSeconds();
                
                log("⏱ Temperatura crítica há " + segundos + " segundos");
                
                if (segundos >= 30) {
                    log("🔴 CRÍTICO: Temperatura > 400°C por mais de 30 segundos!");
                    log("Transição automática: ALERTA_AMARELO → ALERTA_VERMELHO");
                    contexto.setInicioAlertaVermelho(LocalDateTime.now());
                    usina.mudarEstado(new EstadoAlertaVermelho());
                }
            }
        } else {
            if (contexto.getInicioAlertaAmarelo() != null && contexto.getTemperatura() <= 400.0) {
                log("Temperatura voltou abaixo de 400°C - Reset do contador");
                contexto.setInicioAlertaAmarelo(null);
            }

            if (contexto.getTemperatura() <= 300.0 && contexto.isSistemaResfriamentoAtivo()) {
                log("Condições normalizadas. Retornando à operação normal.");
                contexto.setInicioAlertaAmarelo(null);
                usina.mudarEstado(new EstadoOperacaoNormal());
            }
        }
    }
    
    @Override
    public void aumentarTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() + delta);
        log("⚠ Temperatura aumentada para " + contexto.getTemperatura() + "°C [ALERTA]");
        verificarCondicoes(usina);
    }
    
    @Override
    public void diminuirTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() - delta);
        log("Temperatura reduzida para " + contexto.getTemperatura() + "°C");
        verificarCondicoes(usina);
    }
    
    @Override
    public void falharSistemaResfriamento(UsinaNuclear usina) {
        log("🔴 CRÍTICO: Falha no resfriamento durante alerta amarelo!");
        usina.getContexto().setSistemaResfriamentoAtivo(false);
    }
}

class EstadoAlertaVermelho extends EstadoUsina {
    public EstadoAlertaVermelho() {
        super("ALERTA_VERMELHO");
    }
    
    @Override
    public void verificarCondicoes(UsinaNuclear usina) {
        ContextoUsina contexto = usina.getContexto();

        if (!contexto.isSistemaResfriamentoAtivo()) {
            log("EMERGÊNCIA: Sistema de resfriamento falhou!");
            log("Transição: ALERTA_VERMELHO → EMERGENCIA");
            usina.mudarEstado(new EstadoEmergencia());
        }

        else if (contexto.getTemperatura() <= 400.0) {
            log("Temperatura reduzida abaixo de 400°C. Retornando ao alerta amarelo.");
            contexto.setInicioAlertaVermelho(null);
            usina.mudarEstado(new EstadoAlertaAmarelo());
        }
    }
    
    @Override
    public void aumentarTemperatura(UsinaNuclear usina, double delta) {
        log("🔴 PERIGO: Aumento de temperatura bloqueado em alerta vermelho!");
    }
    
    @Override
    public void diminuirTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() - delta);
        log("Resfriamento de emergência: " + contexto.getTemperatura() + "°C");
        verificarCondicoes(usina);
    }
    
    @Override
    public void falharSistemaResfriamento(UsinaNuclear usina) {
        usina.getContexto().setSistemaResfriamentoAtivo(false);
        verificarCondicoes(usina);
    }
}

class EstadoEmergencia extends EstadoUsina {
    public EstadoEmergencia() {
        super("EMERGENCIA");
    }
    
    @Override
    public void verificarCondicoes(UsinaNuclear usina) {
        log("ESTADO DE EMERGÊNCIA ATIVO - Protocolo de contenção iniciado");
        log("PREVENÇÃO: Não é possível retornar estados anteriores (transição unidirecional)");
    }
    
    @Override
    public void aumentarTemperatura(UsinaNuclear usina, double delta) {
        log("BLOQUEADO: Operações desabilitadas no estado de emergência!");
    }
    
    @Override
    public void diminuirTemperatura(UsinaNuclear usina, double delta) {
        ContextoUsina contexto = usina.getContexto();
        contexto.setTemperatura(contexto.getTemperatura() - delta);
        log("Resfriamento de contenção: " + contexto.getTemperatura() + "°C");

        if (contexto.getTemperatura() < 100.0) {
            log("Temperatura estabilizada. Usina deve ser desligada manualmente.");
        }
    }
    
    @Override
    public void falharSistemaResfriamento(UsinaNuclear usina) {
        log("Sistema já em estado crítico!");
    }
}

class EstadoManutencao extends EstadoUsina {
    private EstadoUsina estadoAnterior;
    
    public EstadoManutencao(EstadoUsina estadoAnterior) {
        super("MANUTENCAO");
        this.estadoAnterior = estadoAnterior;
    }
    
    @Override
    public void verificarCondicoes(UsinaNuclear usina) {
        log("Modo manutenção ativo. Verificações automáticas desabilitadas.");
        log("Estado anterior preservado: " + estadoAnterior.getNome());
    }
    
    @Override
    public void aumentarTemperatura(UsinaNuclear usina, double delta) {
        log("Ajuste manual de temperatura permitido em manutenção");
        usina.getContexto().setTemperatura(usina.getContexto().getTemperatura() + delta);
    }
    
    @Override
    public void diminuirTemperatura(UsinaNuclear usina, double delta) {
        log("Ajuste manual de temperatura permitido em manutenção");
        usina.getContexto().setTemperatura(usina.getContexto().getTemperatura() - delta);
    }
    
    @Override
    public void falharSistemaResfriamento(UsinaNuclear usina) {
        log("Ação registrada durante manutenção");
        usina.getContexto().setSistemaResfriamentoAtivo(false);
    }
    
    public void sairManutencao(UsinaNuclear usina) {
        log("Saindo do modo manutenção. Retornando ao estado: " + estadoAnterior.getNome());
        usina.mudarEstado(estadoAnterior);
    }
}

class UsinaNuclear {
    private EstadoUsina estadoAtual;
    private ContextoUsina contexto;
    
    public UsinaNuclear() {
        this.contexto = new ContextoUsina();
        this.estadoAtual = new EstadoDesligada();
        System.out.println("🏭 Usina Nuclear Inicializada - Estado: " + estadoAtual.getNome());
    }
    
    public void mudarEstado(EstadoUsina novoEstado) {
        System.out.println("\n>>> MUDANÇA DE ESTADO: " + estadoAtual.getNome() + 
                          " → " + novoEstado.getNome() + " <<<\n");
        this.estadoAtual = novoEstado;
    }
    
    public void entrarModoManutencao() {
        System.out.println("\nATIVANDO MODO MANUTENÇÃO 🔧");
        this.estadoAtual = new EstadoManutencao(this.estadoAtual);
    }
    
    public void sairModoManutencao() {
        if (estadoAtual instanceof EstadoManutencao) {
            ((EstadoManutencao) estadoAtual).sairManutencao(this);
        }
    }

    public void simularPassagemTempo(int segundos) {
        ContextoUsina ctx = getContexto();
        if (ctx.getInicioAlertaAmarelo() != null) {
            ctx.setInicioAlertaAmarelo(ctx.getInicioAlertaAmarelo().minusSeconds(segundos));
            System.out.println(" [SIMULAÇÃO] Avançando " + segundos + " segundos no tempo");
        }
    }

    public void verificarCondicoes() {
        estadoAtual.verificarCondicoes(this);
    }
    
    public void aumentarTemperatura(double delta) {
        estadoAtual.aumentarTemperatura(this, delta);
    }
    
    public void diminuirTemperatura(double delta) {
        estadoAtual.diminuirTemperatura(this, delta);
    }
    
    public void falharSistemaResfriamento() {
        estadoAtual.falharSistemaResfriamento(this);
    }
    
    public void exibirStatus() {
        System.out.println("\n┌─────────────────────────────────────────┐");
        System.out.println("│ STATUS DA USINA NUCLEAR                 │");
        System.out.println("├─────────────────────────────────────────┤");
        System.out.println("│ Estado: " + String.format("%-32s", estadoAtual.getNome()) + "│");
        System.out.println("│ " + contexto.toString() + " │");
        System.out.println("└─────────────────────────────────────────┘\n");
    }
    
    public ContextoUsina getContexto() { return contexto; }
    public EstadoUsina getEstadoAtual() { return estadoAtual; }
}

public class SistemaControleUsinaNuclear {
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== SISTEMA DE CONTROLE DE USINA NUCLEAR ===\n");
        System.out.println("REGRAS DE TRANSIÇÃO:");
        System.out.println("  1. OPERACAO_NORMAL → ALERTA_AMARELO: temperatura > 300°C");
        System.out.println("  2. ALERTA_AMARELO → ALERTA_VERMELHO: temperatura > 400°C por 30s");
        System.out.println("  3. ALERTA_VERMELHO → EMERGENCIA: falha do resfriamento\n");
        
        UsinaNuclear usina = new UsinaNuclear();
        usina.exibirStatus();

        System.out.println("--- Fase 1: Inicialização ---");
        usina.aumentarTemperatura(150);
        usina.exibirStatus();

        System.out.println("--- Fase 2: Aumento de temperatura (REGRA 1) ---");
        usina.aumentarTemperatura(180);
        usina.exibirStatus();

        System.out.println("--- Fase 3: Temperatura crítica > 400°C (REGRA 2) ---");
        usina.aumentarTemperatura(80); 
        usina.verificarCondicoes();
        System.out.println("\nSimulando passagem de 30 segundos...");
        usina.simularPassagemTempo(30);
        usina.verificarCondicoes();
        usina.exibirStatus();
        
        System.out.println("--- Fase 4: Falha catastrófica (REGRA 3) ---");
        usina.falharSistemaResfriamento();
        usina.verificarCondicoes();
        usina.exibirStatus();

        System.out.println("--- Fase 5: Tentativa de operação bloqueada ---");
        usina.aumentarTemperatura(50);

        System.out.println("\n--- Fase 6: Modo Manutenção ---");
        UsinaNuclear usina2 = new UsinaNuclear();
        usina2.aumentarTemperatura(200);
        usina2.entrarModoManutencao();
        usina2.aumentarTemperatura(50); 
        usina2.exibirStatus();
        usina2.sairModoManutencao();
        usina2.exibirStatus();
        
    }
}