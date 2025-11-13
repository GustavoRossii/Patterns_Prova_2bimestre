import java.util.HashMap;
import java.util.Map;

class ContextoFinanceiro {
    private Map<String, Double> parametros;
    
    public ContextoFinanceiro() {
        this.parametros = new HashMap<>();
    }
    
    public void setParametro(String chave, Double valor) {
        parametros.put(chave, valor);
    }
    
    public Double getParametro(String chave) {
        return parametros.get(chave);
    }
    
    public Map<String, Double> getTodosParametros() {
        return new HashMap<>(parametros);
    }
}

interface AlgoritmoRisco {
    String calcularRisco(ContextoFinanceiro contexto);
    String getNome();
}

class ValueAtRiskAlgorithm implements AlgoritmoRisco {
    
    @Override
    public String calcularRisco(ContextoFinanceiro contexto) {
        Double valorPortfolio = contexto.getParametro("valorPortfolio");
        Double volatilidade = contexto.getParametro("volatilidade");
        Double nivelConfianca = contexto.getParametro("nivelConfianca");

        double var = valorPortfolio * volatilidade * nivelConfianca;
        
        return String.format(
            "[VaR] Análise Value at Risk:\n" +
            "  Portfolio: R$ %.2f\n" +
            "  Volatilidade: %.2f%%\n" +
            "  Nível Confiança: %.2f%%\n" +
            "  VaR Calculado: R$ %.2f\n" +
            "  Interpretação: Perda máxima esperada em condições normais",
            valorPortfolio, volatilidade * 100, nivelConfianca * 100, var
        );
    }
    
    @Override
    public String getNome() {
        return "Value at Risk (VaR)";
    }
}

class ExpectedShortfallAlgorithm implements AlgoritmoRisco {
    
    @Override
    public String calcularRisco(ContextoFinanceiro contexto) {
        Double valorPortfolio = contexto.getParametro("valorPortfolio");
        Double volatilidade = contexto.getParametro("volatilidade");
        Double nivelConfianca = contexto.getParametro("nivelConfianca");

        double es = valorPortfolio * volatilidade * nivelConfianca * 1.3;
        
        return String.format(
            "[ES] Análise Expected Shortfall:\n" +
            "  Portfolio: R$ %.2f\n" +
            "  Volatilidade: %.2f%%\n" +
            "  Nível Confiança: %.2f%%\n" +
            "  ES Calculado: R$ %.2f\n" +
            "  Interpretação: Perda média quando excede o VaR (cenário extremo)",
            valorPortfolio, volatilidade * 100, nivelConfianca * 100, es
        );
    }
    
    @Override
    public String getNome() {
        return "Expected Shortfall (ES)";
    }
}

class StressTestingAlgorithm implements AlgoritmoRisco {
    
    @Override
    public String calcularRisco(ContextoFinanceiro contexto) {
        Double valorPortfolio = contexto.getParametro("valorPortfolio");
        Double cenarioChoque = contexto.getParametro("cenarioChoque");
        Double exposicaoSetorial = contexto.getParametro("exposicaoSetorial");
        
        double perdaEstimada = valorPortfolio * cenarioChoque * exposicaoSetorial;
        String severidade = perdaEstimada > valorPortfolio * 0.2 ? "CRÍTICO" : "MODERADO";
        
        return String.format(
            "[STRESS] Análise Stress Testing:\n" +
            "  Portfolio: R$ %.2f\n" +
            "  Cenário de Choque: %.2f%%\n" +
            "  Exposição Setorial: %.2f%%\n" +
            "  Perda Estimada: R$ %.2f\n" +
            "  Severidade: %s\n" +
            "  Interpretação: Impacto de cenários extremos de mercado",
            valorPortfolio, cenarioChoque * 100, exposicaoSetorial * 100, 
            perdaEstimada, severidade
        );
    }
    
    @Override
    public String getNome() {
        return "Stress Testing";
    }
}


class AnalisadorRisco {
    private AlgoritmoRisco algoritmo;
    
    public void setAlgoritmo(AlgoritmoRisco algoritmo) {
        this.algoritmo = algoritmo;
        System.out.println(">>> Algoritmo alterado para: " + algoritmo.getNome());
    }
    
    public String executarAnalise(ContextoFinanceiro contexto) {
        if (algoritmo == null) {
            throw new IllegalStateException("Nenhum algoritmo definido!");
        }
        return algoritmo.calcularRisco(contexto);
    }
    
    public String getAlgoritmoAtual() {
        return algoritmo != null ? algoritmo.getNome() : "Nenhum";
    }
}

public class SistemaAnaliseRisco {
    public static void main(String[] args) {
        ContextoFinanceiro contexto = new ContextoFinanceiro();
        contexto.setParametro("valorPortfolio", 10000000.0);  
        contexto.setParametro("volatilidade", 0.15);          
        contexto.setParametro("nivelConfianca", 0.95);        
        contexto.setParametro("cenarioChoque", 0.30);         
        contexto.setParametro("exposicaoSetorial", 0.60);     

        AnalisadorRisco analisador = new AnalisadorRisco();
        
        System.out.println("=== SISTEMA DE ANÁLISE DE RISCO FINANCEIRO ===\n");

        System.out.println("--- CENÁRIO 1: Análise de Risco Padrão ---");
        analisador.setAlgoritmo(new ValueAtRiskAlgorithm());
        System.out.println(analisador.executarAnalise(contexto));
        System.out.println();

        System.out.println("--- CENÁRIO 2: Cliente solicita análise mais conservadora ---");
        analisador.setAlgoritmo(new ExpectedShortfallAlgorithm());
        System.out.println(analisador.executarAnalise(contexto));
        System.out.println();

        System.out.println("--- CENÁRIO 3: Crise no mercado - Stress Test necessário ---");
        analisador.setAlgoritmo(new StressTestingAlgorithm());
        System.out.println(analisador.executarAnalise(contexto));
        System.out.println();

        System.out.println("--- CENÁRIO 4: Mercado estabilizado - Retorno ao VaR ---");
        contexto.setParametro("volatilidade", 0.08);  
        analisador.setAlgoritmo(new ValueAtRiskAlgorithm());
        System.out.println(analisador.executarAnalise(contexto));
    }
}