import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

class NotaFiscalEletronica {
    private String numero;
    private String xml;
    private String certificadoDigital;
    private double valorTotal;
    private double impostos;
    private LocalDateTime dataEmissao;
    private boolean inseridoBancoDados;
    private String idBancoDados;
    
    public NotaFiscalEletronica(String numero, String xml, String certificadoDigital, 
                                 double valorTotal, double impostos) {
        this.numero = numero;
        this.xml = xml;
        this.certificadoDigital = certificadoDigital;
        this.valorTotal = valorTotal;
        this.impostos = impostos;
        this.dataEmissao = LocalDateTime.now();
        this.inseridoBancoDados = false;
    }

    public String getNumero() { return numero; }
    public String getXml() { return xml; }
    public String getCertificadoDigital() { return certificadoDigital; }
    public double getValorTotal() { return valorTotal; }
    public double getImpostos() { return impostos; }
    public void setImpostos(double impostos) { this.impostos = impostos; }
    public LocalDateTime getDataEmissao() { return dataEmissao; }
    public boolean isInseridoBancoDados() { return inseridoBancoDados; }
    public void setInseridoBancoDados(boolean inserido) { this.inseridoBancoDados = inserido; }
    public String getIdBancoDados() { return idBancoDados; }
    public void setIdBancoDados(String id) { this.idBancoDados = id; }
    
    @Override
    public String toString() {
        return String.format("NF-e[%s] Valor: R$ %.2f | Impostos: R$ %.2f", 
            numero, valorTotal, impostos);
    }
}

class ResultadoValidacao {
    private boolean sucesso;
    private String mensagem;
    private String validador;
    private long tempoExecucao;
    
    public ResultadoValidacao(boolean sucesso, String mensagem, String validador, long tempo) {
        this.sucesso = sucesso;
        this.mensagem = mensagem;
        this.validador = validador;
        this.tempoExecucao = tempo;
    }
    
    public boolean isSucesso() { return sucesso; }
    public String getMensagem() { return mensagem; }
    public String getValidador() { return validador; }
    public long getTempoExecucao() { return tempoExecucao; }
}

class ContextoValidacao {
    private NotaFiscalEletronica nfe;
    private List<ResultadoValidacao> resultados;
    private int falhasConsecutivas;
    private boolean circuitBreakerAtivado;
    private List<String> acoesRollback;
    
    public ContextoValidacao(NotaFiscalEletronica nfe) {
        this.nfe = nfe;
        this.resultados = new ArrayList<>();
        this.falhasConsecutivas = 0;
        this.circuitBreakerAtivado = false;
        this.acoesRollback = new ArrayList<>();
    }
    
    public void adicionarResultado(ResultadoValidacao resultado) {
        resultados.add(resultado);
        
        if (!resultado.isSucesso()) {
            falhasConsecutivas++;
            if (falhasConsecutivas >= 3) {
                circuitBreakerAtivado = true;
                System.out.println("\n CIRCUIT BREAKER ATIVADO - 3 validações falharam!");
            }
        } else {
            falhasConsecutivas = 0; 
        }
    }
    
    public void adicionarAcaoRollback(String acao) {
        acoesRollback.add(acao);
    }
    
    public NotaFiscalEletronica getNfe() { return nfe; }
    public List<ResultadoValidacao> getResultados() { return resultados; }
    public boolean isCircuitBreakerAtivado() { return circuitBreakerAtivado; }
    public List<String> getAcoesRollback() { return acoesRollback; }
    
    public boolean todosValidadoresSucesso() {
        return resultados.stream().allMatch(ResultadoValidacao::isSucesso);
    }
}

abstract class ValidadorNFe {
    protected ValidadorNFe proximoValidador;
    protected String nome;
    protected long timeout; 
    protected boolean executarApenasSeAnterioresPassaram;
    
    public ValidadorNFe(String nome, long timeout, boolean condicional) {
        this.nome = nome;
        this.timeout = timeout;
        this.executarApenasSeAnterioresPassaram = condicional;
    }
    
    public void setProximo(ValidadorNFe proximo) {
        this.proximoValidador = proximo;
    }
    
    public void validar(ContextoValidacao contexto) {
        if (contexto.isCircuitBreakerAtivado()) {
            log(" Validação interrompida por Circuit Breaker");
            return;
        }

        if (executarApenasSeAnterioresPassaram && !todosSucessoAteAgora(contexto)) {
            log(" Validação pulada (validação condicional)");
            if (proximoValidador != null) {
                proximoValidador.validar(contexto);
            }
            return;
        }
        
        log("Iniciando validação...");
        long inicio = System.currentTimeMillis();
        
        try {
            Thread.sleep(50);
            
            long decorrido = System.currentTimeMillis() - inicio;
            if (decorrido > timeout) {
                ResultadoValidacao resultado = new ResultadoValidacao(
                    false, "TIMEOUT excedido (" + decorrido + "ms > " + timeout + "ms)", 
                    nome, decorrido
                );
                contexto.adicionarResultado(resultado);
                log("FALHA: Timeout excedido");
            } else {
                executarValidacao(contexto);
            }
            
        } catch (InterruptedException e) {
            ResultadoValidacao resultado = new ResultadoValidacao(
                false, "Erro: " + e.getMessage(), nome, 0
            );
            contexto.adicionarResultado(resultado);
        }
        
        if (!contexto.isCircuitBreakerAtivado() && proximoValidador != null) {
            proximoValidador.validar(contexto);
        }
    }
    
