# Sentinel SRE — SLI/SLO Evaluation Engine

Motor backend para avaliar SLIs/SLOs definidos via políticas YAML, agregação por serviço, exposição de métricas Prometheus e integração de alertas idempotentes.

Status do projeto
- Implementação da feature `001-sli-slo-evaluation` concluída e verificada (T001–T087).
- Build e testes: `mvn -B verify` (Surefire + Failsafe) — OK.

Principais pontos
- Linguagem: Java 21
- Framework: Quarkus 3.x
- Arquitetura: Clean Architecture (domain ← application ← infrastructure ← api)

Docker Compose de exemplo (app + Prometheus)

Este repositório inclui um exemplo leve para testar a integração com o Sentinel:

- `run/example-app/`: app Python que expõe métricas Prometheus em `:8000/metrics`.
- `run/prometheus/prometheus.yml`: configuração do Prometheus que faz scrape do job `checkout` apontando para o service `example-app`.
- `run/docker-compose.yaml`: compose para subir o `example-app` e o `prometheus`.

Como executar (local)

1. Subir os containers de exemplo:

```bash
cd run
docker-compose up --build -d
```

2. Verificar endpoints:

- App metrics: http://localhost:8000/metrics
- Prometheus UI: http://localhost:9090

3. Configurar o Sentinel para apontar ao Prometheus (no `src/main/resources/application.yaml` ou via config dev):

```yaml
sentinel:
  metric-sources:
    prometheus-local:
      type: prometheus
      baseUrl: http://localhost:9090
      timeoutSeconds: 10
```

4. Rodar o Sentinel em modo dev:

```bash
./mvnw quarkus:dev
```

5. A política de exemplo está em `config/policies/example-checkout-policy.yaml`. Ela calcula a taxa de erro
   usando as métricas `checkout_requests_total` e `checkout_requests_errors_total` expostas pelo app.

Testes & verificação

- Testes unitários rápidos:
```bash
./mvnw test
```
- Verificação completa (unit + integration + jaCoCo):
```bash
./mvnw verify
```

Parar e limpar

```bash
cd run
docker-compose down
```

Validação: Error Budget e Alertas
--------------------------------

1. Suba o ambiente de exemplo e o Sentinel em modo dev:

```bash
cd run
docker-compose up --build -d
cd ..
./mvnw quarkus:dev
```

2. Verifique os endpoints principais:

- UI do painel: http://localhost:8080/ui/
- Snapshot de error budget (JSON): http://localhost:8080/api/v1/error-budget
- Métricas Prometheus (Micrometer): http://localhost:8080/q/metrics

3. Geração de tráfego para testar budgets / SLOs:

O `example-app` expõe `/checkout` (map para `localhost:8001/checkout`). Você pode simular erros e volume com os parâmetros `n` e `error_rate`:

```bash
# 100 requests com 50% de erros
curl -s 'http://localhost:8001/checkout?n=100&error_rate=0.5' > /dev/null

# rodar em loop para subir rapidamente o erro observado
for i in {1..30}; do curl -s 'http://localhost:8001/checkout?n=100&error_rate=0.5' > /dev/null; sleep 1; done
```

4. Verificar consumo do error budget:

- Abra `http://localhost:8080/ui/` e observe a coluna "Budget" por SLI.
- Consulte o JSON em `http://localhost:8080/api/v1/error-budget` para ver `percentUsed` por serviço/SLI.
- Consulte as métricas Prometheus com nome `sentinel_error_budget_percent` e `sentinel_error_budget_service_percent`:

```bash
curl -sS http://localhost:8080/q/metrics | grep sentinel_error_budget
```

5. Validar alertas automáticos:

- O backend dispara alertas automáticos quando o consumo do error budget ultrapassa thresholds (INFO: ≥50%, WARNING: ≥75%, CRITICAL: ≥100%).
- O dispatcher padrão registra um log quando um alerta é disparado. Verifique os logs do Sentinel (console do `quarkus:dev`) procurando por mensagens `Webhook alert dispatched ...`.

6. Observações rápidas

- As verificações de alerta respeitam deduplicação e rate-limiting (supressão/limite padrão aplicado).
- Se preferir que alertas sejam enviados para outros canais, implemente/adapte um `AlertDispatcher` em `src/main/java/io/sentinel/sre/infrastructure/alert/`.

Configurar thresholds por policy
--------------------------------

Você pode definir thresholds de consumo do error budget diretamente na política, por SLI, usando a chave `errorBudgetThresholds` dentro de um `alertRule`. Exemplo:

```yaml
alertRules:
  - channel: webhook-default
    severity: critical
    dedupKeyFields: [POLICY_ID, POLICY_VERSION]
    suppressionWindowSeconds: 1800
    rateLimit:
      maxDispatches: 3
      perWindowSeconds: 3600
    errorBudgetThresholds:
      info: 50
      warning: 75
      critical: 100
```

As chaves `info`, `warning` e `critical` representam percentuais de "percent used" do error budget que disparam o respectivo nível de severidade. Quando não definidos, o sistema usa thresholds padrão (INFO ≥50%, WARNING ≥75%, CRITICAL ≥100%).


Notas
- Warnings não bloqueantes podem aparecer em ambiente de testes relativos à configuração de logs (`quarkus.log.console.json*`) e ao exportador OTLP (localhost:4317). Isso não afeta a lógica de avaliação.

Arquivos de interesse
- Políticas (hot-reload): `config/policies/`
- Script de verificação rápido: `scripts/verify-quickstart.sh`
- Runbook operacional: `docs/operations/sentinel-sre-runbook.md`
