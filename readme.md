# Documentação de Design Patterns

## Índice
1. [Questão 1 - Sistema de Análise de Risco](#questão-1---sistema-de-análise-de-risco)
2. [Questão 2 - Integração Bancária Legada](#questão-2---integração-bancária-legada)
3. [Questão 3 - Controle de Usina Nuclear](#questão-3---controle-de-usina-nuclear)
4. [Questão 4 - Validação de NF-e](#questão-4---validação-de-nf-e)
5. [Comparação de Padrões](#comparação-de-padrões)

---

## Questão 1 - Sistema de Análise de Risco

### Padrão Escolhido: **Strategy Pattern**

### Descrição do Problema
Uma empresa financeira precisa de um sistema que calcule métricas de risco usando diferentes algoritmos (VaR, Expected Shortfall, Stress Testing) que podem ser trocados dinamicamente durante a execução.

### Por que Strategy?

#### Vantagens Específicas:
1. **Intercambiabilidade em Runtime**
   - Permite trocar algoritmos sem reiniciar o sistema
   - Cliente pode mudar estratégia baseado em condições de mercado
   ```java
   analisador.setAlgoritmo(new ValueAtRiskAlgorithm());
   // Depois...
   analisador.setAlgoritmo(new StressTestingAlgorithm());
   ```

2. **Encapsulamento de Algoritmos Complexos**
   - Cada algoritmo tem sua própria classe independente
   - Lógica de cálculo isolada e testável
   - Fácil manutenção de algoritmos específicos

3. **Contexto Compartilhado**
   - `ContextoFinanceiro` armazena parâmetros complexos
   - Todos os algoritmos acessam os mesmos dados
   - Evita duplicação de código

4. **Open/Closed Principle**
   - Adicionar novo algoritmo: criar nova classe Strategy
   - Não modifica código existente
   ```java
   class NovoAlgoritmoRisco implements AlgoritmoRisco {
       // Implementação independente
   }
   ```


## Questão 2 - Integração Bancária Legada

### Padrão Escolhido: **Adapter Pattern (Bidirecional)**

### Descrição do Problema
Integrar sistema moderno com API bancária legada que possui interface incompatível, tipos obsoletos e campos obrigatórios ausentes na interface nova.

### ✅ Por que Adapter?

#### Vantagens Específicas:

1. **Conversão de Interfaces Incompatíveis**
   ```java
   // Interface Moderna
   RespostaTransacao autorizar(String cartao, double valor, String moeda)
   
   // Interface Legada
   HashMap<String, Object> processarTransacao(HashMap<String, Object> params)
   ```
   - Adapter traduz entre as duas interfaces

2. **Conversão Bidirecional**
   - **Requisição**: Moderno → Legado
     - `String moeda` → `Integer codigoMoeda`
     - `double reais` → `int centavos`
     - Adiciona `codigoEstabelecimento` (campo obrigatório)
   
   - **Resposta**: Legado → Moderno
     - `statusCodigo Integer` → `boolean aprovada`
     - `timestamp long` → `LocalDateTime`
     - Limpa códigos em strings legíveis

3. **Mapeamento de Tipos Obsoletos**
   ```java
   // Moedas (USD=1, EUR=2, BRL=3)
   private static final Map<String, Integer> MAPA_MOEDAS = {
       "USD" -> 1, "EUR" -> 2, "BRL" -> 3
   };
   ```

4. **Tratamento de Campos Ausentes**
   - `codigoEstabelecimento` não existe na interface moderna
   - Adapter adiciona automaticamente com valor padrão
   - Cliente não precisa conhecer esse campo


---

## Questão 3 - Controle de Usina Nuclear

### Padrão Escolhido: **State Pattern**

### Descrição do Problema
Modelar sistema de controle de usina nuclear com 5 estados complexos, validações específicas por estado, transições bidirecionais e unidirecionais, e modo manutenção.

### ✅ Por que State?

#### Vantagens Específicas:

1. **Validações Complexas Encapsuladas**
   - Cada estado tem sua própria lógica de validação
   - `EstadoOperacaoNormal`: verifica temperatura < 300°C
   - `EstadoAlertaAmarelo`: controla tempo > 400°C
   - `EstadoAlertaVermelho`: monitora sistema resfriamento

2. **Transições Bidirecionais e Unidirecionais**
   ```
   OPERACAO_NORMAL ↔ ALERTA_AMARELO ↔ ALERTA_VERMELHO
                                             ↓
                                       EMERGENCIA (sem volta)
   ```

3. **Prevenção de Transições Circulares Perigosas**
   - EMERGENCIA é terminal (não retorna)
   - Evita acidentes por estados circulares
   - Garante protocolo de segurança

4. **Modo Manutenção Sobrescreve Estados**
   - `EstadoManutencao` envelopa estado atual
   - Preserva estado anterior
   - Permite operações manuais normalmente proibidas


---

## Questão 4 - Validação de NF-e

### Padrão Escolhido: **Chain of Responsibility**

### Descrição do Problema
Sistema de validação de documentos fiscais com 5 validadores especializados, validações condicionais, circuit breaker após 3 falhas, e rollback de modificações.

### Por que Chain of Responsibility?

#### Vantagens Específicas:

1. **Validadores Especializados Independentes**
   - Cada validador é uma classe separada
   - Single Responsibility Principle
   - Fácil testar isoladamente

2. **Validações Condicionais**
   - Validador 3 (Regras Fiscais): só executa se anteriores passaram
   - Validador 5 (SEFAZ): só executa se anteriores passaram
   ```java
   if (executarApenasSeAnterioresPassaram && !todosSucessoAteAgora()) {
       log("Validação pulada (condicional)");
       if (proximoValidador != null) {
           proximoValidador.validar(contexto);
       }
       return;
   }
   ```

3. **Circuit Breaker Automático**
   ```java
   if (falhasConsecutivas >= 3) {
       circuitBreakerAtivado = true;
       // Interrompe toda a cadeia
   }
   ```

4. **Rollback de Modificações**
   - Validador 4 insere no banco
   - Registra ação de rollback
   - Se validações posteriores falharem, desfaz inserção
   ```java
   contexto.adicionarAcaoRollback("REMOVER_BD:" + nfe.getNumero());
   ```

5. **Timeout Individual**
   - Cada validador tem seu próprio timeout
   - Simula processamentos longos (SEFAZ: 5s, Schema: 2s)

---
### Quadro Comparativo:

| Questão | Padrão | Problema Principal | Por que este padrão? |
|---------|--------|-------------------|---------------------|
| **Q1** | Strategy | Algoritmos intercambiáveis | Troca dinâmica de comportamento sem conhecer implementação |
| **Q2** | Adapter | Interfaces incompatíveis | Conversão bidirecional entre tipos modernos e legados |
| **Q3** | State | Estados com comportamentos distintos | Transições controladas com validações complexas por estado |
| **Q4** | Chain of Responsibility | Processamento em etapas | Validação sequencial com condicionais e circuit breaker |