    protected abstract void executarValidacao(ContextoValidacao contexto);
    
    protected boolean todosSucessoAteAgora(ContextoValidacao contexto) {
        return contexto.getResultados().stream().allMatch(ResultadoValidacao::isSucesso);
    }
    
    protected void log(String mensagem) {
        System.out.println("[" + nome + "] " + mensagem);
    }
    
    protected void registrarSucesso(ContextoValidacao contexto, String mensagem) {
        long tempo = System.currentTimeMillis() % 1000;
        ResultadoValidacao resultado = new ResultadoValidacao(true, mensagem, nome, tempo);
        contexto.adicionarResultado(resultado);
        log("SUCESSO: " + mensagem);
    }
    
    protected void registrarFalha(ContextoValidacao contexto, String mensagem) {
        long tempo = System.currentTimeMillis() % 1000;
        ResultadoValidacao resultado = new ResultadoValidacao(false, mensagem, nome, tempo);
        contexto.adicionarResultado(resultado);
        log("FALHA: " + mensagem);
    }
}

class ValidadorSchemaXML extends ValidadorNFe {
    public ValidadorSchemaXML() {
        super("Validador Schema XML", 2000, false);
    }
    
    @Override
    protected void executarValidacao(ContextoValidacao contexto) {
        String xml = contexto.getNfe().getXml();

        if (xml != null && xml.contains("<NFe>") && xml.contains("</NFe>")) {
            registrarSucesso(contexto, "XML válido conforme schema XSD");
        } else {
            registrarFalha(contexto, "XML não conforme com schema XSD");
        }
    }
}

class ValidadorCertificadoDigital extends ValidadorNFe {
    public ValidadorCertificadoDigital() {
        super("Validador Certificado Digital", 1500, false);
    }
    
    @Override
    protected void executarValidacao(ContextoValidacao contexto) {
        String certificado = contexto.getNfe().getCertificadoDigital();
        LocalDateTime dataEmissao = contexto.getNfe().getDataEmissao();

        if (certificado == null || certificado.isEmpty()) {
            registrarFalha(contexto, "Certificado digital ausente");
        } else if (certificado.equals("EXPIRADO")) {
            registrarFalha(contexto, "Certificado digital expirado");
        } else if (certificado.equals("REVOGADO")) {
            registrarFalha(contexto, "Certificado digital revogado");
        } else {
            registrarSucesso(contexto, "Certificado válido e não revogado");
        }
    }
}

class ValidadorRegrasFiscais extends ValidadorNFe {
    public ValidadorRegrasFiscais() {
        super("Validador Regras Fiscais", 3000, true); 
    }
    
    @Override
    protected void executarValidacao(ContextoValidacao contexto) {
        NotaFiscalEletronica nfe = contexto.getNfe();

        double impostosCalculados = nfe.getValorTotal() * 0.18;
        double impostosDeclarados = nfe.getImpostos();
        
        double diferenca = Math.abs(impostosCalculados - impostosDeclarados);
        
        if (diferenca < 0.01) { 
            registrarSucesso(contexto, 
                String.format("Impostos corretos: R$ %.2f", impostosDeclarados));
        } else {
            nfe.setImpostos(impostosCalculados);
            registrarSucesso(contexto, 
                String.format("Impostos corrigidos: R$ %.2f → R$ %.2f", 
                    impostosDeclarados, impostosCalculados));
        }
    }
}

class ValidadorBancoDados extends ValidadorNFe {
    private static List<String> bancoDadosSimulado = new ArrayList<>();
    
    public ValidadorBancoDados() {
        super("Validador Banco de Dados", 2500, false);
    }
    
    @Override
    protected void executarValidacao(ContextoValidacao contexto) {
        NotaFiscalEletronica nfe = contexto.getNfe();

        if (bancoDadosSimulado.contains(nfe.getNumero())) {
            registrarFalha(contexto, "NF-e duplicada no banco de dados");
            return;
        }

        String idBanco = UUID.randomUUID().toString().substring(0, 8);
        bancoDadosSimulado.add(nfe.getNumero());
        nfe.setInseridoBancoDados(true);
        nfe.setIdBancoDados(idBanco);
        
        contexto.adicionarAcaoRollback("REMOVER_BD:" + nfe.getNumero());
        
        registrarSucesso(contexto, "NF-e inserida no BD [ID: " + idBanco + "]");
    }
    
    public static void executarRollback(String numero) {
        bancoDadosSimulado.remove(numero);
        System.out.println("[ROLLBACK] NF-e " + numero + " removida do banco de dados");
    }
}

class ValidadorServicoSEFAZ extends ValidadorNFe {
    private boolean sefazDisponivel;
    
