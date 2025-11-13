import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

interface ProcessadorTransacoes {
    RespostaTransacao autorizar(String cartao, double valor, String moeda);
}

class RespostaTransacao {
    private boolean aprovada;
    private String codigoAutorizacao;
    private String mensagem;
    private LocalDateTime dataHora;
    
    public RespostaTransacao(boolean aprovada, String codigoAutorizacao, 
                            String mensagem, LocalDateTime dataHora) {
        this.aprovada = aprovada;
        this.codigoAutorizacao = codigoAutorizacao;
        this.mensagem = mensagem;
        this.dataHora = dataHora;
    }
    
    public boolean isAprovada() { return aprovada; }
    public String getCodigoAutorizacao() { return codigoAutorizacao; }
    public String getMensagem() { return mensagem; }
    public LocalDateTime getDataHora() { return dataHora; }
    
    @Override
    public String toString() {
        return String.format("Resposta[aprovada=%s, codigo=%s, msg=%s, data=%s]",
            aprovada, codigoAutorizacao, mensagem, 
            dataHora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
    }
}

class SistemaBancarioLegado {

    public HashMap<String, Object> processarTransacao(HashMap<String, Object> parametros) {
        HashMap<String, Object> resposta = new HashMap<>();
        
        try {

            if (!parametros.containsKey("numeroCartao")) {
                throw new IllegalArgumentException("Campo numeroCartao obrigatório");
            }
            if (!parametros.containsKey("valorCentavos")) {
                throw new IllegalArgumentException("Campo valorCentavos obrigatório");
            }
            if (!parametros.containsKey("codigoMoeda")) {
                throw new IllegalArgumentException("Campo codigoMoeda obrigatório");
            }
            if (!parametros.containsKey("codigoEstabelecimento")) {
                throw new IllegalArgumentException("Campo codigoEstabelecimento obrigatório");
            }
            
            String cartao = (String) parametros.get("numeroCartao");
            Integer valorCentavos = (Integer) parametros.get("valorCentavos");
            Integer codigoMoeda = (Integer) parametros.get("codigoMoeda");
            String estabelecimento = (String) parametros.get("codigoEstabelecimento");

            System.out.println("[LEGADO] Processando transação...");
            System.out.println("  Cartão: " + mascararCartao(cartao));
            System.out.println("  Valor: " + valorCentavos + " centavos");
            System.out.println("  Moeda código: " + codigoMoeda);
            System.out.println("  Estabelecimento: " + estabelecimento);

            boolean aprovado = valorCentavos < 500000;
            
            resposta.put("statusCodigo", aprovado ? 0 : 1);
            resposta.put("numeroAutorizacao", aprovado ? "AUT" + System.currentTimeMillis() : null);
            resposta.put("descricaoStatus", aprovado ? "TRANSACAO APROVADA" : "VALOR EXCEDE LIMITE");
            resposta.put("dataHoraProcessamento", System.currentTimeMillis());
            
        } catch (Exception e) {
            resposta.put("statusCodigo", 99);
            resposta.put("numeroAutorizacao", null);
            resposta.put("descricaoStatus", "ERRO: " + e.getMessage());
            resposta.put("dataHoraProcessamento", System.currentTimeMillis());
        }
        
        return resposta;
    }
    
    private String mascararCartao(String cartao) {
        if (cartao.length() < 4) return "****";
        return "****-****-****-" + cartao.substring(cartao.length() - 4);
    }
}

class AdaptadorSistemaBancario implements ProcessadorTransacoes {
    private SistemaBancarioLegado sistemaLegado;
    private String codigoEstabelecimentoPadrao;

    private static final Map<String, Integer> MAPA_MOEDAS = new HashMap<>();
    private static final Map<Integer, String> MAPA_MOEDAS_REVERSO = new HashMap<>();
    
    static {
        MAPA_MOEDAS.put("USD", 1);
        MAPA_MOEDAS.put("EUR", 2);
        MAPA_MOEDAS.put("BRL", 3);
        
        MAPA_MOEDAS_REVERSO.put(1, "USD");
        MAPA_MOEDAS_REVERSO.put(2, "EUR");
        MAPA_MOEDAS_REVERSO.put(3, "BRL");
    }
    
    public AdaptadorSistemaBancario(SistemaBancarioLegado sistemaLegado, 
                                    String codigoEstabelecimentoPadrao) {
        this.sistemaLegado = sistemaLegado;
        this.codigoEstabelecimentoPadrao = codigoEstabelecimentoPadrao;
    }
    
    @Override
    public RespostaTransacao autorizar(String cartao, double valor, String moeda) {
        System.out.println("\n[ADAPTER] Convertendo requisição moderna → legado");

        HashMap<String, Object> parametrosLegado = converterParaLegado(cartao, valor, moeda);

        HashMap<String, Object> respostaLegado = sistemaLegado.processarTransacao(parametrosLegado);
        
        RespostaTransacao respostaModerna = converterParaModerno(respostaLegado);
        
        System.out.println("[ADAPTER] Conversão legado → moderno concluída\n");
        
        return respostaModerna;
    }

    private HashMap<String, Object> converterParaLegado(String cartao, double valor, String moeda) {
        HashMap<String, Object> parametros = new HashMap<>();

        parametros.put("numeroCartao", cartao.replaceAll("[^0-9]", ""));

        parametros.put("valorCentavos", (int) Math.round(valor * 100));

        Integer codigoMoeda = MAPA_MOEDAS.get(moeda.toUpperCase());
        if (codigoMoeda == null) {
            throw new IllegalArgumentException("Moeda não suportada: " + moeda);
        }
        parametros.put("codigoMoeda", codigoMoeda);

        parametros.put("codigoEstabelecimento", codigoEstabelecimentoPadrao);
        
        System.out.println("  Conversões aplicadas:");
        System.out.println("    Valor: R$ " + valor + " → " + parametros.get("valorCentavos") + " centavos");
        System.out.println("    Moeda: " + moeda + " → código " + codigoMoeda);
        System.out.println("    Estabelecimento: " + codigoEstabelecimentoPadrao + " (campo adicionado)");
        
        return parametros;
    }

    private RespostaTransacao converterParaModerno(HashMap<String, Object> respostaLegado) {
        Integer statusCodigo = (Integer) respostaLegado.get("statusCodigo");
        String numeroAutorizacao = (String) respostaLegado.get("numeroAutorizacao");
        String descricaoStatus = (String) respostaLegado.get("descricaoStatus");
        Long dataHoraMillis = (Long) respostaLegado.get("dataHoraProcessamento");

        boolean aprovada = (statusCodigo == 0);

        LocalDateTime dataHora = LocalDateTime.now();
        if (dataHoraMillis != null) {
            dataHora = LocalDateTime.ofEpochSecond(
                dataHoraMillis / 1000, 
                0, 
                java.time.ZoneOffset.UTC
            );
        }

        String codigoAutorizacao = numeroAutorizacao != null ? numeroAutorizacao : "N/A";
        
        System.out.println("  Conversões aplicadas:");
        System.out.println("    Status: código " + statusCodigo + " → " + (aprovada ? "APROVADA" : "NEGADA"));
        System.out.println("    Timestamp: " + dataHoraMillis + " → " + dataHora);
        
        return new RespostaTransacao(aprovada, codigoAutorizacao, descricaoStatus, dataHora);
    }
}

public class SistemaIntegracaoBancaria {
    public static void main(String[] args) {
        System.out.println("=== SISTEMA DE INTEGRAÇÃO BANCÁRIA (ADAPTER BIDIRECIONAL) ===\n");

        SistemaBancarioLegado sistemaLegado = new SistemaBancarioLegado();

        ProcessadorTransacoes processador = new AdaptadorSistemaBancario(
            sistemaLegado, 
            "EST-00123456"  
        );

        System.out.println("--- TESTE 1: Transação Pequena (Aprovada) ---");
        RespostaTransacao resp1 = processador.autorizar(
            "4532-1234-5678-9010", 
            1500.50, 
            "BRL"
        );
        System.out.println("Resultado: " + resp1);
        System.out.println();
        
        System.out.println("--- TESTE 2: Transação Grande (Negada por Limite) ---");
        RespostaTransacao resp2 = processador.autorizar(
            "5412-7534-8901-2345", 
            8000.00, 
            "USD"
        );
        System.out.println("Resultado: " + resp2);
        System.out.println();

        System.out.println("--- TESTE 3: Transação em EUR ---");
        RespostaTransacao resp3 = processador.autorizar(
            "3782-822463-10005", 
            2300.75, 
            "EUR"
        );
        System.out.println("Resultado: " + resp3);
        System.out.println();

        System.out.println("--- TESTE 4: Moeda Não Suportada (Erro) ---");
        try {
            processador.autorizar("4532-1234-5678-9010", 100.00, "JPY");
        } catch (Exception e) {
            System.out.println("[ERRO CAPTURADO] " + e.getMessage());
        }
    }
}