    public ValidadorServicoSEFAZ(boolean disponivel) {
        super("Validador Serviço SEFAZ", 5000, true);
        this.sefazDisponivel = disponivel;
    }
    
    @Override
    protected void executarValidacao(ContextoValidacao contexto) {
        if (!sefazDisponivel) {
            registrarFalha(contexto, "Serviço SEFAZ indisponível");
            return;
        }
        
        String numero = contexto.getNfe().getNumero();
        registrarSucesso(contexto, "NF-e autorizada pela SEFAZ [Protocolo: " + numero + "-SEFAZ]");
    }
}

class GerenciadorValidacaoNFe {
    private ValidadorNFe primeiroValidador;
    
    public void construirCadeia(boolean sefazDisponivel) {
        ValidadorNFe v1 = new ValidadorSchemaXML();
        ValidadorNFe v2 = new ValidadorCertificadoDigital();
        ValidadorNFe v3 = new ValidadorRegrasFiscais();      
        ValidadorNFe v4 = new ValidadorBancoDados();
        ValidadorNFe v5 = new ValidadorServicoSEFAZ(sefazDisponivel); 

        v1.setProximo(v2);
        v2.setProximo(v3);
        v3.setProximo(v4);
        v4.setProximo(v5);
        
        primeiroValidador = v1;
        
        System.out.println("  Cadeia de validação configurada:");
        System.out.println("  1. Schema XML");
        System.out.println("  2. Certificado Digital");
        System.out.println("  3. Regras Fiscais [CONDICIONAL]");
        System.out.println("  4. Banco de Dados [ROLLBACK]");
        System.out.println("  5. Serviço SEFAZ [CONDICIONAL]");
    }
    
    public ContextoValidacao validar(NotaFiscalEletronica nfe) {
        ContextoValidacao contexto = new ContextoValidacao(nfe);
        
        System.out.println("\n" + "=".repeat(60));
        System.out.println("INICIANDO VALIDAÇÃO: " + nfe);
        System.out.println("=".repeat(60) + "\n");

        primeiroValidador.validar(contexto);

        if (!contexto.todosValidadoresSucesso() && !contexto.getAcoesRollback().isEmpty()) {
            executarRollback(contexto);
        }
        
        exibirResumo(contexto);
        
        return contexto;
    }
    
    private void executarRollback(ContextoValidacao contexto) {
        System.out.println("\nEXECUTANDO ROLLBACK");
        System.out.println("─".repeat(60));
        
        for (String acao : contexto.getAcoesRollback()) {
            if (acao.startsWith("REMOVER_BD:")) {
                String numero = acao.split(":")[1];
                ValidadorBancoDados.executarRollback(numero);
            }
        }
    }
    
    private void exibirResumo(ContextoValidacao contexto) {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("RESUMO DA VALIDAÇÃO");
        System.out.println("=".repeat(60));
        
        for (ResultadoValidacao r : contexto.getResultados()) {
            String status = r.isSucesso() ? "OK" : "X";
            System.out.printf("%s [%s] %s (tempo: %dms)%n", 
                status, r.getValidador(), r.getMensagem(), r.getTempoExecucao());
        }
        
        System.out.println("─".repeat(60));
        
        if (contexto.isCircuitBreakerAtivado()) {
            System.out.println("CIRCUIT BREAKER ATIVADO - Validação interrompida");
        } else if (contexto.todosValidadoresSucesso()) {
            System.out.println("VALIDAÇÃO CONCLUÍDA COM SUCESSO");
        } else {
            System.out.println("VALIDAÇÃO FALHOU");
        }
        
        System.out.println("=".repeat(60) + "\n");
    }
}

public class SistemaValidacaoNFe {
    public static void main(String[] args) {
        System.out.println("=== SISTEMA DE VALIDAÇÃO DE NF-e ===\n");
        
        GerenciadorValidacaoNFe gerenciador = new GerenciadorValidacaoNFe();
        gerenciador.construirCadeia(true);
        
        System.out.println("\n### TESTE 1: NF-e Válida ###");
        NotaFiscalEletronica nfe1 = new NotaFiscalEletronica(
            "NFe-001", 
            "<NFe><valor>1000</valor></NFe>",
            "CERT-12345-VALIDO",
            1000.00,
            180.00
        );
        gerenciador.validar(nfe1);

        System.out.println("\n### TESTE 2: Certificado Expirado ###");
        NotaFiscalEletronica nfe2 = new NotaFiscalEletronica(
            "NFe-002",
            "<NFe><valor>2000</valor></NFe>",
            "EXPIRADO",
            2000.00,
            360.00
        );
        gerenciador.validar(nfe2);

        System.out.println("\n### TESTE 3: NF-e Duplicada (Rollback) ###");
        gerenciador.construirCadeia(false); 
        NotaFiscalEletronica nfe3 = new NotaFiscalEletronica(
            "NFe-001", 
            "<NFe><valor>3000</valor></NFe>",
            "CERT-99999-VALIDO",
            3000.00,
            540.00
        );
        gerenciador.validar(nfe3);
        
    }
}